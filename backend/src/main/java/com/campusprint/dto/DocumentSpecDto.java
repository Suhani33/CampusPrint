package com.campusprint.dto;

import com.campusprint.model.enums.BindingType;
import com.campusprint.model.enums.PaperOrientation;
import com.campusprint.model.enums.PaperSize;
import com.campusprint.model.enums.PrintSide;
import com.campusprint.model.enums.PrintType;

public class DocumentSpecDto {

    private String documentTitle;
    private int copies = 1;
    private int totalPages = 1;
    private String pageRange = "ALL";
    private PrintType printType = PrintType.BLACK_AND_WHITE;
    private PaperSize paperSize = PaperSize.A4;
    private PrintSide printSide = PrintSide.SINGLE_SIDE;
    private PaperOrientation orientation = PaperOrientation.PORTRAIT;
    private BindingType bindingType = BindingType.NONE;
    private String additionalInstructions;

    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public int getCopies() { return copies; }
    public void setCopies(int copies) { this.copies = copies; }
    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    public String getPageRange() { return pageRange; }
    public void setPageRange(String pageRange) { this.pageRange = pageRange; }
    public PrintType getPrintType() { return printType; }
    public void setPrintType(PrintType printType) { this.printType = printType; }
    public PaperSize getPaperSize() { return paperSize; }
    public void setPaperSize(PaperSize paperSize) { this.paperSize = paperSize; }
    public PrintSide getPrintSide() { return printSide; }
    public void setPrintSide(PrintSide printSide) { this.printSide = printSide; }
    public PaperOrientation getOrientation() { return orientation; }
    public void setOrientation(PaperOrientation orientation) { this.orientation = orientation; }
    public BindingType getBindingType() { return bindingType; }
    public void setBindingType(BindingType bindingType) { this.bindingType = bindingType; }
    public String getAdditionalInstructions() { return additionalInstructions; }
    public void setAdditionalInstructions(String additionalInstructions) { this.additionalInstructions = additionalInstructions; }
}
