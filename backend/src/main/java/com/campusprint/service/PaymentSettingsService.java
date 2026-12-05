package com.campusprint.service;

import com.campusprint.config.AppProperties;
import com.campusprint.exception.InvalidFileException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.repository.PrintShopRepository;
import com.campusprint.service.document.FileStorageService;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Manages print shop UPI ID, custom QR image upload/decoding, and sandbox/live verification mode.
 */
@Service
public class PaymentSettingsService {

    private static final Set<String> ALLOWED_QR_EXTENSIONS = Set.of("png", "jpg", "jpeg");

    private final PrintShopRepository printShopRepository;
    private final FileStorageService fileStorageService;
    private final AppProperties appProperties;

    public PaymentSettingsService(PrintShopRepository printShopRepository,
                                  FileStorageService fileStorageService,
                                  AppProperties appProperties) {
        this.printShopRepository = printShopRepository;
        this.fileStorageService = fileStorageService;
        this.appProperties = appProperties;
    }

    public PrintShop getActiveShop() {
        return printShopRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("No active print shop found."));
    }

    public String resolveUpiId(PrintShop shop) {
        if (shop != null && shop.getUpiId() != null && !shop.getUpiId().isBlank()) {
            return shop.getUpiId().trim();
        }
        return appProperties.getPayment().getUpiId();
    }

    public String resolveMerchantName(PrintShop shop) {
        if (shop != null && shop.getMerchantName() != null && !shop.getMerchantName().isBlank()) {
            return shop.getMerchantName().trim();
        }
        return appProperties.getPayment().getMerchantName();
    }

    @Transactional
    public void updateSettings(String upiId,
                               String merchantName,
                               boolean useCustomQr,
                               boolean sandboxMode,
                               MultipartFile qrFile) {
        PrintShop shop = getActiveShop();
        if (upiId != null && !upiId.isBlank()) {
            shop.setUpiId(upiId.trim());
        }
        if (merchantName != null && !merchantName.isBlank()) {
            shop.setMerchantName(merchantName.trim());
        }
        shop.setSandboxMode(sandboxMode);

        if (qrFile != null && !qrFile.isEmpty()) {
            DecodedUpiQr decoded = validateDecodeAndStoreQrImage(qrFile);
            shop.setCustomQrFilename(decoded.storedFilename());
            if (decoded.pa() != null) shop.setUpiId(decoded.pa());
            if (decoded.pn() != null) shop.setMerchantName(decoded.pn());
            if (decoded.aid() != null) shop.setUpiAid(decoded.aid());
            shop.setUseCustomQr(useCustomQr);
        } else {
            shop.setUseCustomQr(useCustomQr && shop.getCustomQrFilename() != null);
        }

        printShopRepository.save(shop);
    }

    @Transactional
    public void removeCustomQr() {
        PrintShop shop = getActiveShop();
        shop.setCustomQrFilename(null);
        shop.setUseCustomQr(false);
        printShopRepository.save(shop);
    }

    public String loadCustomQrBase64(PrintShop shop) {
        if (shop == null || shop.getCustomQrFilename() == null || shop.getCustomQrFilename().isBlank()) {
            return null;
        }
        try {
            Resource res = fileStorageService.loadAsResource(shop.getCustomQrFilename());
            byte[] bytes = Files.readAllBytes(res.getFile().toPath());
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception ex) {
            return null;
        }
    }

    public DecodedUpiQr decodeQrFromResource(String storedFilename) {
        try {
            Resource res = fileStorageService.loadAsResource(storedFilename);
            BufferedImage img = ImageIO.read(res.getInputStream());
            return extractUpiParams(img, storedFilename);
        } catch (Exception ex) {
            return new DecodedUpiQr(storedFilename, null, null, null);
        }
    }

    private DecodedUpiQr validateDecodeAndStoreQrImage(MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || !original.contains(".")) {
            throw new InvalidFileException("QR file must be a PNG or JPG image.");
        }
        String ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase();
        if (!ALLOWED_QR_EXTENSIONS.contains(ext)) {
            throw new InvalidFileException("Unsupported QR image format. Please upload PNG, JPG, or JPEG.");
        }
        BufferedImage img;
        try (InputStream is = file.getInputStream()) {
            img = ImageIO.read(is);
            if (img == null) {
                throw new InvalidFileException("Uploaded file is not a valid image.");
            }
        } catch (IOException ex) {
            throw new InvalidFileException("Could not read uploaded QR image.");
        }
        String stored = fileStorageService.store(file, ext);
        return extractUpiParams(img, stored);
    }

    private DecodedUpiQr extractUpiParams(BufferedImage img, String storedFilename) {
        if (img == null) {
            return new DecodedUpiQr(storedFilename, null, null, null);
        }
        try {
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(img)));
            Result result = new MultiFormatReader().decode(bitmap);
            String text = result.getText();
            if (text != null && text.toLowerCase().startsWith("upi://pay")) {
                URI uri = URI.create(text.replace(" ", "%20"));
                Map<String, String> params = parseQueryParams(uri.getRawQuery());
                return new DecodedUpiQr(
                        storedFilename,
                        params.get("pa"),
                        params.get("pn"),
                        params.get("aid")
                );
            }
        } catch (Exception ignored) {
            // Static non-UPI or undecodable QR falls back gracefully
        }
        return new DecodedUpiQr(storedFilename, null, null, null);
    }

    private Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return map;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && eq < pair.length() - 1) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    public record DecodedUpiQr(String storedFilename, String pa, String pn, String aid) {
    }
}
