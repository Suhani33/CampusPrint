package com.campusprint;

import com.campusprint.dto.DocumentSpecDto;
import com.campusprint.dto.PriceBreakdownDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.model.entity.PrintingPriceConfig;
import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;
import com.campusprint.service.PriceCalculationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PriceCalculationServiceTest {

    private PriceCalculationService service;
    private PrintingPriceConfig config;

    @BeforeEach
    void setUp() {
        service = new PriceCalculationService(null, null);
        config = new PrintingPriceConfig();
        config.setBwSingleSideRate(new BigDecimal("1.50"));
        config.setBwDoubleSideRate(new BigDecimal("2.50"));
        config.setColorSingleSideRate(new BigDecimal("5.00"));
        config.setColorDoubleSideRate(new BigDecimal("9.00"));
        config.setA3Multiplier(new BigDecimal("2.00"));
        config.setSpiralBindingFee(new BigDecimal("25.00"));
        config.setStaplingFee(new BigDecimal("5.00"));
    }

    @Test
    void calculatesBwSingleSideWithSpiralBinding() {
        DocumentSpecDto spec = new DocumentSpecDto();
        spec.setTotalPages(10);
        spec.setPageRange("ALL");
        spec.setCopies(2);
        spec.setPrintType(PrintType.BLACK_AND_WHITE);
        spec.setPaperSize(PaperSize.A4);
        spec.setPrintSide(PrintSide.SINGLE_SIDE);
        spec.setBindingType(BindingType.SPIRAL);

        PriceBreakdownDto breakdown = service.calculateDocumentPrice(spec, config);
        // 10 * 1.50 * 2 = 30.00 + (25.00 * 2 = 50.00) = 80.00
        assertEquals(10, breakdown.billablePages());
        assertEquals(new BigDecimal("30.00"), breakdown.printingCharge());
        assertEquals(new BigDecimal("50.00"), breakdown.bindingCharge());
        assertEquals(new BigDecimal("80.00"), breakdown.lineTotal());
    }

    @Test
    void calculatesColorDoubleSideA3WithPageRange() {
        // Range "1-3, 5" = 4 pages -> double-side = 2 sheets; A3 color double = 9.00 * 2 = 18.00/sheet -> 36.00 + 5.00 stapling = 41.00
        int billable = service.resolveBillablePages(12, "1-3, 5");
        assertEquals(4, billable);

        PriceBreakdownDto breakdown = service.calculateDocumentPrice(
                billable, 1, PrintType.COLOR, PaperSize.A3, PrintSide.DOUBLE_SIDE, BindingType.STAPLING, config);
        assertEquals(new BigDecimal("36.00"), breakdown.printingCharge());
        assertEquals(new BigDecimal("5.00"), breakdown.bindingCharge());
        assertEquals(new BigDecimal("41.00"), breakdown.lineTotal());
    }

    @Test
    void rejectsOutOfBoundsPageRange() {
        assertThrows(CampusPrintException.class, () -> service.resolveBillablePages(5, "1-8"));
    }
}
