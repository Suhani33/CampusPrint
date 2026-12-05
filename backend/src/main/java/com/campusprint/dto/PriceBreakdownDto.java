package com.campusprint.dto;

import java.math.BigDecimal;

public record PriceBreakdownDto(
        int billablePages,
        int copies,
        BigDecimal printingCharge,
        BigDecimal bindingCharge,
        BigDecimal lineTotal
) {
}
