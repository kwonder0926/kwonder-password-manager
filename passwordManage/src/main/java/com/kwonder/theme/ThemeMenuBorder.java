package com.kwonder.theme;

import javax.swing.border.AbstractBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public final class ThemeMenuBorder extends AbstractBorder {
    @Override
    public Insets getBorderInsets(Component c) {
        int inset = ThemeManager.currentTheme() == ThemeType.WINDOWS_2000 ? 2 : 1;
        return new Insets(inset, inset, inset, inset);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
        int value = ThemeManager.currentTheme() == ThemeType.WINDOWS_2000 ? 2 : 1;
        insets.set(value, value, value, value);
        return insets;
    }

    @Override
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
        ThemePalette palette = ThemeManager.palette();
        ThemeType theme = ThemeManager.currentTheme();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (theme == ThemeType.WINDOWS_2000) {
                g.setColor(Color.WHITE);
                g.fillRect(x, y, width - 1, 1);
                g.fillRect(x, y, 1, height - 1);
                g.setColor(palette.border());
                g.fillRect(x, y + height - 2, width, 2);
                g.fillRect(x + width - 2, y, 2, height);
                g.setColor(new Color(0x40, 0x40, 0x40));
                g.drawRect(x, y, width - 1, height - 1);
                return;
            }

            int arc = Math.min(palette.arc(), 14);
            Shape shape = new RoundRectangle2D.Double(x + .5, y + .5,
                    Math.max(0, width - 1), Math.max(0, height - 1), arc, arc);
            g.setColor(theme == ThemeType.WINDOWS_XP
                    ? new Color(0x00, 0x54, 0xE3) : palette.border());
            g.setStroke(new BasicStroke(theme == ThemeType.APPLE_LIQUID_GLASS ? 1.5f : 1f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
    }
}
