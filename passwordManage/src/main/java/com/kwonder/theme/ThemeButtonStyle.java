package com.kwonder.theme;

import java.awt.Color;

public record ThemeButtonStyle(
        Color background,
        Color foreground,
        Color border,
        Color hoverBackground,
        Color hoverBorder,
        int arc,
        Treatment treatment
) {
    public enum Treatment {
        FLAT,
        XP_GRADIENT,
        CLASSIC_BEVEL,
        GLASS
    }
}
