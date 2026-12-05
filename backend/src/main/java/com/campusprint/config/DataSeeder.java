package com.campusprint.config;

import com.campusprint.model.entity.Admin;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.repository.AdminRepository;
import com.campusprint.repository.PrintShopRepository;
import com.campusprint.repository.PrintingPriceConfigRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Ensures the default print shop, price configuration, and primary administrator account
 * exist on first launch without hardcoding student accounts or orders.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final PrintShopRepository printShopRepository;
    private final PrintingPriceConfigRepository priceConfigRepository;
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;
    private final com.campusprint.service.PaymentSettingsService paymentSettingsService;
    private final JdbcTemplate jdbcTemplate;

    public DataSeeder(PrintShopRepository printShopRepository,
                      PrintingPriceConfigRepository priceConfigRepository,
                      AdminRepository adminRepository,
                      PasswordEncoder passwordEncoder,
                      AppProperties appProperties,
                      com.campusprint.service.PaymentSettingsService paymentSettingsService,
                      JdbcTemplate jdbcTemplate) {
        this.printShopRepository = printShopRepository;
        this.priceConfigRepository = priceConfigRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
        this.paymentSettingsService = paymentSettingsService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(String... args) {
        PrintShop shop = printShopRepository.findByShopCode("MAIN-BLOCK")
                .orElseGet(() -> printShopRepository.save(new PrintShop(
                        "MAIN-BLOCK",
                        "Central Campus Print Shop",
                        "Ground Floor, Academic Block A",
                        "printshop@campus.edu"
                )));

        if (shop.getUpiAid() == null
                && Files.exists(Paths.get(appProperties.getStorage().getUploadDir(), "merchant-upi-qr.jpg"))) {
            var decoded = paymentSettingsService.decodeQrFromResource("merchant-upi-qr.jpg");
            shop.setUpiId(decoded.pa() != null ? decoded.pa() : appProperties.getPayment().getUpiId());
            shop.setMerchantName(decoded.pn() != null ? decoded.pn() : appProperties.getPayment().getMerchantName());
            shop.setUpiAid(decoded.aid());
            shop.setCustomQrFilename("merchant-upi-qr.jpg");
            // Dynamic exact-amount QR preserves pa/pn/aid AND auto-fills order amount in GPay/PhonePe
            shop.setUseCustomQr(false);
            printShopRepository.save(shop);
        }

        if (shop.getPaymentFlowVersion() == null || shop.getPaymentFlowVersion() < 3) {
            widenEnumColumnsIfNeeded();
            shop.setSandboxMode(false);
            shop.setPaymentFlowVersion(3);
            printShopRepository.save(shop);
        }

        final PrintShop activeShop = shop;
        priceConfigRepository.findByPrintShopId(activeShop.getId()).orElseGet(() -> {
            PrintingPriceConfig cfg = new PrintingPriceConfig();
            cfg.setPrintShop(activeShop);
            cfg.setBwSingleSideRate(new BigDecimal("1.50"));
            cfg.setBwDoubleSideRate(new BigDecimal("2.50"));
            cfg.setColorSingleSideRate(new BigDecimal("5.00"));
            cfg.setColorDoubleSideRate(new BigDecimal("9.00"));
            cfg.setA3Multiplier(new BigDecimal("2.00"));
            cfg.setSpiralBindingFee(new BigDecimal("25.00"));
            cfg.setStaplingFee(new BigDecimal("5.00"));
            cfg.setUpdatedBy("system-init");
            return priceConfigRepository.save(cfg);
        });

        if (!adminRepository.existsByEmailIgnoreCase("admin@campus.edu")) {
            Admin admin = new Admin(
                    "Campus Print Administrator",
                    "admin@campus.edu",
                    passwordEncoder.encode("Admin@123"),
                    "STAFF-001",
                    activeShop
            );
            adminRepository.save(admin);
        }
    }

    private void widenEnumColumnsIfNeeded() {
        String[] alters = {
                "ALTER TABLE payments ALTER COLUMN status VARCHAR(32) NOT NULL",
                "ALTER TABLE print_orders ALTER COLUMN status VARCHAR(40) NOT NULL",
                "ALTER TABLE print_orders ALTER COLUMN payment_status VARCHAR(32) NOT NULL",
                "ALTER TABLE order_status_history ALTER COLUMN status VARCHAR(40) NOT NULL"
        };
        for (String sql : alters) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ignored) {
                // Already VARCHAR or non-H2 database
            }
        }
    }
}
