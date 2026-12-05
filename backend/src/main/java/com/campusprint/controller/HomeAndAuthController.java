package com.campusprint.controller;

import com.campusprint.config.AppProperties;
import com.campusprint.dto.OtpVerifyDto;
import com.campusprint.dto.ResetPasswordDto;
import com.campusprint.dto.StudentRegistrationDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.service.EmailSender;
import com.campusprint.service.OtpService;
import com.campusprint.service.PriceCalculationService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class HomeAndAuthController {

    private final OtpService otpService;
    private final PriceCalculationService priceCalculationService;
    private final AppProperties appProperties;
    private final EmailSender emailSender;

    public HomeAndAuthController(OtpService otpService,
                                 PriceCalculationService priceCalculationService,
                                 AppProperties appProperties,
                                 EmailSender emailSender) {
        this.otpService = otpService;
        this.priceCalculationService = priceCalculationService;
        this.appProperties = appProperties;
        this.emailSender = emailSender;
    }

    @GetMapping({"/", "/index"})
    public String index(Model model) {
        model.addAttribute("pricing", priceCalculationService.getActivePriceConfig());
        return "index";
    }

    @GetMapping("/login")
    public String studentLogin() {
        return "auth/student-login";
    }

    @GetMapping("/admin/login")
    public String adminLogin() {
        return "auth/admin-login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (!model.containsAttribute("registrationDto")) {
            model.addAttribute("registrationDto", new StudentRegistrationDto());
        }
        model.addAttribute("allowedDomains", String.join(", ", appProperties.getAuth().getAllowedDomains()));
        return "auth/register";
    }

    @PostMapping("/register")
    public String submitRegistration(@Valid @ModelAttribute("registrationDto") StudentRegistrationDto dto,
                                     BindingResult bindingResult,
                                     Model model,
                                     RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("allowedDomains", String.join(", ", appProperties.getAuth().getAllowedDomains()));
            return "auth/register";
        }
        try {
            otpService.initiateRegistration(dto);
            redirectAttributes.addFlashAttribute("successMessage",
                    "A 6-digit verification OTP has been sent to " + dto.getEmail() + ".");
            return "redirect:/verify-otp?email=" + dto.getEmail().trim().toLowerCase();
        } catch (CampusPrintException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("allowedDomains", String.join(", ", appProperties.getAuth().getAllowedDomains()));
            return "auth/register";
        }
    }

    @GetMapping("/verify-otp")
    public String verifyOtpForm(@RequestParam(required = false) String email, Model model) {
        OtpVerifyDto dto = new OtpVerifyDto();
        dto.setEmail(email != null ? email : "");
        model.addAttribute("otpVerifyDto", dto);
        model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
        return "auth/verify-otp";
    }

    @PostMapping("/verify-otp")
    public String verifyOtp(@Valid @ModelAttribute("otpVerifyDto") OtpVerifyDto dto,
                            BindingResult bindingResult,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
            return "auth/verify-otp";
        }
        try {
            otpService.verifyRegistrationOtp(dto.getEmail(), dto.getOtp());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Email verified! Your student account is now active. Please sign in.");
            return "redirect:/login?verified";
        } catch (CampusPrintException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
            return "auth/verify-otp";
        }
    }

    @PostMapping("/resend-otp")
    public String resendOtp(@RequestParam String email, RedirectAttributes redirectAttributes) {
        try {
            otpService.resendRegistrationOtp(email);
            redirectAttributes.addFlashAttribute("successMessage", "A new OTP has been sent to " + email + ".");
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/verify-otp?email=" + email;
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordForm() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String sendResetOtp(@RequestParam String email, RedirectAttributes redirectAttributes) {
        try {
            otpService.initiatePasswordReset(email);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Password reset OTP sent to " + email + ".");
            return "redirect:/reset-password?email=" + email.trim().toLowerCase();
        } catch (CampusPrintException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/forgot-password";
        }
    }

    @GetMapping("/reset-password")
    public String resetPasswordForm(@RequestParam(required = false) String email, Model model) {
        ResetPasswordDto dto = new ResetPasswordDto();
        dto.setEmail(email != null ? email : "");
        model.addAttribute("resetPasswordDto", dto);
        model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(@Valid @ModelAttribute("resetPasswordDto") ResetPasswordDto dto,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
            return "auth/reset-password";
        }
        try {
            otpService.resetPasswordWithOtp(dto);
            redirectAttributes.addFlashAttribute("successMessage", "Password reset successful. Please sign in.");
            return "redirect:/login";
        } catch (CampusPrintException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("devMailEnabled", !appProperties.getMail().isEnabled());
            return "auth/reset-password";
        }
    }

    @GetMapping("/access-denied")
    public String accessDenied(Model model) {
        model.addAttribute("errorTitle", "Access Denied (403)");
        model.addAttribute("errorMessage", "You do not have permission to access this portal or resource.");
        return "error/error";
    }

    @GetMapping("/dev-mailbox")
    public String devMailbox(Model model) {
        if (appProperties.getMail().isEnabled()) {
            return "redirect:/";
        }
        model.addAttribute("emails", emailSender.getRecentDevEmails());
        return "auth/dev-mailbox";
    }
}
