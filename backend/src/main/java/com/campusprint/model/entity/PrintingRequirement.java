package com.campusprint.model.entity;

import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.PaperOrientation;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "printing_requirements")
public class PrintingRequirement extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    private OrderDocument document;

    @Column(name = "document_title", nullable = false, length = 200)
    private String documentTitle;

    @Column(name = "copies", nullable = false)
    private int copies = 1;

    @Column(name = "page_range", nullable = false, length = 80)
    private String pageRange = "ALL";

    @Column(name = "billable_pages", nullable = false)
    private int billablePages;

    @Enumerated(EnumType.STRING)
    @Column(name = "print_type", nullable = false, length = 24)
    private PrintType printType = PrintType.BLACK_AND_WHITE;

    @Enumerated(EnumType.STRING)
    @Column(name = "paper_size", nullable = false, length = 16)
    private PaperSize paperSize = PaperSize.A4;

    @Enumerated(EnumType.STRING)
    @Column(name = "print_side", nullable = false, length = 24)
    private PrintSide printSide = PrintSide.SINGLE_SIDE;

    @Enumerated(EnumType.STRING)
    @Column(name = "orientation", nullable = false, length = 24)
    private PaperOrientation orientation = PaperOrientation.PORTRAIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "binding_type", nullable = false, length = 24)
    private BindingType bindingType = BindingType.NONE;

    @Column(name = "additional_instructions", length = 500)
    private String additionalInstructions;

    @Column(name = "line_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal lineTotal = BigDecimal.ZERO;

    public OrderDocument getDocument() {
        return document;
    }

    public void setDocument(OrderDocument document) {
        this.document = document;
    }

    public String getDocumentTitle() {
        return documentTitle;
    }

    public void setDocumentTitle(String documentTitle) {
        this.documentTitle = documentTitle;
    }

    public int getCopies() {
        return copies;
    }

    public void setCopies(int copies) {
        this.copies = copies;
    }

    public String getPageRange() {
        return pageRange;
    }

    public void setPageRange(String pageRange) {
        this.pageRange = pageRange;
    }

    public int getBillablePages() {
        return billablePages;
    }

    public void setBillablePages(int billablePages) {
        this.billablePages = billablePages;
    }

    public PrintType getPrintType() {
        return printType;
    }

    public void setPrintType(PrintType printType) {
        this.printType = printType;
    }

    public PaperSize getPaperSize() {
        return paperSize;
    }

    public void setPaperSize(PaperSize paperSize) {
        this.paperSize = paperSize;
    }

    public PrintSide getPrintSide() {
        return printSide;
    }

    public void setPrintSide(PrintSide printSide) {
        this.printSide = printSide;
    }

    public PaperOrientation getOrientation() {
        return orientation;
    }

    public void setOrientation(PaperOrientation orientation) {
        this.orientation = orientation;
    }

    public BindingType getBindingType() {
        return bindingType;
    }

    public void setBindingType(BindingType bindingType) {
        this.bindingType = bindingType;
    }

    public String getAdditionalInstructions() {
        return additionalInstructions;
    }

    public void setAdditionalInstructions(String additionalInstructions) {
        this.additionalInstructions = additionalInstructions;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
}
