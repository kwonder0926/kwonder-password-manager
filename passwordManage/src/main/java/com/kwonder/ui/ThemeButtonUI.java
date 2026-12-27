package com.kwonder.ui;

import com.kwonder.theme.ThemeButtonStyle;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemePalette;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

final class ThemeButtonUI extends BasicButtonUI {
    public static ComponentUI createUI(JComponent component) {
        return new ThemeButtonUI();
    }

    @Override
    protected void installDefaults(AbstractButton button) {
        super.installDefaults(button);
        button.setOpaque(false);
        button.setBorder(new EmptyBorder(6, 14, 6, 14));
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    public Dimension getPreferredSize(JComponent component) {
        Dimension size = super.getPreferredSize(component);
        return new Dimension(Math.max(64, size.width), Math.max(30, size.height));
    }

    @Override
    public void paint(Graphics graphics, JComponent component) {
        AbstractButton button = (AbstractButton) component;
        String role = String.valueOf(button.getClientProperty(ThemeButton.ROLE_PROPERTY));
        ThemeButtonStyle style = ThemeManager.buttonStyle(role);
        ThemePalette palette = ThemeManager.palette();
        boolean pressed = button.getModel().isPressed() && button.isEnabled();
        boolean hovered = button.getModel().isRollover() && button.isEnabled();

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = button.getWidth();
            int height = button.getHeight();
            int arc = style.arc() >= 999 ? height : Math.min(style.arc(), height);
            Shape shape = new RoundRectangle2D.Double(.5, .5,
                    Math.max(0, width - 1), Math.max(0, height - 1), arc, arc);

            if (!button.isEnabled()) {
                paintDisabled(g, shape, palette, style, width, height, arc);
            } else if (style.treatment() == ThemeButtonStyle.Treatment.CLASSIC_BEVEL) {
                paintClassicBevel(g, shape, style, pressed, width, height);
            } else {
                paintModern(g, shape, style, pressed, hovered, width, height, arc);
            }

            paintFocusRing(g, button, shape, arc, palette);
            paintContent(g, button, style, pressed, palette);
        } finally {
            g.dispose();
        }
    }

    private void paintDisabled(Graphics2D g, Shape shape, ThemePalette palette,
                               ThemeButtonStyle style, int width, int height, int arc) {
        g.setColor(mix(palette.background(), palette.surface(), .35f));
        g.fill(shape);
        g.setColor(palette.border());
        g.draw(shape);
    }

    private void paintClassicBevel(Graphics2D g, Shape shape, ThemeButtonStyle style,
                                   boolean pressed, int width, int height) {
        g.setColor(style.background());
        g.fillRect(0, 0, width, height);
        if (pressed) {
            g.setColor(new Color(0x40, 0x40, 0x40));
            g.drawLine(0, 0, width - 1, 0);
            g.drawLine(0, 0, 0, height - 1);
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.drawLine(1, 1, width - 2, 1);
            g.drawLine(1, 1, 1, height - 2);
            g.setColor(Color.WHITE);
            g.drawLine(0, height - 1, width - 1, height - 1);
            g.drawLine(width - 1, 0, width - 1, height - 1);
            g.drawLine(1, height - 2, width - 2, height - 2);
            g.drawLine(width - 2, 1, width - 2, height - 2);
        } else {
            g.setColor(Color.WHITE);
            g.drawLine(0, 0, width - 1, 0);
            g.drawLine(0, 0, 0, height - 1);
            g.drawLine(1, 1, width - 2, 1);
            g.drawLine(1, 1, 1, height - 2);
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.drawLine(0, height - 1, width - 1, height - 1);
            g.drawLine(width - 1, 0, width - 1, height - 1);
            g.setColor(new Color(0x40, 0x40, 0x40));
            g.drawLine(1, height - 2, width - 2, height - 2);
            g.drawLine(width - 2, 1, width - 2, height - 2);
        }
    }

    private void paintModern(Graphics2D g, Shape shape, ThemeButtonStyle style,
                             boolean pressed, boolean hovered, int width, int height, int arc) {
        Color fill = pressed ? darken(style.hoverBackground(), .10f)
                : hovered ? style.hoverBackground() : style.background();
        boolean isMac = ThemeManager.currentTheme() == com.kwonder.theme.ThemeType.MACOS_SEQUOIA;
        boolean isWin11 = ThemeManager.currentTheme() == com.kwonder.theme.ThemeType.WINDOWS_11;
        if (isMac) {
            g.setColor(new Color(15, 23, 42, style.foreground().equals(Color.WHITE) ? 34 : 20));
            g.fill(new RoundRectangle2D.Double(0, 1.5, width, Math.max(0, height - 1), arc, arc));
        }
        g.setPaint(fillPaint(style, width, height, fill, isMac, pressed));
        g.fill(shape);

        if (style.treatment() == ThemeButtonStyle.Treatment.GLASS) {
            Shape oldClip = g.getClip();
            g.clip(shape);
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 115),
                    0, Math.max(1, height * .52f), new Color(255, 255, 255, 0)));
            g.fillRect(0, 0, width, Math.max(1, (int) (height * .52f)));
            g.setClip(oldClip);
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 242),
                    width, height, new Color(148, 163, 184, 89)));
            g.setStroke(new BasicStroke(1.5f));
        } else {
            g.setPaint(style.border());
            g.setStroke(new BasicStroke(1f));
        }
        g.draw(shape);

        if (isWin11 && !pressed) {
            // WinUI 3 bottom elevation edge on both standard and accent buttons
            Color bottomEdge = style.foreground().equals(Color.WHITE)
                    ? new Color(0, 56, 114)
                    : darken(style.border(), .14f);
            g.setColor(bottomEdge);
            g.drawLine(Math.max(2, arc / 2), height - 1,
                    Math.max(2, width - Math.max(2, arc / 2) - 1), height - 1);
        }
        if (style.treatment() == ThemeButtonStyle.Treatment.GLASS) {
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 160),
                    width, height, new Color(255, 255, 255, 20)));
            g.setStroke(new BasicStroke(1.1f));
            g.draw(new RoundRectangle2D.Double(1, 1,
                    Math.max(0, width - 2), Math.max(0, height - 2), arc, arc));
        }
        if (hovered && style.hoverBorder() != null) {
            g.setColor(style.hoverBorder());
            g.draw(shape);
        }
        if (pressed) {
            g.setColor(new Color(0, 0, 0, 22));
            g.fill(shape);
        }
    }

    private Paint fillPaint(ThemeButtonStyle style, int width, int height, Color fill,
                            boolean isMac, boolean pressed) {
        if (style.treatment() == ThemeButtonStyle.Treatment.XP_GRADIENT) {
            return new GradientPaint(0, 0, mix(fill, Color.WHITE, .34f),
                    0, height, fill);
        }
        if (style.treatment() == ThemeButtonStyle.Treatment.GLASS) {
            return new GradientPaint(0, 0, mix(fill, Color.WHITE, .28f),
                    width, height, fill);
        }
        if (isMac && !pressed) {
            boolean isPrimaryFill = style.foreground().equals(Color.WHITE);
            Color top = isPrimaryFill ? mix(fill, Color.WHITE, .20f)
                    : mix(fill, Color.WHITE, .40f);
            Color bottom = isPrimaryFill ? darken(fill, .06f)
                    : darken(fill, .05f);
            return new GradientPaint(0, 0, top, 0, height, bottom);
        }
        return fill;
    }

    private void paintFocusRing(Graphics2D g, AbstractButton button, Shape shape, int arc,
                                ThemePalette palette) {
        if (!(button.hasFocus()
                || button instanceof JButton jButton && jButton.isDefaultButton())) {
            return;
        }
        g.setColor(new Color(palette.accent().getRed(), palette.accent().getGreen(),
                palette.accent().getBlue(), 115));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new RoundRectangle2D.Double(1.5, 1.5,
                Math.max(0, button.getWidth() - 3),
                Math.max(0, button.getHeight() - 3), arc, arc));
    }

    private void paintContent(Graphics2D g, AbstractButton button, ThemeButtonStyle style,
                              boolean pressed, ThemePalette palette) {
        int width = button.getWidth();
        int height = button.getHeight();
        int offset = pressed ? 1 : 0;
        Rectangle viewRect = new Rectangle(8 + offset, 3 + offset,
                Math.max(0, width - 16), Math.max(0, height - 6));
        Rectangle iconRect = new Rectangle();
        Rectangle textRect = new Rectangle();
        String text = button.getText() == null ? "" : button.getText();
        Icon icon = button.getIcon();
        FontMetrics metrics = g.getFontMetrics(button.getFont());
        SwingUtilities.layoutCompoundLabel(button, metrics, text, icon,
                button.getVerticalAlignment(), button.getHorizontalAlignment(),
                button.getVerticalTextPosition(), button.getHorizontalTextPosition(),
                viewRect, iconRect, textRect, button.getIconTextGap());

        Color textColor = button.isEnabled() ? style.foreground() : palette.mutedText();
        g.setFont(button.getFont());
        g.setColor(textColor);
        if (icon != null) {
            icon.paintIcon(button, g, iconRect.x, iconRect.y);
        }
        if (!text.isEmpty()) {
            int baseline = textRect.y + (textRect.height - metrics.getHeight()) / 2
                    + metrics.getAscent();
            g.drawString(text, textRect.x, baseline);
        }
    }

    private static Color darken(Color color, float amount) {
        return mix(color, Color.BLACK, amount);
    }

    private static Color mix(Color first, Color second, float amount) {
        float clamped = Math.max(0f, Math.min(1f, amount));
        return new Color(
                Math.round(first.getRed() + (second.getRed() - first.getRed()) * clamped),
                Math.round(first.getGreen() + (second.getGreen() - first.getGreen()) * clamped),
                Math.round(first.getBlue() + (second.getBlue() - first.getBlue()) * clamped),
                Math.round(first.getAlpha() + (second.getAlpha() - first.getAlpha()) * clamped));
    }
}
