package com.campusprint.controller;

import com.campusprint.dto.DocumentSpecDto;
import com.campusprint.dto.PaymentInitResult;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.model.entity.OrderDocument;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.model.entity.Student;
import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.PaperOrientation;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PaymentMethod;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;
import com.campusprint.model.enums.UserRole;
import com.campusprint.security.CampusUserPrincipal;
import com.campusprint.service.FifoOrderQueueService;
import com.campusprint.service.NotificationService;
import com.campusprint.service.OrderService;
import com.campusprint.service.PaymentService;
import com.campusprint.service.PriceCalculationService;
import com.campusprint.service.StudentProfileService;
import com.campusprint.service.document.DocumentMetadata;
import com.campusprint.service.document.FileStorageService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/student")
public class StudentController {

    private final OrderService orderService;
    private final PaymentService paymentService;
    private final PriceCalculationService priceCalculationService;
    private final FifoOrderQueueService fifoOrderQueueService;
    private final NotificationService notificationService;
    private final StudentProfileService studentProfileService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;

    public StudentController(OrderService orderService,
                             PaymentService paymentService,
                             PriceCalculationService priceCalculationService,
                             FifoOrderQueueService fifoOrderQueueService,
                             NotificationService notificationService,
                             StudentProfileService studentProfileService,
                             FileStorageService fileStorageService,
                             ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.priceCalculationService = priceCalculationService;
        this.fifoOrderQueueService = fifoOrderQueueService;
        this.notificationService = notificationService;
        this.studentProfileService = studentProfileService;
        this.fileStorageService = fileStorageService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        Long studentId = principal.getUserId();
        Student student = studentProfileService.getById(studentId);
        List<PrintOrder> recentOrders = orderService.getStudentOrders(studentId, null);

        model.addAttribute("student", student);
        model.addAttribute("stats", orderService.getStudentDashboardStats(studentId));
        model.addAttribute("recentOrders", recentOrders.stream().limit(5).toList());
        model.addAttribute("unreadCount", notificationService.countUnread(UserRole.ROLE_STUDENT, studentId));
        return "student/dashboard";
    }

    @GetMapping("/orders/new")
    public String newOrderPage(Model model) {
        PrintingPriceConfig config = priceCalculationService.getActivePriceConfig();
        model.addAttribute("pricing", config);
        model.addAttribute("printTypes", PrintType.values());
        model.addAttribute("paperSizes", PaperSize.values());
        model.addAttribute("printSides", PrintSide.values());
        model.addAttribute("orientations", PaperOrientation.values());
        model.addAttribute("bindingTypes", BindingType.values());
        return "student/new-order";
    }

    @PostMapping("/orders/inspect-files")
    @ResponseBody
    public ResponseEntity<?> inspectUploadedFiles(@RequestParam("files") List<MultipartFile> files) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                DocumentMetadata meta = fileStorageService.inspectFile(file);
                results.add(Map.of(
                        "valid", true,
                        "originalFilename", meta.originalFilename(),
                        "extension", meta.extension(),
                        "sizeBytes", meta.sizeBytes(),
                        "detectedPages", meta.detectedPages()
                ));
            } catch (CampusPrintException ex) {
                results.add(Map.of(
                        "valid", false,
                        "originalFilename", file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown",
                        "error", ex.getMessage()
                ));
            }
        }
        return ResponseEntity.ok(results);
    }

    @PostMapping("/orders/create")
    public String createOrder(@AuthenticationPrincipal CampusUserPrincipal principal,
                              @RequestParam("files") List<MultipartFile> files,
                              @RequestParam("specsJson") String specsJson,
                              RedirectAttributes redirectAttributes) {
        try {
            List<DocumentSpecDto> specs = objectMapper.readValue(specsJson, new TypeReference<>() {});
            PrintOrder order = orderService.createOrder(principal.getUserId(), files, specs);
            return "redirect:/student/orders/" + order.getId() + "/checkout";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/student/orders/new";
        }
    }

    @GetMapping("/orders/{id}/checkout")
    public String checkoutPage(@PathVariable Long id,
                               @AuthenticationPrincipal CampusUserPrincipal principal,
                               Model model) {
        PrintOrder order = orderService.getOrderForStudent(id, principal.getUserId());
        var activeShop = order.getPrintShop();
        model.addAttribute("order", order);
        model.addAttribute("sandboxMode", activeShop != null && activeShop.isSandboxMode());
        model.addAttribute("methods", PaymentMethod.values());
        return "student/checkout";
    }

    @PostMapping("/orders/{id}/pay/init")
    @ResponseBody
    public ResponseEntity<?> initiatePayment(@PathVariable Long id,
                                             @RequestParam PaymentMethod method,
                                             @AuthenticationPrincipal CampusUserPrincipal principal) {
        try {
            PaymentInitResult init = paymentService.initiatePayment(id, principal.getUserId(), method);
            return ResponseEntity.ok(init);
        } catch (CampusPrintException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/orders/{id}/pay/verify")
    public String verifyPayment(@PathVariable Long id,
                                @RequestParam String transactionRef,
                                @RequestParam(required = false) String gatewayCode,
                                @RequestParam(defaultValue = "false") boolean simulateFailure,
                                @AuthenticationPrincipal CampusUserPrincipal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            Payment payment = paymentService.verifyAndCompletePayment(
                    transactionRef, principal.getUserId(), gatewayCode, simulateFailure);
            if (payment.getStatus().name().equals("PAID")) {
                redirectAttributes.addFlashAttribute("successMessage",
                        "Payment confirmed! Transaction Ref: " + payment.getTransactionRef());
                return "redirect:/student/orders/" + id;
            } else if (payment.getStatus().name().equals("VERIFICATION_PENDING")) {
                redirectAttributes.addFlashAttribute("successMessage",
                        "UTR " + payment.getGatewayReference() + " submitted! Awaiting print shop verification before entering the print queue.");
                return "redirect:/student/orders/" + id;
            } else {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Payment failed: " + payment.getFailureReason() + ". Please try again.");
                return "redirect:/student/orders/" + id + "/checkout";
            }
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/student/orders/" + id + "/checkout";
        }
    }

    @GetMapping("/orders")
    public String listOrders(@RequestParam(required = false) String filter,
                             @AuthenticationPrincipal CampusUserPrincipal principal,
                             Model model) {
        model.addAttribute("orders", orderService.getStudentOrders(principal.getUserId(), filter));
        model.addAttribute("activeFilter", filter != null ? filter : "all");
        return "student/orders";
    }

    @GetMapping("/orders/{id}")
    public String orderDetail(@PathVariable Long id,
                              @AuthenticationPrincipal CampusUserPrincipal principal,
                              Model model) {
        PrintOrder order = orderService.getOrderForStudent(id, principal.getUserId());
        int queuePosition = fifoOrderQueueService.getQueuePosition(id);
        model.addAttribute("order", order);
        model.addAttribute("queuePosition", queuePosition);
        return "student/order-detail";
    }

    @GetMapping("/orders/{id}/status-poll")
    @ResponseBody
    public Map<String, Object> pollOrderStatus(@PathVariable Long id,
                                               @AuthenticationPrincipal CampusUserPrincipal principal) {
        PrintOrder order = orderService.getOrderForStudent(id, principal.getUserId());
        int queuePosition = fifoOrderQueueService.getQueuePosition(id);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", order.getStatus().name());
        payload.put("statusLabel", order.getStatus().getDisplayName());
        payload.put("paymentStatus", order.getPaymentStatus().getDisplayName());
        payload.put("queuePosition", queuePosition);
        payload.put("historyCount", order.getStatusHistory().size());
        return payload;
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancelOrder(@PathVariable Long id,
                              @AuthenticationPrincipal CampusUserPrincipal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            orderService.cancelOrderByStudent(id, principal.getUserId());
            redirectAttributes.addFlashAttribute("successMessage", "Order cancelled successfully.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/orders/" + id;
    }

    @GetMapping("/documents/{docId}/preview")
    public ResponseEntity<Resource> previewDocument(@PathVariable Long docId,
                                                    @RequestParam(defaultValue = "false") boolean download,
                                                    @AuthenticationPrincipal CampusUserPrincipal principal) {
        OrderDocument doc = orderService.getDocumentForStudent(docId, principal.getUserId());
        Resource resource = fileStorageService.loadAsResource(doc.getStoredFilename());
        String disposition = download ? "attachment" : "inline";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition + "; filename=\"" + doc.getOriginalFilename() + "\"")
                .body(resource);
    }

    @GetMapping("/payments")
    public String paymentHistory(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        model.addAttribute("payments", paymentService.getStudentPayments(principal.getUserId()));
        return "student/payments";
    }

    @GetMapping("/payments/{paymentId}/receipt")
    public String paymentReceipt(@PathVariable Long paymentId,
                                 @AuthenticationPrincipal CampusUserPrincipal principal,
                                 Model model) {
        Payment payment = paymentService.getPaymentReceiptForStudent(paymentId, principal.getUserId());
        model.addAttribute("payment", payment);
        return "student/receipt";
    }

    @GetMapping("/notifications")
    public String notifications(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        model.addAttribute("notifications",
                notificationService.getNotifications(UserRole.ROLE_STUDENT, principal.getUserId()));
        return "student/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markNotificationsRead(@AuthenticationPrincipal CampusUserPrincipal principal) {
        notificationService.markAllRead(UserRole.ROLE_STUDENT, principal.getUserId());
        return "redirect:/student/notifications";
    }

    @GetMapping("/profile")
    public String profilePage(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        model.addAttribute("student", studentProfileService.getById(principal.getUserId()));
        return "student/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@AuthenticationPrincipal CampusUserPrincipal principal,
                                @RequestParam String fullName,
                                @RequestParam String department,
                                @RequestParam Integer semester,
                                RedirectAttributes redirectAttributes) {
        try {
            studentProfileService.updateProfile(principal.getUserId(), fullName, department, semester);
            redirectAttributes.addFlashAttribute("successMessage", "Profile updated.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(@AuthenticationPrincipal CampusUserPrincipal principal,
                                 @RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes redirectAttributes) {
        try {
            studentProfileService.changePassword(principal.getUserId(), currentPassword, newPassword, confirmPassword);
            redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/profile";
    }
}
