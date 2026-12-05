package com.campusprint.model.enums;

public enum PrintType {
    BLACK_AND_WHITE("Black & White"),
    COLOR("Colour");

    private final String displayName;

    PrintType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
