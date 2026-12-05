package com.campusprint.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class PriceConfigDto {

    @NotNull @DecimalMin("0.10")
    private BigDecimal bwSingleSideRate;

    @NotNull @DecimalMin("0.10")
    private BigDecimal bwDoubleSideRate;

    @NotNull @DecimalMin("0.10")
    private BigDecimal colorSingleSideRate;

    @NotNull @DecimalMin("0.10")
    private BigDecimal colorDoubleSideRate;

    @NotNull @DecimalMin("1.00")
    private BigDecimal a3Multiplier;

    @NotNull @DecimalMin("0.00")
    private BigDecimal spiralBindingFee;

    @NotNull @DecimalMin("0.00")
    private BigDecimal staplingFee;

    public BigDecimal getBwSingleSideRate() { return bwSingleSideRate; }
    public void setBwSingleSideRate(BigDecimal bwSingleSideRate) { this.bwSingleSideRate = bwSingleSideRate; }
    public BigDecimal getBwDoubleSideRate() { return bwDoubleSideRate; }
    public void setBwDoubleSideRate(BigDecimal bwDoubleSideRate) { this.bwDoubleSideRate = bwDoubleSideRate; }
    public BigDecimal getColorSingleSideRate() { return colorSingleSideRate; }
    public void setColorSingleSideRate(BigDecimal colorSingleSideRate) { this.colorSingleSideRate = colorSingleSideRate; }
    public BigDecimal getColorDoubleSideRate() { return colorDoubleSideRate; }
    public void setColorDoubleSideRate(BigDecimal colorDoubleSideRate) { this.colorDoubleSideRate = colorDoubleSideRate; }
    public BigDecimal getA3Multiplier() { return a3Multiplier; }
    public void setA3Multiplier(BigDecimal a3Multiplier) { this.a3Multiplier = a3Multiplier; }
    public BigDecimal getSpiralBindingFee() { return spiralBindingFee; }
    public void setSpiralBindingFee(BigDecimal spiralBindingFee) { this.spiralBindingFee = spiralBindingFee; }
    public BigDecimal getStaplingFee() { return staplingFee; }
    public void setStaplingFee(BigDecimal staplingFee) { this.staplingFee = staplingFee; }
}
