package com.campusprint.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Dynamic printing price configuration managed by the shop administrator.
 */
@Entity
@Table(name = "printing_price_config")
public class PrintingPriceConfig extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "print_shop_id", nullable = false, unique = true)
    private PrintShop printShop;

    @Column(name = "bw_single_side_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal bwSingleSideRate = new BigDecimal("1.50");

    @Column(name = "bw_double_side_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal bwDoubleSideRate = new BigDecimal("2.50");

    @Column(name = "color_single_side_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal colorSingleSideRate = new BigDecimal("5.00");

    @Column(name = "color_double_side_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal colorDoubleSideRate = new BigDecimal("9.00");

    @Column(name = "a3_multiplier", nullable = false, precision = 5, scale = 2)
    private BigDecimal a3Multiplier = new BigDecimal("2.00");

    @Column(name = "spiral_binding_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal spiralBindingFee = new BigDecimal("25.00");

    @Column(name = "stapling_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal staplingFee = new BigDecimal("5.00");

    @Column(name = "updated_by", length = 150)
    private String updatedBy;

    public PrintShop getPrintShop() {
        return printShop;
    }

    public void setPrintShop(PrintShop printShop) {
        this.printShop = printShop;
    }

    public BigDecimal getBwSingleSideRate() {
        return bwSingleSideRate;
    }

    public void setBwSingleSideRate(BigDecimal bwSingleSideRate) {
        this.bwSingleSideRate = bwSingleSideRate;
    }

    public BigDecimal getBwDoubleSideRate() {
        return bwDoubleSideRate;
    }

    public void setBwDoubleSideRate(BigDecimal bwDoubleSideRate) {
        this.bwDoubleSideRate = bwDoubleSideRate;
    }

    public BigDecimal getColorSingleSideRate() {
        return colorSingleSideRate;
    }

    public void setColorSingleSideRate(BigDecimal colorSingleSideRate) {
        this.colorSingleSideRate = colorSingleSideRate;
    }

    public BigDecimal getColorDoubleSideRate() {
        return colorDoubleSideRate;
    }

    public void setColorDoubleSideRate(BigDecimal colorDoubleSideRate) {
        this.colorDoubleSideRate = colorDoubleSideRate;
    }

    public BigDecimal getA3Multiplier() {
        return a3Multiplier;
    }

    public void setA3Multiplier(BigDecimal a3Multiplier) {
        this.a3Multiplier = a3Multiplier;
    }

    public BigDecimal getSpiralBindingFee() {
        return spiralBindingFee;
    }

    public void setSpiralBindingFee(BigDecimal spiralBindingFee) {
        this.spiralBindingFee = spiralBindingFee;
    }

    public BigDecimal getStaplingFee() {
        return staplingFee;
    }

    public void setStaplingFee(BigDecimal staplingFee) {
        this.staplingFee = staplingFee;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
