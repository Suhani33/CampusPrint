package com.campusprint.model.enums;

public enum PrintSide {
    SINGLE_SIDE("Single Side"),
    DOUBLE_SIDE("Double Side");

    private final String displayName;

    PrintSide(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
