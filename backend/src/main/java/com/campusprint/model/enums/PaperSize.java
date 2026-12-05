package com.campusprint.model.enums;

public enum PaperSize {
    A4("A4"),
    A3("A3");

    private final String displayName;

    PaperSize(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
