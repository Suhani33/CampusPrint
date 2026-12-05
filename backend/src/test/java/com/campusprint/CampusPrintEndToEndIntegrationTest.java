package com.campusprint;

import com.campusprint.dto.DocumentSpecDto;
import com.campusprint.dto.PaymentInitResult;
import com.campusprint.dto.QueuedOrderDto;
import com.campusprint.dto.StudentRegistrationDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.PaymentException;
import com.campusprint.exception.UnauthorizedAccessException;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.Student;
import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaperOrientation;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PaymentMethod;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;
import com.campusprint.security.AdminUserDetailsService;
import com.campusprint.security.StudentUserDetailsService;
import com.campusprint.service.EmailSender;
import com.campusprint.service.FifoOrderQueueService;
import com.campusprint.service.OrderService;
import com.campusprint.service.OtpService;
import com.campusprint.service.PaymentService;
import com.campusprint.service.PaymentSettingsService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampusPrintEndToEndIntegrationTest {

    @Autowired private OtpService otpService;
    @Autowired private EmailSender emailSender;
    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentSettingsService paymentSettingsService;
    @Autowired private FifoOrderQueueService fifoOrderQueueService;
    @Autowired private AdminUserDetailsService adminUserDetailsService;
    @Autowired private StudentUserDetailsService studentUserDetailsService;
    @Autowired private MockMvc mockMvc;

    @Test
    void fullWorkflowRegistrationOrderPaymentFifoQueueSecurityAndPickup() throws Exception {
        // 1. Reject non-college email domain
        StudentRegistrationDto badReg = buildReg("Bad User", "user@gmail.com", "1CP24CS099");
        assertThrows(CampusPrintException.class, () -> otpService.initiateRegistration(badReg));

        // 2. Register two students with OTP verification (including @nie.ac.in)
        Student s1 = registerAndVerify("Student Alpha", "2025cs_suhaninagappagouda_g@nie.ac.in", "1CP24CS001");
        Student s2 = registerAndVerify("Student Beta", "beta@campus.edu", "1CP24CS002");

        // 3. Create 3-page PDF and 1 PNG image in memory
        MockMultipartFile pdfFile = createSamplePdf("notes.pdf", 3);
        MockMultipartFile pngFile = createSamplePng("diagram.png");

        DocumentSpecDto pdfSpec = new DocumentSpecDto();
        pdfSpec.setDocumentTitle("OS Notes");
        pdfSpec.setCopies(1);
        pdfSpec.setPrintType(PrintType.BLACK_AND_WHITE);
        pdfSpec.setPaperSize(PaperSize.A4);
        pdfSpec.setPrintSide(PrintSide.SINGLE_SIDE);
        pdfSpec.setOrientation(PaperOrientation.PORTRAIT);
        pdfSpec.setBindingType(BindingType.STAPLING);

        DocumentSpecDto pngSpec = new DocumentSpecDto();
        pngSpec.setDocumentTitle("Architecture Diagram");
        pngSpec.setCopies(1);
        pngSpec.setPrintType(PrintType.COLOR);
        pngSpec.setPaperSize(PaperSize.A4);
        pngSpec.setPrintSide(PrintSide.SINGLE_SIDE);
        pngSpec.setOrientation(PaperOrientation.LANDSCAPE);
        pngSpec.setBindingType(BindingType.NONE);

        // 4. Student 1 places Order 1 (3 B&W + 5 stapling + 5 color = 14.50)
        PrintOrder order1 = orderService.createOrder(s1.getId(), List.of(pdfFile, pngFile), List.of(pdfSpec, pngSpec));
        assertEquals(4, order1.getTotalPages());

        // 5. Student 2 places Order 2
        PrintOrder order2 = orderService.createOrder(s2.getId(), List.of(createSamplePdf("lab.pdf", 2)), List.of(pdfSpec));

        // 6. Enable Sandbox Mode for instant QR & Sandbox Gateway tests
        paymentSettingsService.updateSettings("suhanigouda33@oksbi", "suhani Gouda", false, true, null);
        PaymentInitResult init1 = paymentService.initiatePayment(order1.getId(), s1.getId(), PaymentMethod.QR_CODE);
        assertNotNull(init1.qrCodeBase64());
        paymentService.verifyAndCompletePayment(init1.transactionRef(), s1.getId(), null, false);

        // Prevent duplicate payment on Order 1
        assertThrows(PaymentException.class,
                () -> paymentService.initiatePayment(order1.getId(), s1.getId(), PaymentMethod.UPI));

        PaymentInitResult init2 = paymentService.initiatePayment(order2.getId(), s2.getId(), PaymentMethod.SANDBOX_GATEWAY);
        paymentService.verifyAndCompletePayment(init2.transactionRef(), s2.getId(), null, false);

        // 7. Verify FIFO Queue Ordering: Order 1 = #1, Order 2 = #2
        List<QueuedOrderDto> queue = fifoOrderQueueService.getPendingQueue();
        assertEquals(2, queue.size());
        assertEquals(order1.getOrderCode(), queue.get(0).orderCode());
        assertEquals(1, queue.get(0).queuePosition());
        assertEquals(order2.getOrderCode(), queue.get(1).orderCode());
        assertEquals(2, queue.get(1).queuePosition());

        // 8. Verify IDOR protection: Student 2 cannot access Student 1's order
        assertThrows(UnauthorizedAccessException.class, () -> orderService.getOrderForStudent(order1.getId(), s2.getId()));

        // 9. Verify Role Separation via MockMvc
        mockMvc.perform(get("/admin/dashboard").with(user(studentUserDetailsService.loadUserByUsername("2025cs_suhaninagappagouda_g@nie.ac.in"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/dashboard").with(user(adminUserDetailsService.loadUserByUsername("admin@campus.edu"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/login")).andExpect(status().isOk());
        mockMvc.perform(get("/student/dashboard").with(user(studentUserDetailsService.loadUserByUsername("2025cs_suhaninagappagouda_g@nie.ac.in"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/student/payments").with(user(studentUserDetailsService.loadUserByUsername("2025cs_suhaninagappagouda_g@nie.ac.in"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/student/orders/" + order1.getId()).with(user(studentUserDetailsService.loadUserByUsername("2025cs_suhaninagappagouda_g@nie.ac.in"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/orders/" + order1.getId()).with(user(adminUserDetailsService.loadUserByUsername("admin@campus.edu"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/payment-settings").with(user(adminUserDetailsService.loadUserByUsername("admin@campus.edu"))))
                .andExpect(status().isOk());

        // Test custom QR upload & Live UPI 2-Step UTR Verification
        MockMultipartFile customQrPng = createSamplePng("my-upi-qr.png");
        paymentSettingsService.updateSettings("suhanigouda33@oksbi", "NIE Print Shop", true, false, customQrPng);
        PrintOrder order3 = orderService.createOrder(s1.getId(), List.of(createSamplePdf("quiz.pdf", 1)), List.of(pdfSpec));
        PaymentInitResult init3 = paymentService.initiatePayment(order3.getId(), s1.getId(), PaymentMethod.QR_CODE);
        assertEquals("suhanigouda33@oksbi", init3.upiId());
        assertEquals(true, init3.customQrUsed());
        assertEquals(false, init3.sandboxMode());
        assertEquals(true, init3.upiUri().contains("am=6.50"));

        // Live mode blocks empty or repeated-digit fake UTRs
        assertThrows(PaymentException.class,
                () -> paymentService.verifyAndCompletePayment(init3.transactionRef(), s1.getId(), "", false));
        assertThrows(PaymentException.class,
                () -> paymentService.verifyAndCompletePayment(init3.transactionRef(), s1.getId(), "111111111111", false));

        // Submitting valid UTR enters VERIFICATION_PENDING (NOT PAID yet)
        paymentService.verifyAndCompletePayment(init3.transactionRef(), s1.getId(), "433912345678", false);
        PrintOrder pendingVerifyOrder = orderService.getOrderForAdmin(order3.getId());
        assertEquals(PaymentStatus.VERIFICATION_PENDING, pendingVerifyOrder.getPaymentStatus());
        assertEquals(OrderStatus.PAYMENT_PENDING_VERIFICATION, pendingVerifyOrder.getStatus());
        assertEquals(-1, fifoOrderQueueService.getQueuePosition(order3.getId()));

        // Duplicate UTR across orders is blocked
        PrintOrder order4 = orderService.createOrder(s2.getId(), List.of(createSamplePdf("dup.pdf", 1)), List.of(pdfSpec));
        PaymentInitResult init4 = paymentService.initiatePayment(order4.getId(), s2.getId(), PaymentMethod.UPI);
        assertThrows(PaymentException.class,
                () -> paymentService.verifyAndCompletePayment(init4.transactionRef(), s2.getId(), "433912345678", false));

        // Admin rejects unreceived payment -> student must pay properly
        paymentService.adminRejectPayment(order3.getId(), "Not received in SBI UPI", "admin@campus.edu");
        assertEquals(PaymentStatus.FAILED, orderService.getOrderForAdmin(order3.getId()).getPaymentStatus());

        // Student submits real UTR -> Admin approves -> PAID + pickup code + FIFO queue
        PaymentInitResult init3Retry = paymentService.initiatePayment(order3.getId(), s1.getId(), PaymentMethod.UPI);
        paymentService.verifyAndCompletePayment(init3Retry.transactionRef(), s1.getId(), "433987654321", false);
        paymentService.adminApprovePayment(order3.getId(), "admin@campus.edu");
        PrintOrder approvedOrder3 = orderService.getOrderForAdmin(order3.getId());
        assertEquals(PaymentStatus.PAID, approvedOrder3.getPaymentStatus());
        assertEquals(OrderStatus.WAITING_IN_QUEUE, approvedOrder3.getStatus());
        assertNotNull(approvedOrder3.getPickupCode());

        paymentSettingsService.removeCustomQr();

        // 10. Admin starts Order 1 -> Order 2 shifts to Queue Position #1
        orderService.startPrinting(order1.getId(), "admin@campus.edu");
        assertEquals(1, fifoOrderQueueService.getQueuePosition(order2.getId()));

        // 11. Admin completes printing and marks ready for collection
        orderService.completePrinting(order1.getId(), "admin@campus.edu");
        orderService.markReadyForCollection(order1.getId(), "admin@campus.edu");

        PrintOrder readyOrder = orderService.getOrderForAdmin(order1.getId());
        String validCode = readyOrder.getPickupCode();
        assertNotNull(validCode);

        // Wrong pickup code must fail
        assertThrows(CampusPrintException.class,
                () -> orderService.verifyPickupAndCollect(order1.getId(), "WRONG1", "admin@campus.edu"));

        // Exact pickup code marks COLLECTED
        orderService.verifyPickupAndCollect(order1.getId(), validCode, "admin@campus.edu");
        PrintOrder collected = orderService.getOrderForAdmin(order1.getId());
        assertEquals(OrderStatus.COLLECTED, collected.getStatus());
        assertEquals(PaymentStatus.PAID, collected.getPaymentStatus());
    }

    private Student registerAndVerify(String name, String email, String usn) {
        otpService.initiateRegistration(buildReg(name, email, usn));
        String body = emailSender.findLatestOtpForEmail(email);
        Matcher m = Pattern.compile("(\\d{6})").matcher(body);
        if (!m.find()) {
            throw new IllegalStateException("OTP not found in dev email body: " + body);
        }
        return otpService.verifyRegistrationOtp(email, m.group(1));
    }

    private StudentRegistrationDto buildReg(String name, String email, String usn) {
        StudentRegistrationDto dto = new StudentRegistrationDto();
        dto.setFullName(name);
        dto.setEmail(email);
        dto.setUsn(usn);
        dto.setDepartment("CSE");
        dto.setSemester(5);
        dto.setPassword("Pass@1234");
        dto.setConfirmPassword("Pass@1234");
        return dto;
    }

    private MockMultipartFile createSamplePdf(String filename, int pages) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < pages; i++) {
                doc.addPage(new PDPage());
            }
            doc.save(out);
        }
        return new MockMultipartFile("files", filename, "application/pdf", out.toByteArray());
    }

    private MockMultipartFile createSamplePng(String filename) throws Exception {
        BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return new MockMultipartFile("files", filename, "image/png", out.toByteArray());
    }
}
