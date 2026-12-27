package com.kwonder.ui;

import com.formdev.flatlaf.ui.FlatTitlePane;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemePalette;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import java.awt.*;

final class ThemeTitlePane extends FlatTitlePane {
    ThemeTitlePane(JRootPane rootPane) {
        super(rootPane);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        ThemePalette palette = ThemeManager.palette();
        ThemeType theme = ThemeManager.currentTheme();
        boolean active = window == null || window.isActive();
        Color start = palette.titleBarStart();
        Color end = palette.titleBarEnd();
        if (!active && theme != ThemeType.WINDOWS_2000 && theme != ThemeType.WINDOWS_XP) {
            start = mix(start, palette.background(), .45f);
            end = mix(end, palette.background(), .45f);
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            if (theme == ThemeType.WINDOWS_2000) {
                g.setPaint(new GradientPaint(0, 0, start, getWidth(), 0, end));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(0, 0, 0, 55));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            } else if (theme == ThemeType.WINDOWS_XP) {
                g.setPaint(new GradientPaint(0, 0, new Color(0x1A, 0x74, 0xF0),
                    0, getHeight(), new Color(0x00, 0x3A, 0xA8)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 130),
                    0, getHeight() * .58f, new Color(255, 255, 255, 0)));
                g.fillRect(0, 0, getWidth(), (int) (getHeight() * .58f));
                g.setColor(new Color(0x00, 0x2A, 0x78));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            } else if (theme == ThemeType.APPLE_LIQUID_GLASS) {
                g.setPaint(new GradientPaint(0, 0, new Color(236, 244, 255, 235),
                        getWidth(), getHeight(), new Color(245, 235, 255, 235)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(255, 255, 255, 140));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            } else if (theme == ThemeType.MACOS_SEQUOIA) {
                g.setPaint(new GradientPaint(0, 0, start, 0, getHeight(), end));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(255, 255, 255, 145));
                g.drawLine(0, 0, getWidth(), 0);
                g.setColor(active ? new Color(180, 180, 188) : new Color(202, 202, 208));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            } else if (theme == ThemeType.WINDOWS_11) {
                g.setPaint(new GradientPaint(0, 0, start, getWidth(), 0, end));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(active ? new Color(208, 218, 230) : new Color(220, 226, 234));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            } else {
                g.setColor(start);
                g.fillRect(0, 0, getWidth(), getHeight());
                if (!start.equals(end)) {
                    g.setPaint(new GradientPaint(0, 0, start,
                            getWidth(), 0, end));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
                g.setColor(new Color(0, 0, 0, 24));
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            }
        } finally {
            g.dispose();
        }
    }

    private static Color mix(Color first, Color second, float amount) {
        return new Color(
                Math.round(first.getRed() + (second.getRed() - first.getRed()) * amount),
                Math.round(first.getGreen() + (second.getGreen() - first.getGreen()) * amount),
                Math.round(first.getBlue() + (second.getBlue() - first.getBlue()) * amount),
                Math.round(first.getAlpha() + (second.getAlpha() - first.getAlpha()) * amount));
    }
}
