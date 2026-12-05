package com.campusprint.model.enums;

public enum BindingType {
    NONE("No Binding"),
    SPIRAL("Spiral Binding"),
    STAPLING("Stapling");

    private final String displayName;

    BindingType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
