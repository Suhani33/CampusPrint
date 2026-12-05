package com.campusprint.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Strongly-typed application properties demonstrating Encapsulation of configuration.
 */
@ConfigurationProperties(prefix = "campusprint")
public class AppProperties {

    private Storage storage = new Storage();
    private Auth auth = new Auth();
    private Mail mail = new Mail();
    private Payment payment = new Payment();

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public Auth getAuth() {
        return auth;
    }

    public void setAuth(Auth auth) {
        this.auth = auth;
    }

    public Mail getMail() {
        return mail;
    }

    public void setMail(Mail mail) {
        this.mail = mail;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    public static class Storage {
        private String uploadDir = "./uploads";

        public String getUploadDir() {
            return uploadDir;
        }

        public void setUploadDir(String uploadDir) {
            this.uploadDir = uploadDir;
        }
    }

    public static class Auth {
        private List<String> allowedDomains = List.of("nie.ac.in", "campus.edu", "college.edu", "university.edu");
        private int otpExpiryMinutes = 10;
        private int otpResendCooldownSeconds = 60;
        private int otpMaxAttempts = 5;

        public List<String> getAllowedDomains() {
            return allowedDomains;
        }

        public void setAllowedDomains(List<String> allowedDomains) {
            this.allowedDomains = allowedDomains;
        }

        public int getOtpExpiryMinutes() {
            return otpExpiryMinutes;
        }

        public void setOtpExpiryMinutes(int otpExpiryMinutes) {
            this.otpExpiryMinutes = otpExpiryMinutes;
        }

        public int getOtpResendCooldownSeconds() {
            return otpResendCooldownSeconds;
        }

        public void setOtpResendCooldownSeconds(int otpResendCooldownSeconds) {
            this.otpResendCooldownSeconds = otpResendCooldownSeconds;
        }

        public int getOtpMaxAttempts() {
            return otpMaxAttempts;
        }

        public void setOtpMaxAttempts(int otpMaxAttempts) {
            this.otpMaxAttempts = otpMaxAttempts;
        }
    }

    public static class Mail {
        private boolean enabled = false;
        private String from = "noreply@campusprint.edu";
        private String brevoApiKey = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public String getBrevoApiKey() {
            return brevoApiKey;
        }

        public void setBrevoApiKey(String brevoApiKey) {
            this.brevoApiKey = brevoApiKey;
        }
    }

    public static class Payment {
        private String upiId = "suhanigouda33@oksbi";
        private String merchantName = "suhani Gouda";
        private boolean sandboxMode = true;

        public String getUpiId() {
            return upiId;
        }

        public void setUpiId(String upiId) {
            this.upiId = upiId;
        }

        public String getMerchantName() {
            return merchantName;
        }

        public void setMerchantName(String merchantName) {
            this.merchantName = merchantName;
        }

        public boolean isSandboxMode() {
            return sandboxMode;
        }

        public void setSandboxMode(boolean sandboxMode) {
            this.sandboxMode = sandboxMode;
        }
    }
}
