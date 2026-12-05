package com.campusprint.service;

import com.campusprint.dto.PaymentInitResult;
import com.campusprint.dto.PaymentVerifyResult;
import com.campusprint.exception.PaymentException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.exception.UnauthorizedAccessException;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentMethod;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.repository.PaymentRepository;
import com.campusprint.repository.PrintOrderRepository;
import com.campusprint.service.payment.PaymentProcessor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Coordinates polymorphic PaymentProcessor execution, duplicate-payment prevention,
 * pickup verification code generation, and FIFO queue enrollment.
 */
@Service
public class PaymentService {

    private static final String PICKUP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final List<PaymentProcessor> processors;
    private final PaymentRepository paymentRepository;
    private final PrintOrderRepository orderRepository;
    private final FifoOrderQueueService fifoOrderQueueService;
    private final NotificationService notificationService;

    public PaymentService(List<PaymentProcessor> processors,
                          PaymentRepository paymentRepository,
                          PrintOrderRepository orderRepository,
                          FifoOrderQueueService fifoOrderQueueService,
                          NotificationService notificationService) {
        this.processors = processors;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.fifoOrderQueueService = fifoOrderQueueService;
        this.notificationService = notificationService;
    }

    @Transactional
    public PaymentInitResult initiatePayment(Long orderId, Long studentId, PaymentMethod method) {
        PrintOrder order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        if (!order.getStudent().getId().equals(studentId)) {
            throw new UnauthorizedAccessException("You cannot pay for another student's order.");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID
                || order.getPaymentStatus() == PaymentStatus.VERIFICATION_PENDING
                || paymentRepository.existsByOrderIdAndStatus(orderId, PaymentStatus.PAID)
                || paymentRepository.existsByOrderIdAndStatus(orderId, PaymentStatus.VERIFICATION_PENDING)) {
            throw new PaymentException("Payment has already been completed or submitted for verification for order " + order.getOrderCode());
        }
        if (order.getStatus() == OrderStatus.ORDER_CANCELLED) {
            throw new PaymentException("Cancelled orders cannot be paid.");
        }

        PaymentProcessor processor = resolveProcessor(method);
        PaymentInitResult init = processor.initiatePayment(order, order.getTotalAmount());

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStudent(order.getStudent());
        payment.setTransactionRef(init.transactionRef());
        payment.setPaymentMethod(method);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(payment);

        return init;
    }

    @Transactional
    public Payment verifyAndCompletePayment(String transactionRef,
                                            Long studentId,
                                            String gatewayCode,
                                            boolean simulateFailure) {
        Payment payment = paymentRepository.findByTransactionRef(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found."));

        PrintOrder order = orderRepository.findWithDetailsById(payment.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        if (!order.getStudent().getId().equals(studentId)) {
            throw new UnauthorizedAccessException("Unauthorized payment verification attempt.");
        }
        if (payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.VERIFICATION_PENDING
                || order.getPaymentStatus() == PaymentStatus.PAID
                || order.getPaymentStatus() == PaymentStatus.VERIFICATION_PENDING) {
            throw new PaymentException("Duplicate submission blocked: payment is already paid or awaiting verification.");
        }

        PaymentProcessor processor = resolveProcessor(payment.getPaymentMethod());
        PaymentVerifyResult result = processor.verifyPayment(payment, gatewayCode, simulateFailure);

        if (result.status() == PaymentStatus.PAID) {
            confirmPaidOrder(payment, order, result.gatewayReference());
        } else if (result.status() == PaymentStatus.VERIFICATION_PENDING) {
            if (paymentRepository.existsByGatewayReferenceIgnoreCaseAndStatusIn(
                    result.gatewayReference(), List.of(PaymentStatus.PAID, PaymentStatus.VERIFICATION_PENDING))) {
                throw new PaymentException("This UPI UTR / Reference (" + result.gatewayReference() + ") has already been used on another order.");
            }
            payment.setStatus(PaymentStatus.VERIFICATION_PENDING);
            payment.setGatewayReference(result.gatewayReference());
            paymentRepository.save(payment);

            order.setPaymentStatus(PaymentStatus.VERIFICATION_PENDING);
            order.transitionTo(
                    OrderStatus.PAYMENT_PENDING_VERIFICATION,
                    "Student submitted UPI UTR " + result.gatewayReference() + ". Awaiting shop verification.",
                    "ROLE_STUDENT",
                    order.getStudent().getEmail()
            );
            orderRepository.save(order);

            notificationService.notify(
                    order.getStudent(),
                    order,
                    "Payment Verification Pending - " + order.getOrderCode(),
                    "We received your UPI UTR (" + result.gatewayReference() + ") for Rs. " + order.getTotalAmount() + ".\n"
                            + "Your order will enter the print queue and receive a pickup code as soon as the shop verifies your payment."
            );
            notificationService.notifyShopAdmins(
                    order,
                    "Verify UPI Payment: " + order.getOrderCode(),
                    "Student " + order.getStudent().getFullName() + " submitted UTR " + result.gatewayReference()
                            + " for Rs. " + order.getTotalAmount() + ". Check your UPI app and approve or reject."
            );
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.message());
            paymentRepository.save(payment);

            order.setPaymentStatus(PaymentStatus.FAILED);
            order.transitionTo(
                    OrderStatus.PAYMENT_FAILED,
                    result.message(),
                    "ROLE_STUDENT",
                    order.getStudent().getEmail()
            );
            orderRepository.save(order);

            notificationService.notify(
                    order.getStudent(),
                    order,
                    "Payment Failed - " + order.getOrderCode(),
                    "Your payment attempt failed (" + result.message() + "). You can retry payment from your order page."
            );
        }

        return payment;
    }

    @Transactional
    public void adminApprovePayment(Long orderId, String adminEmail) {
        PrintOrder order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        Payment payment = paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId)
                .orElseThrow(() -> new PaymentException("No submitted payment found for this order."));
        if (payment.getStatus() != PaymentStatus.VERIFICATION_PENDING) {
            throw new PaymentException("Only payments awaiting verification can be approved.");
        }
        confirmPaidOrder(payment, order, payment.getGatewayReference());
    }

    @Transactional
    public void adminRejectPayment(Long orderId, String reason, String adminEmail) {
        PrintOrder order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        Payment payment = paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId)
                .orElseThrow(() -> new PaymentException("No submitted payment found for this order."));
        if (payment.getStatus() != PaymentStatus.VERIFICATION_PENDING) {
            throw new PaymentException("Only payments awaiting verification can be rejected.");
        }
        String note = (reason != null && !reason.isBlank()) ? reason.trim() : "Payment not received in shop UPI account.";
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(note);
        paymentRepository.save(payment);

        order.setPaymentStatus(PaymentStatus.FAILED);
        order.transitionTo(OrderStatus.PAYMENT_FAILED, "Payment rejected by admin: " + note, "ROLE_ADMIN", adminEmail);
        orderRepository.save(order);

        notificationService.notify(
                order.getStudent(),
                order,
                "Payment Not Confirmed - " + order.getOrderCode(),
                "Your payment claim (UTR: " + payment.getGatewayReference() + ") could not be verified: " + note
                        + "\nPlease complete the UPI payment and submit the valid UTR."
        );
    }

    private void confirmPaidOrder(Payment payment, PrintOrder order, String gatewayRef) {
        payment.setStatus(PaymentStatus.PAID);
        payment.setGatewayReference(gatewayRef);
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);

        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPickupCode(generatePickupCode());
        order.setEstimatedReadyAt(LocalDateTime.now().plusMinutes(Math.max(10, order.getTotalPages() / 5L + 10)));
        order.transitionTo(
                OrderStatus.PAYMENT_CONFIRMED,
                "Payment confirmed via " + payment.getPaymentMethod().getDisplayName() + " (Ref: " + payment.getTransactionRef() + ", UTR: " + gatewayRef + ")",
                "SYSTEM",
                "system@campusprint"
        );
        order.transitionTo(
                OrderStatus.WAITING_IN_QUEUE,
                "Order added to FIFO print queue",
                "SYSTEM",
                "system@campusprint"
        );
        orderRepository.save(order);
        fifoOrderQueueService.rebuildQueue();

        int queuePos = fifoOrderQueueService.getQueuePosition(order.getId());
        notificationService.notify(
                order.getStudent(),
                order,
                "Order Confirmed - " + order.getOrderCode(),
                "Your payment of Rs. " + order.getTotalAmount() + " is confirmed (Ref: " + payment.getTransactionRef() + ").\n"
                        + "Queue Position: #" + queuePos + "\n"
                        + "Your secure collection pickup code is: " + order.getPickupCode() + "\n"
                        + "Keep this code private and show it only at pickup."
        );
        notificationService.notifyShopAdmins(
                order,
                "New Paid Print Order: " + order.getOrderCode(),
                "Student " + order.getStudent().getFullName() + " (" + order.getStudent().getUsn() + ") placed a paid order for "
                        + order.getTotalPages() + " pages."
        );
    }

    @Transactional
    public void processRefundIfPaid(PrintOrder order, String actorEmail, String reason) {
        if (order.getPaymentStatus() != PaymentStatus.PAID) {
            return;
        }
        paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).ifPresent(payment -> {
            if (payment.getStatus() == PaymentStatus.PAID) {
                PaymentProcessor processor = resolveProcessor(payment.getPaymentMethod());
                processor.refundPayment(payment);
                payment.setStatus(PaymentStatus.REFUNDED);
                paymentRepository.save(payment);

                order.setPaymentStatus(PaymentStatus.REFUNDED);
                order.transitionTo(OrderStatus.REFUND_INITIATED, "Refund initiated: " + reason, "ROLE_ADMIN", actorEmail);
                order.transitionTo(OrderStatus.REFUNDED, "Refund completed for Ref: " + payment.getTransactionRef(), "SYSTEM", "system@campusprint");
            }
        });
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<Payment> getStudentPayments(Long studentId) {
        return paymentRepository.findByStudentIdOrderByCreatedAtDesc(studentId);
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Payment getPaymentReceiptForStudent(Long paymentId, Long studentId) {
        Payment payment = paymentRepository.findWithDetailsById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment receipt not found."));
        if (!payment.getStudent().getId().equals(studentId)) {
            throw new UnauthorizedAccessException("You cannot view another student's payment receipt.");
        }
        return payment;
    }

    private PaymentProcessor resolveProcessor(PaymentMethod method) {
        return processors.stream()
                .filter(p -> p.supports(method))
                .findFirst()
                .orElseThrow(() -> new PaymentException("Unsupported payment method: " + method));
    }

    private String generatePickupCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(PICKUP_CHARS.charAt(RANDOM.nextInt(PICKUP_CHARS.length())));
        }
        return sb.toString();
    }
}
