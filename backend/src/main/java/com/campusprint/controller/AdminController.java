package com.campusprint.controller;

import com.campusprint.dto.PriceConfigDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.model.entity.OrderDocument;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.model.enums.UserRole;
import com.campusprint.repository.PaymentRepository;
import com.campusprint.security.CampusUserPrincipal;
import com.campusprint.service.FifoOrderQueueService;
import com.campusprint.service.NotificationService;
import com.campusprint.service.OrderService;
import com.campusprint.service.PaymentService;
import com.campusprint.service.PaymentSettingsService;
import com.campusprint.service.PriceCalculationService;
import com.campusprint.service.document.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final OrderService orderService;
    private final FifoOrderQueueService fifoOrderQueueService;
    private final PriceCalculationService priceCalculationService;
    private final NotificationService notificationService;
    private final PaymentRepository paymentRepository;
    private final FileStorageService fileStorageService;
    private final PaymentSettingsService paymentSettingsService;
    private final PaymentService paymentService;

    public AdminController(OrderService orderService,
                           FifoOrderQueueService fifoOrderQueueService,
                           PriceCalculationService priceCalculationService,
                           NotificationService notificationService,
                           PaymentRepository paymentRepository,
                           FileStorageService fileStorageService,
                           PaymentSettingsService paymentSettingsService,
                           PaymentService paymentService) {
        this.orderService = orderService;
        this.fifoOrderQueueService = fifoOrderQueueService;
        this.priceCalculationService = priceCalculationService;
        this.notificationService = notificationService;
        this.paymentRepository = paymentRepository;
        this.fileStorageService = fileStorageService;
        this.paymentSettingsService = paymentSettingsService;
        this.paymentService = paymentService;
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        model.addAttribute("stats", orderService.getAdminDashboardStats());
        model.addAttribute("nextOrder", fifoOrderQueueService.peekNextOrder().orElse(null));
        model.addAttribute("queuePreview", fifoOrderQueueService.getPendingQueue().stream().limit(5).toList());
        model.addAttribute("recentOrders", orderService.searchOrders(null, null, null, null, null, null).stream().limit(8).toList());
        model.addAttribute("unreadCount", notificationService.countUnread(UserRole.ROLE_ADMIN, principal.getUserId()));
        return "admin/dashboard";
    }

    @GetMapping("/queue")
    public String fifoQueue(Model model) {
        model.addAttribute("queue", fifoOrderQueueService.getPendingQueue());
        model.addAttribute("nextOrder", fifoOrderQueueService.peekNextOrder().orElse(null));
        return "admin/queue";
    }

    @GetMapping("/orders")
    public String orders(@RequestParam(required = false) String keyword,
                         @RequestParam(required = false) String department,
                         @RequestParam(required = false) OrderStatus status,
                         @RequestParam(required = false) PaymentStatus paymentStatus,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                         Model model) {
        List<PrintOrder> orders = orderService.searchOrders(keyword, department, status, paymentStatus, fromDate, toDate);
        model.addAttribute("orders", orders);
        model.addAttribute("keyword", keyword);
        model.addAttribute("department", department);
        model.addAttribute("status", status);
        model.addAttribute("paymentStatus", paymentStatus);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("allStatuses", OrderStatus.values());
        model.addAttribute("paymentStatuses", PaymentStatus.values());
        return "admin/orders";
    }

    @GetMapping("/orders/export")
    public ResponseEntity<byte[]> exportOrdersCsv(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String department,
                                                  @RequestParam(required = false) OrderStatus status,
                                                  @RequestParam(required = false) PaymentStatus paymentStatus,
                                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        List<PrintOrder> orders = orderService.searchOrders(keyword, department, status, paymentStatus, fromDate, toDate);
        StringBuilder csv = new StringBuilder("Order Code,Student Name,USN,Department,Total Pages,Total Amount,Payment Status,Order Status,Submitted At\n");
        for (PrintOrder o : orders) {
            csv.append(escapeCsv(o.getOrderCode())).append(',')
                    .append(escapeCsv(o.getStudent().getFullName())).append(',')
                    .append(escapeCsv(o.getStudent().getUsn())).append(',')
                    .append(escapeCsv(o.getStudent().getDepartment())).append(',')
                    .append(o.getTotalPages()).append(',')
                    .append(o.getTotalAmount()).append(',')
                    .append(o.getPaymentStatus()).append(',')
                    .append(o.getStatus()).append(',')
                    .append(o.getSubmittedAt()).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"campusprint-orders-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/orders/{id}")
    public String orderDetail(@PathVariable Long id, Model model) {
        PrintOrder order = orderService.getOrderForAdmin(id);
        model.addAttribute("order", order);
        model.addAttribute("queuePosition", fifoOrderQueueService.getQueuePosition(id));
        model.addAttribute("latestPayment", paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(id).orElse(null));
        return "admin/order-detail";
    }

    @PostMapping("/orders/{id}/payment/approve")
    public String approvePayment(@PathVariable Long id,
                                 @RequestParam(defaultValue = "detail") String returnTo,
                                 @AuthenticationPrincipal CampusUserPrincipal principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            paymentService.adminApprovePayment(id, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Payment approved! Order confirmed and added to FIFO print queue.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "payments".equals(returnTo) ? "redirect:/admin/payments" : "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/payment/reject")
    public String rejectPayment(@PathVariable Long id,
                                @RequestParam(required = false) String reason,
                                @RequestParam(defaultValue = "detail") String returnTo,
                                @AuthenticationPrincipal CampusUserPrincipal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            paymentService.adminRejectPayment(id, reason, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Payment rejected as not received; student notified.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "payments".equals(returnTo) ? "redirect:/admin/payments" : "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/accept")
    public String acceptOrder(@PathVariable Long id,
                              @AuthenticationPrincipal CampusUserPrincipal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            orderService.acceptOrder(id, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Order accepted.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/reject")
    public String rejectOrder(@PathVariable Long id,
                              @RequestParam String reason,
                              @AuthenticationPrincipal CampusUserPrincipal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            orderService.rejectOrder(id, reason, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Order rejected and student notified.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/start-printing")
    public String startPrinting(@PathVariable Long id,
                                @RequestParam(defaultValue = "detail") String returnTo,
                                @AuthenticationPrincipal CampusUserPrincipal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            orderService.startPrinting(id, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Printing started! Queue updated.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "queue".equals(returnTo) ? "redirect:/admin/queue" : "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/complete-printing")
    public String completePrinting(@PathVariable Long id,
                                   @AuthenticationPrincipal CampusUserPrincipal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            orderService.completePrinting(id, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Printing marked completed.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/mark-ready")
    public String markReady(@PathVariable Long id,
                            @AuthenticationPrincipal CampusUserPrincipal principal,
                            RedirectAttributes redirectAttributes) {
        try {
            orderService.markReadyForCollection(id, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Order marked Ready for Collection.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/orders/{id}/collect")
    public String verifyAndCollect(@PathVariable Long id,
                                   @RequestParam String pickupCode,
                                   @AuthenticationPrincipal CampusUserPrincipal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            orderService.verifyPickupAndCollect(id, pickupCode, principal.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Pickup code verified! Order marked as Collected.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @GetMapping("/documents/{docId}/download")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long docId,
                                                     @RequestParam(defaultValue = "false") boolean inline) {
        OrderDocument doc = orderService.getDocumentForAdmin(docId);
        Resource resource = fileStorageService.loadAsResource(doc.getStoredFilename());
        String disposition = inline ? "inline" : "attachment";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition + "; filename=\"" + doc.getOriginalFilename() + "\"")
                .body(resource);
    }

    @GetMapping("/pricing")
    public String pricingPage(Model model) {
        PrintingPriceConfig cfg = priceCalculationService.getActivePriceConfig();
        PriceConfigDto dto = new PriceConfigDto();
        dto.setBwSingleSideRate(cfg.getBwSingleSideRate());
        dto.setBwDoubleSideRate(cfg.getBwDoubleSideRate());
        dto.setColorSingleSideRate(cfg.getColorSingleSideRate());
        dto.setColorDoubleSideRate(cfg.getColorDoubleSideRate());
        dto.setA3Multiplier(cfg.getA3Multiplier());
        dto.setSpiralBindingFee(cfg.getSpiralBindingFee());
        dto.setStaplingFee(cfg.getStaplingFee());
        model.addAttribute("priceConfigDto", dto);
        model.addAttribute("currentConfig", cfg);
        return "admin/pricing";
    }

    @PostMapping("/pricing")
    public String updatePricing(@Valid @ModelAttribute("priceConfigDto") PriceConfigDto dto,
                                BindingResult bindingResult,
                                @AuthenticationPrincipal CampusUserPrincipal principal,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("currentConfig", priceCalculationService.getActivePriceConfig());
            return "admin/pricing";
        }
        priceCalculationService.updatePriceConfig(dto, principal.getUsername());
        redirectAttributes.addFlashAttribute("successMessage", "Printing prices updated successfully.");
        return "redirect:/admin/pricing";
    }

    @GetMapping("/payments")
    public String payments(Model model) {
        model.addAttribute("payments", paymentRepository.findAllByOrderByCreatedAtDesc());
        return "admin/payments";
    }

    @GetMapping("/payment-settings")
    public String paymentSettings(Model model) {
        var shop = paymentSettingsService.getActiveShop();
        model.addAttribute("shop", shop);
        model.addAttribute("resolvedUpiId", paymentSettingsService.resolveUpiId(shop));
        model.addAttribute("resolvedMerchantName", paymentSettingsService.resolveMerchantName(shop));
        model.addAttribute("customQrBase64", paymentSettingsService.loadCustomQrBase64(shop));
        return "admin/payment-settings";
    }

    @PostMapping("/payment-settings")
    public String updatePaymentSettings(@RequestParam String upiId,
                                        @RequestParam String merchantName,
                                        @RequestParam(defaultValue = "false") boolean useCustomQr,
                                        @RequestParam(defaultValue = "false") boolean sandboxMode,
                                        @RequestParam(value = "qrFile", required = false) MultipartFile qrFile,
                                        RedirectAttributes redirectAttributes) {
        try {
            paymentSettingsService.updateSettings(upiId, merchantName, useCustomQr, sandboxMode, qrFile);
            redirectAttributes.addFlashAttribute("successMessage", "UPI & QR payment settings updated successfully.");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/payment-settings";
    }

    @PostMapping("/payment-settings/remove-qr")
    public String removeCustomQr(RedirectAttributes redirectAttributes) {
        paymentSettingsService.removeCustomQr();
        redirectAttributes.addFlashAttribute("successMessage", "Custom QR removed; using dynamic UPI QR.");
        return "redirect:/admin/payment-settings";
    }

    @GetMapping("/notifications")
    public String notifications(@AuthenticationPrincipal CampusUserPrincipal principal, Model model) {
        model.addAttribute("notifications",
                notificationService.getNotifications(UserRole.ROLE_ADMIN, principal.getUserId()));
        return "admin/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead(@AuthenticationPrincipal CampusUserPrincipal principal) {
        notificationService.markAllRead(UserRole.ROLE_ADMIN, principal.getUserId());
        return "redirect:/admin/notifications";
    }

    private String escapeCsv(String val) {
        if (val == null) return "";
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }
}
