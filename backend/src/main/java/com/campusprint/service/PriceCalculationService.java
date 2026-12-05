package com.campusprint.service;

import com.campusprint.dto.DocumentSpecDto;
import com.campusprint.dto.PriceBreakdownDto;
import com.campusprint.dto.PriceConfigDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;
import com.campusprint.repository.PrintShopRepository;
import com.campusprint.repository.PrintingPriceConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Set;

/**
 * Automatic printing price calculator demonstrating Method Overloading and configurable pricing.
 */
@Service
public class PriceCalculationService {

    private final PrintingPriceConfigRepository priceConfigRepository;
    private final PrintShopRepository printShopRepository;

    public PriceCalculationService(PrintingPriceConfigRepository priceConfigRepository,
                                   PrintShopRepository printShopRepository) {
        this.priceConfigRepository = priceConfigRepository;
        this.printShopRepository = printShopRepository;
    }

    public PrintingPriceConfig getActivePriceConfig() {
        PrintShop shop = printShopRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("No active print shop configured."));
        return priceConfigRepository.findByPrintShopId(shop.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Printing price configuration not found."));
    }

    @Transactional
    public PrintingPriceConfig updatePriceConfig(PriceConfigDto dto, String adminEmail) {
        PrintingPriceConfig config = getActivePriceConfig();
        config.setBwSingleSideRate(dto.getBwSingleSideRate());
        config.setBwDoubleSideRate(dto.getBwDoubleSideRate());
        config.setColorSingleSideRate(dto.getColorSingleSideRate());
        config.setColorDoubleSideRate(dto.getColorDoubleSideRate());
        config.setA3Multiplier(dto.getA3Multiplier());
        config.setSpiralBindingFee(dto.getSpiralBindingFee());
        config.setStaplingFee(dto.getStaplingFee());
        config.setUpdatedBy(adminEmail);
        return priceConfigRepository.save(config);
    }

    /**
     * Overloaded method #1: Calculates itemized cost from a DocumentSpecDto.
     */
    public PriceBreakdownDto calculateDocumentPrice(DocumentSpecDto spec, PrintingPriceConfig config) {
        int billablePages = resolveBillablePages(spec.getTotalPages(), spec.getPageRange());
        return calculateDocumentPrice(
                billablePages,
                Math.max(1, spec.getCopies()),
                spec.getPrintType(),
                spec.getPaperSize(),
                spec.getPrintSide(),
                spec.getBindingType(),
                config
        );
    }

    /**
     * Overloaded method #2: Calculates itemized cost from explicit printing parameters.
     */
    public PriceBreakdownDto calculateDocumentPrice(int billablePages,
                                                    int copies,
                                                    PrintType printType,
                                                    PaperSize paperSize,
                                                    PrintSide printSide,
                                                    BindingType bindingType,
                                                    PrintingPriceConfig config) {
        if (billablePages <= 0 || copies <= 0) {
            throw new CampusPrintException("Pages and copies must be at least 1.");
        }

        BigDecimal unitRate;
        int billingUnits;

        if (printSide == PrintSide.DOUBLE_SIDE) {
            unitRate = (printType == PrintType.COLOR)
                    ? config.getColorDoubleSideRate()
                    : config.getBwDoubleSideRate();
            billingUnits = (int) Math.ceil(billablePages / 2.0);
        } else {
            unitRate = (printType == PrintType.COLOR)
                    ? config.getColorSingleSideRate()
                    : config.getBwSingleSideRate();
            billingUnits = billablePages;
        }

        if (paperSize == PaperSize.A3) {
            unitRate = unitRate.multiply(config.getA3Multiplier());
        }

        BigDecimal printingCharge = unitRate
                .multiply(BigDecimal.valueOf(billingUnits))
                .multiply(BigDecimal.valueOf(copies))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal perCopyBinding = switch (bindingType) {
            case SPIRAL -> config.getSpiralBindingFee();
            case STAPLING -> config.getStaplingFee();
            case NONE -> BigDecimal.ZERO;
        };
        BigDecimal bindingCharge = perCopyBinding
                .multiply(BigDecimal.valueOf(copies))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal lineTotal = printingCharge.add(bindingCharge).setScale(2, RoundingMode.HALF_UP);
        return new PriceBreakdownDto(billablePages, copies, printingCharge, bindingCharge, lineTotal);
    }

    public int resolveBillablePages(int totalPages, String pageRange) {
        int safeTotal = Math.max(1, totalPages);
        if (pageRange == null || pageRange.isBlank() || "ALL".equalsIgnoreCase(pageRange.trim())) {
            return safeTotal;
        }
        Set<Integer> selectedPages = new HashSet<>();
        String[] tokens = pageRange.trim().split(",");
        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2) {
                    throw new CampusPrintException("Invalid page range format: " + token);
                }
                int start = parsePositiveInt(bounds[0].trim(), token);
                int end = parsePositiveInt(bounds[1].trim(), token);
                if (start > end || end > safeTotal) {
                    throw new CampusPrintException("Page range '" + token + "' exceeds document pages (1-" + safeTotal + ").");
                }
                for (int p = start; p <= end; p++) {
                    selectedPages.add(p);
                }
            } else {
                int page = parsePositiveInt(token, token);
                if (page > safeTotal) {
                    throw new CampusPrintException("Page " + page + " exceeds document pages (1-" + safeTotal + ").");
                }
                selectedPages.add(page);
            }
        }
        if (selectedPages.isEmpty()) {
            throw new CampusPrintException("Page range cannot be empty.");
        }
        return selectedPages.size();
    }

    private int parsePositiveInt(String value, String rawToken) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw new CampusPrintException("Page numbers must be >= 1 in range: " + rawToken);
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new CampusPrintException("Invalid page number in range: " + rawToken);
        }
    }
}
