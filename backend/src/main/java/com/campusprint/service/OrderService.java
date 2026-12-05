package com.campusprint.service;

import com.campusprint.dto.DocumentSpecDto;
import com.campusprint.dto.PriceBreakdownDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.InvalidOrderStateException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.exception.UnauthorizedAccessException;
import com.campusprint.model.entity.OrderDocument;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.model.entity.PrintingRequirement;
import com.campusprint.model.entity.Student;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.repository.OrderDocumentRepository;
import com.campusprint.repository.PrintOrderRepository;
import com.campusprint.repository.PrintShopRepository;
import com.campusprint.repository.StudentRepository;
import com.campusprint.service.document.DocumentMetadata;
import com.campusprint.service.document.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class OrderService {

    private static final Set<OrderStatus> PENDING_STUDENT_STATUSES = Set.of(
            OrderStatus.ORDER_PLACED,
            OrderStatus.PAYMENT_CONFIRMED,
            OrderStatus.ORDER_ACCEPTED,
            OrderStatus.WAITING_IN_QUEUE,
            OrderStatus.PRINTING_IN_PROGRESS,
            OrderStatus.PRINTING_COMPLETED,
            OrderStatus.READY_FOR_COLLECTION
    );

    private final PrintOrderRepository orderRepository;
    private final OrderDocumentRepository documentRepository;
    private final StudentRepository studentRepository;
    private final PrintShopRepository printShopRepository;
    private final FileStorageService fileStorageService;
    private final PriceCalculationService priceCalculationService;
    private final FifoOrderQueueService fifoOrderQueueService;
    private final NotificationService notificationService;
    private final PaymentService paymentService;

    public OrderService(PrintOrderRepository orderRepository,
                        OrderDocumentRepository documentRepository,
                        StudentRepository studentRepository,
                        PrintShopRepository printShopRepository,
                        FileStorageService fileStorageService,
                        PriceCalculationService priceCalculationService,
                        FifoOrderQueueService fifoOrderQueueService,
                        NotificationService notificationService,
                        PaymentService paymentService) {
        this.orderRepository = orderRepository;
        this.documentRepository = documentRepository;
        this.studentRepository = studentRepository;
        this.printShopRepository = printShopRepository;
        this.fileStorageService = fileStorageService;
        this.priceCalculationService = priceCalculationService;
        this.fifoOrderQueueService = fifoOrderQueueService;
        this.notificationService = notificationService;
        this.paymentService = paymentService;
    }

    @Transactional
    public PrintOrder createOrder(Long studentId, List<MultipartFile> files, List<DocumentSpecDto> specs) {
        if (files == null || files.isEmpty()) {
            throw new CampusPrintException("Please upload at least one document.");
        }
        if (specs == null || specs.size() != files.size()) {
            throw new CampusPrintException("Printing specifications must match uploaded files.");
        }

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        PrintShop shop = printShopRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("No active print shop available."));
        PrintingPriceConfig priceConfig = priceCalculationService.getActivePriceConfig();

        PrintOrder order = new PrintOrder();
        order.setOrderCode(generateUniqueOrderCode());
        order.setStudent(student);
        order.setPrintShop(shop);
        order.setStatus(OrderStatus.ORDER_PLACED);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setSubmittedAt(LocalDateTime.now());

        int grandTotalPages = 0;
        BigDecimal grandTotalAmount = BigDecimal.ZERO;

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);
            DocumentSpecDto spec = specs.get(i);

            DocumentMetadata meta = fileStorageService.inspectFile(file);
            String storedFilename = fileStorageService.store(file, meta.extension());

            int effectiveTotalPages = spec.getTotalPages() > 0 ? spec.getTotalPages() : meta.detectedPages();
            if ("pdf".equalsIgnoreCase(meta.extension())) {
                effectiveTotalPages = meta.detectedPages();
            }
            spec.setTotalPages(effectiveTotalPages);

            PriceBreakdownDto breakdown = priceCalculationService.calculateDocumentPrice(spec, priceConfig);

            OrderDocument doc = new OrderDocument();
            doc.setOriginalFilename(meta.originalFilename());
            doc.setStoredFilename(storedFilename);
            doc.setContentType(meta.contentType());
            doc.setFileSizeBytes(meta.sizeBytes());
            doc.setDetectedPageCount(effectiveTotalPages);

            PrintingRequirement req = new PrintingRequirement();
            req.setDocumentTitle(
                    (spec.getDocumentTitle() != null && !spec.getDocumentTitle().isBlank())
                            ? spec.getDocumentTitle().trim()
                            : meta.originalFilename()
            );
            req.setCopies(Math.max(1, spec.getCopies()));
            req.setPageRange(
                    (spec.getPageRange() != null && !spec.getPageRange().isBlank())
                            ? spec.getPageRange().trim()
                            : "ALL"
            );
            req.setBillablePages(breakdown.billablePages());
            req.setPrintType(spec.getPrintType());
            req.setPaperSize(spec.getPaperSize());
            req.setPrintSide(spec.getPrintSide());
            req.setOrientation(spec.getOrientation());
            req.setBindingType(spec.getBindingType());
            req.setAdditionalInstructions(spec.getAdditionalInstructions());
            req.setLineTotal(breakdown.lineTotal());

            doc.attachRequirement(req);
            order.addDocument(doc);

            grandTotalPages += breakdown.billablePages() * req.getCopies();
            grandTotalAmount = grandTotalAmount.add(breakdown.lineTotal());
        }

        order.setTotalPages(grandTotalPages);
        order.setTotalAmount(grandTotalAmount);
        order.recordInitialHistory("Order placed by student; awaiting payment.", "ROLE_STUDENT", student.getEmail());

        return orderRepository.save(order);
    }

    public StudentDashboardStats getStudentDashboardStats(Long studentId) {
        long total = orderRepository.countByStudentId(studentId);
        long pending = orderRepository.countByStudentIdAndStatusIn(studentId, PENDING_STUDENT_STATUSES);
        long completed = orderRepository.countByStudentIdAndStatusIn(
                studentId, Set.of(OrderStatus.COLLECTED, OrderStatus.READY_FOR_COLLECTION));
        return new StudentDashboardStats(total, pending, completed);
    }

    public List<PrintOrder> getStudentOrders(Long studentId, String filter) {
        List<PrintOrder> orders = orderRepository.findByStudentIdOrderBySubmittedAtDesc(studentId);
        if ("pending".equalsIgnoreCase(filter)) {
            return orders.stream().filter(o -> PENDING_STUDENT_STATUSES.contains(o.getStatus())).toList();
        }
        if ("completed".equalsIgnoreCase(filter)) {
            return orders.stream().filter(o -> o.getStatus() == OrderStatus.COLLECTED).toList();
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public PrintOrder getOrderForStudent(Long orderId, Long studentId) {
        PrintOrder order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (!order.getStudent().getId().equals(studentId)) {
            throw new UnauthorizedAccessException("Access denied: you can only view your own orders.");
        }
        order.getStatusHistory().size();
        return order;
    }

    @Transactional(readOnly = true)
    public OrderDocument getDocumentForStudent(Long documentId, Long studentId) {
        OrderDocument doc = documentRepository.findWithOrderById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found."));
        if (!doc.getOrder().getStudent().getId().equals(studentId)) {
            throw new UnauthorizedAccessException("Access denied: you cannot view another student's document.");
        }
        return doc;
    }

    @Transactional
    public void cancelOrderByStudent(Long orderId, Long studentId) {
        PrintOrder order = getOrderForStudent(orderId, studentId);
        if (order.getStatus() == OrderStatus.PRINTING_IN_PROGRESS
                || order.getStatus() == OrderStatus.PRINTING_COMPLETED
                || order.getStatus() == OrderStatus.READY_FOR_COLLECTION
                || order.getStatus() == OrderStatus.COLLECTED) {
            throw new InvalidOrderStateException("Orders already in printing or ready for collection cannot be cancelled.");
        }
        order.transitionTo(OrderStatus.ORDER_CANCELLED, "Cancelled by student", "ROLE_STUDENT", order.getStudent().getEmail());
        paymentService.processRefundIfPaid(order, order.getStudent().getEmail(), "Order cancelled by student");
        orderRepository.save(order);
        fifoOrderQueueService.rebuildQueue();

        notificationService.notify(
                order.getStudent(),
                order,
                "Order Cancelled - " + order.getOrderCode(),
                "Your order " + order.getOrderCode() + " has been cancelled."
                        + (order.getPaymentStatus() == PaymentStatus.REFUNDED ? " Your payment has been refunded." : "")
        );
    }

    // ========================================================================
    // Administrator Operations
    // ========================================================================

    public AdminDashboardStats getAdminDashboardStats() {
        long totalOrders = orderRepository.count();
        long newOrders = orderRepository.countByStatus(OrderStatus.PAYMENT_CONFIRMED)
                + orderRepository.countByStatus(OrderStatus.WAITING_IN_QUEUE);
        long pendingQueue = orderRepository.countByStatusIn(
                Set.of(OrderStatus.PAYMENT_CONFIRMED, OrderStatus.ORDER_ACCEPTED, OrderStatus.WAITING_IN_QUEUE));
        long inProgress = orderRepository.countByStatus(OrderStatus.PRINTING_IN_PROGRESS);
        long completedPrinting = orderRepository.countByStatusIn(
                Set.of(OrderStatus.PRINTING_COMPLETED, OrderStatus.READY_FOR_COLLECTION));
        long collected = orderRepository.countByStatus(OrderStatus.COLLECTED);
        long cancelled = orderRepository.countByStatusIn(
                Set.of(OrderStatus.ORDER_CANCELLED, OrderStatus.ORDER_REJECTED, OrderStatus.REFUNDED));
        BigDecimal totalRevenue = orderRepository.sumTotalAmountByPaymentStatus(PaymentStatus.PAID);
        long pendingPayments = orderRepository.countByPaymentStatus(PaymentStatus.PENDING);

        return new AdminDashboardStats(
                totalOrders, newOrders, pendingQueue, inProgress, completedPrinting,
                collected, cancelled, totalRevenue, pendingPayments
        );
    }

    @Transactional(readOnly = true)
    public List<PrintOrder> searchOrders(String keyword,
                                         String department,
                                         OrderStatus status,
                                         PaymentStatus paymentStatus,
                                         LocalDate fromDate,
                                         LocalDate toDate) {
        LocalDateTime from = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime to = toDate != null ? toDate.atTime(23, 59, 59) : null;
        return orderRepository.searchOrders(keyword, department, status, paymentStatus, from, to);
    }

    @Transactional(readOnly = true)
    public PrintOrder getOrderForAdmin(Long orderId) {
        PrintOrder order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        order.getStatusHistory().size();
        return order;
    }

    @Transactional(readOnly = true)
    public OrderDocument getDocumentForAdmin(Long documentId) {
        return documentRepository.findWithOrderById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found."));
    }

    @Transactional
    public void acceptOrder(Long orderId, String adminEmail) {
        PrintOrder order = getOrderForAdmin(orderId);
        if (order.getStatus() == OrderStatus.WAITING_IN_QUEUE) {
            order.recordInitialHistory("Order reviewed and confirmed in queue by shop admin.", "ROLE_ADMIN", adminEmail);
        } else {
            order.transitionTo(OrderStatus.ORDER_ACCEPTED, "Order accepted by print shop admin.", "ROLE_ADMIN", adminEmail);
            order.transitionTo(OrderStatus.WAITING_IN_QUEUE, "Queued for printing (FIFO).", "ROLE_ADMIN", adminEmail);
        }
        orderRepository.save(order);
        fifoOrderQueueService.rebuildQueue();
        notificationService.notify(
                order.getStudent(),
                order,
                "Order Accepted - " + order.getOrderCode(),
                "Your print order " + order.getOrderCode() + " has been accepted and is in the print queue."
        );
    }

    @Transactional
    public void rejectOrder(Long orderId, String reason, String adminEmail) {
        if (reason == null || reason.isBlank()) {
            throw new CampusPrintException("Please provide a rejection reason.");
        }
        PrintOrder order = getOrderForAdmin(orderId);
        order.setRejectionReason(reason.trim());
        order.transitionTo(OrderStatus.ORDER_REJECTED, "Rejected by admin: " + reason.trim(), "ROLE_ADMIN", adminEmail);
        paymentService.processRefundIfPaid(order, adminEmail, reason.trim());
        orderRepository.save(order);
        fifoOrderQueueService.rebuildQueue();

        notificationService.notify(
                order.getStudent(),
                order,
                "Order Rejected - " + order.getOrderCode(),
                "Your order " + order.getOrderCode() + " was rejected. Reason: " + reason.trim()
                        + (order.getPaymentStatus() == PaymentStatus.REFUNDED ? "\nA full refund has been processed." : "")
        );
    }

    @Transactional
    public void startPrinting(Long orderId, String adminEmail) {
        PrintOrder order = getOrderForAdmin(orderId);
        order.transitionTo(OrderStatus.PRINTING_IN_PROGRESS, "Printing started by shop operator.", "ROLE_ADMIN", adminEmail);
        orderRepository.save(order);
        fifoOrderQueueService.rebuildQueue();

        notificationService.notify(
                order.getStudent(),
                order,
                "Printing Started - " + order.getOrderCode(),
                "Your documents for order " + order.getOrderCode() + " are now printing!"
        );
    }

    @Transactional
    public void completePrinting(Long orderId, String adminEmail) {
        PrintOrder order = getOrderForAdmin(orderId);
        order.transitionTo(OrderStatus.PRINTING_COMPLETED, "Printing and finishing completed.", "ROLE_ADMIN", adminEmail);
        orderRepository.save(order);

        notificationService.notify(
                order.getStudent(),
                order,
                "Printing Completed - " + order.getOrderCode(),
                "Printing for order " + order.getOrderCode() + " is complete. Packaging for pickup."
        );
    }

    @Transactional
    public void markReadyForCollection(Long orderId, String adminEmail) {
        PrintOrder order = getOrderForAdmin(orderId);
        if (order.getStatus() == OrderStatus.PRINTING_IN_PROGRESS) {
            order.transitionTo(OrderStatus.PRINTING_COMPLETED, "Printing completed.", "ROLE_ADMIN", adminEmail);
        }
        order.transitionTo(OrderStatus.READY_FOR_COLLECTION, "Ready at CampusPrint pickup counter.", "ROLE_ADMIN", adminEmail);
        orderRepository.save(order);

        notificationService.notify(
                order.getStudent(),
                order,
                "Ready for Collection - " + order.getOrderCode(),
                "Your printed documents for order " + order.getOrderCode() + " are ready for collection at "
                        + order.getPrintShop().getLocation() + ".\nPlease present your pickup verification code: "
                        + order.getPickupCode()
        );
    }

    @Transactional
    public void verifyPickupAndCollect(Long orderId, String pickupCode, String adminEmail) {
        PrintOrder order = getOrderForAdmin(orderId);
        if (order.getStatus() != OrderStatus.READY_FOR_COLLECTION) {
            throw new InvalidOrderStateException("Order must be Ready for Collection before verifying pickup.");
        }
        if (!order.matchesPickupCode(pickupCode)) {
            throw new CampusPrintException("Invalid pickup verification code! Please verify with the student.");
        }
        order.transitionTo(OrderStatus.COLLECTED, "Pickup code verified; documents handed over.", "ROLE_ADMIN", adminEmail);
        orderRepository.save(order);

        notificationService.notify(
                order.getStudent(),
                order,
                "Order Collected - " + order.getOrderCode(),
                "Thank you! Your order " + order.getOrderCode() + " has been collected."
        );
    }

    private String generateUniqueOrderCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "CP-" + datePart + "-" + String.format("%04d", ThreadLocalRandom.current().nextInt(1000, 10000));
            if (orderRepository.findByOrderCode(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "CP-" + System.currentTimeMillis();
    }

    public record StudentDashboardStats(long totalOrders, long pendingOrders, long completedOrders) {
    }

    public record AdminDashboardStats(
            long totalOrders,
            long newOrders,
            long pendingQueue,
            long inProgress,
            long completedPrinting,
            long collected,
            long cancelled,
            BigDecimal totalRevenue,
            long pendingPayments
    ) {
    }
}
