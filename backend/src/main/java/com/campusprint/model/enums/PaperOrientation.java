package com.campusprint.model.enums;

public enum PaperOrientation {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape");

    private final String displayName;

    PaperOrientation(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
