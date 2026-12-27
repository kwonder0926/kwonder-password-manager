package com.kwonder.theme;

import java.awt.Color;

public record ThemePalette(
        Color background,
        Color surface,
        Color toolbar,
        Color border,
        Color text,
        Color mutedText,
        Color accent,
        Color accentSoft,
        Color selection,
        Color selectionForeground,
        Color hover,
        Color secondaryButton,
        Color secondaryButtonText,
        Color danger,
        Color dangerSoft,
        Color dangerForeground,
        Color titleBarStart,
        Color titleBarEnd,
        Color titleBarForeground,
        int arc,
        int windowArc,
        int focusWidth,
        boolean zebraStriping,
        boolean liquidGlass,
        boolean threeDimensional
) {
}
