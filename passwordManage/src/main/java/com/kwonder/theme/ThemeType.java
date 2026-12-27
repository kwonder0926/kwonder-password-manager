package com.kwonder.theme;

public enum ThemeType {
    APPLE_LIQUID_GLASS("Apple Liquid Glass", "苹果液态玻璃"),
    MACOS_SEQUOIA("macOS Sequoia", "macOS 原生"),
    WINDOWS_11("Windows 11", "Windows 11"),
    WINDOWS_XP("Windows XP", "Windows XP"),
    WINDOWS_2000("Windows 2000", "Windows 2000"),
    IOS("iOS", "iOS"),
    ANDROID_MATERIAL_3("Android Material 3", "Android Material 3");

    private final String persistedName;
    private final String displayName;

    ThemeType(String persistedName, String displayName) {
        this.persistedName = persistedName;
        this.displayName = displayName;
    }

    public String getPersistedName() {
        return persistedName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ThemeType fromPersistedName(String value) {
        if (value != null) {
            for (ThemeType theme : values()) {
                if (theme.persistedName.equalsIgnoreCase(value.trim())) {
                    return theme;
                }
            }
        }
        return WINDOWS_11;
    }
}
