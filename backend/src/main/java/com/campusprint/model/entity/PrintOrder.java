package com.campusprint.model.entity;

import com.campusprint.exception.InvalidOrderStateException;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PrintOrder domain entity with encapsulated lifecycle state machine and FIFO submission timestamp.
 */
@Entity
@Table(name = "print_orders")
public class PrintOrder extends BaseEntity {

    private static final Map<OrderStatus, Set<OrderStatus>> VALID_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        VALID_TRANSITIONS.put(OrderStatus.ORDER_PLACED,
                EnumSet.of(OrderStatus.PAYMENT_PENDING_VERIFICATION, OrderStatus.PAYMENT_CONFIRMED, OrderStatus.PAYMENT_FAILED, OrderStatus.ORDER_CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.PAYMENT_PENDING_VERIFICATION,
                EnumSet.of(OrderStatus.PAYMENT_CONFIRMED, OrderStatus.PAYMENT_FAILED, OrderStatus.ORDER_CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.PAYMENT_FAILED,
                EnumSet.of(OrderStatus.PAYMENT_PENDING_VERIFICATION, OrderStatus.PAYMENT_CONFIRMED, OrderStatus.ORDER_CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.PAYMENT_CONFIRMED,
                EnumSet.of(OrderStatus.ORDER_ACCEPTED, OrderStatus.WAITING_IN_QUEUE, OrderStatus.ORDER_REJECTED, OrderStatus.ORDER_CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.ORDER_ACCEPTED,
                EnumSet.of(OrderStatus.WAITING_IN_QUEUE, OrderStatus.PRINTING_IN_PROGRESS, OrderStatus.ORDER_REJECTED));
        VALID_TRANSITIONS.put(OrderStatus.WAITING_IN_QUEUE,
                EnumSet.of(OrderStatus.PRINTING_IN_PROGRESS, OrderStatus.ORDER_REJECTED, OrderStatus.ORDER_CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.PRINTING_IN_PROGRESS,
                EnumSet.of(OrderStatus.PRINTING_COMPLETED));
        VALID_TRANSITIONS.put(OrderStatus.PRINTING_COMPLETED,
                EnumSet.of(OrderStatus.READY_FOR_COLLECTION));
        VALID_TRANSITIONS.put(OrderStatus.READY_FOR_COLLECTION,
                EnumSet.of(OrderStatus.COLLECTED));
        VALID_TRANSITIONS.put(OrderStatus.ORDER_REJECTED,
                EnumSet.of(OrderStatus.REFUND_INITIATED, OrderStatus.REFUNDED));
        VALID_TRANSITIONS.put(OrderStatus.ORDER_CANCELLED,
                EnumSet.of(OrderStatus.REFUND_INITIATED, OrderStatus.REFUNDED));
        VALID_TRANSITIONS.put(OrderStatus.REFUND_INITIATED,
                EnumSet.of(OrderStatus.REFUNDED));
        VALID_TRANSITIONS.put(OrderStatus.COLLECTED, EnumSet.noneOf(OrderStatus.class));
        VALID_TRANSITIONS.put(OrderStatus.REFUNDED, EnumSet.noneOf(OrderStatus.class));
    }

    @Column(name = "order_code", nullable = false, unique = true, length = 32)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "print_shop_id", nullable = false)
    private PrintShop printShop;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40, columnDefinition = "VARCHAR(40)")
    private OrderStatus status = OrderStatus.ORDER_PLACED;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 32, columnDefinition = "VARCHAR(32)")
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "total_pages", nullable = false)
    private int totalPages;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "pickup_code", length = 16)
    private String pickupCode;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(name = "estimated_ready_at")
    private LocalDateTime estimatedReadyAt;

    @Column(name = "collected_at")
    private LocalDateTime collectedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderDocument> documents = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    public void addDocument(OrderDocument document) {
        document.setOrder(this);
        this.documents.add(document);
    }

    public void transitionTo(OrderStatus nextStatus, String remarks, String actorRole, String actorEmail) {
        Set<OrderStatus> allowed = VALID_TRANSITIONS.getOrDefault(this.status, EnumSet.noneOf(OrderStatus.class));
        if (!allowed.contains(nextStatus)) {
            throw new InvalidOrderStateException(
                    "Cannot transition order " + orderCode + " from " + this.status + " to " + nextStatus);
        }
        this.status = nextStatus;
        if (nextStatus == OrderStatus.COLLECTED) {
            this.collectedAt = LocalDateTime.now();
        }
        OrderStatusHistory history = new OrderStatusHistory(this, nextStatus, remarks, actorRole, actorEmail);
        this.statusHistory.add(history);
    }

    public void recordInitialHistory(String remarks, String actorRole, String actorEmail) {
        this.statusHistory.add(new OrderStatusHistory(this, this.status, remarks, actorRole, actorEmail));
    }

    public boolean matchesPickupCode(String candidateCode) {
        return this.pickupCode != null
                && candidateCode != null
                && this.pickupCode.equalsIgnoreCase(candidateCode.trim());
    }

    public String getOrderCode() {
        return orderCode;
    }

    public void setOrderCode(String orderCode) {
        this.orderCode = orderCode;
    }

    public Student getStudent() {
        return student;
    }

    public void setStudent(Student student) {
        this.student = student;
    }

    public PrintShop getPrintShop() {
        return printShop;
    }

    public void setPrintShop(PrintShop printShop) {
        this.printShop = printShop;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getPickupCode() {
        return pickupCode;
    }

    public void setPickupCode(String pickupCode) {
        this.pickupCode = pickupCode;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getEstimatedReadyAt() {
        return estimatedReadyAt;
    }

    public void setEstimatedReadyAt(LocalDateTime estimatedReadyAt) {
        this.estimatedReadyAt = estimatedReadyAt;
    }

    public LocalDateTime getCollectedAt() {
        return collectedAt;
    }

    public List<OrderDocument> getDocuments() {
        return documents;
    }

    public List<OrderStatusHistory> getStatusHistory() {
        return statusHistory;
    }
}
