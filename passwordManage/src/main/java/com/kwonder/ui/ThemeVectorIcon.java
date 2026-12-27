package com.kwonder.ui;

import com.kwonder.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;

public final class ThemeVectorIcon implements Icon {
    public enum Kind {
        SEARCH,
        MORE,
        CHECK,
        CHEVRON,
        MENU,
        COPY,
        SIDEBAR,
        EXTERNAL_LINK,
        SHIELD,
        CHEVRON_DOWN
    }

    private final Kind kind;
    private final int size;
    private final String colorKey;

    public ThemeVectorIcon(Kind kind, int size, String colorKey) {
        this.kind = kind;
        this.size = size;
        this.colorKey = colorKey;
    }

    public static ThemeVectorIcon search(int size) {
        return new ThemeVectorIcon(Kind.SEARCH, size,
                "TextField.placeholderForeground");
    }

    public static ThemeVectorIcon more(int size) {
        return new ThemeVectorIcon(Kind.MORE, size, "Label.foreground");
    }

    public static ThemeVectorIcon copy(int size) {
        return new ThemeVectorIcon(Kind.COPY, size, "button.role");
    }

    public static ThemeVectorIcon sidebar(int size) {
        return new ThemeVectorIcon(Kind.SIDEBAR, size, "Label.foreground");
    }

    public static ThemeVectorIcon externalLink(int size) {
        return new ThemeVectorIcon(Kind.EXTERNAL_LINK, size, "button.role");
    }

    public static ThemeVectorIcon shield(int size) {
        return new ThemeVectorIcon(Kind.SHIELD, size, "button.role");
    }

    public static ThemeVectorIcon chevronDown(int size) {
        return new ThemeVectorIcon(Kind.CHEVRON_DOWN, size, "button.role");
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        if (kind == Kind.CHECK
                && component instanceof AbstractButton button
                && !button.isSelected()) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(iconColor(component));
            g.setStroke(new BasicStroke(Math.max(1.35f, size / 11f),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.translate(x, y);
            double scale = size / 16.0;
            g.scale(scale, scale);
            switch (kind) {
                case SEARCH -> paintSearch(g);
                case MORE -> paintMore(g);
                case CHECK -> paintCheck(g);
                case CHEVRON -> paintChevron(g);
                case MENU -> paintMenu(g);
                case COPY -> paintCopy(g);
                case SIDEBAR -> paintSidebar(g);
                case EXTERNAL_LINK -> paintExternalLink(g);
                case SHIELD -> paintShield(g);
                case CHEVRON_DOWN -> paintChevronDown(g);
            }
        } finally {
            g.dispose();
        }
    }

    private Color iconColor(Component component) {
        if ("button.role".equals(colorKey) && component instanceof AbstractButton button) {
            if (!button.isEnabled()) {
                return ThemeManager.palette().mutedText();
            }
            Object role = button.getClientProperty(ThemeButton.ROLE_PROPERTY);
            return ThemeManager.buttonStyle(role == null ? ThemeButton.STANDARD : String.valueOf(role))
                    .foreground();
        }
        String activeColorKey = switch (kind) {
            case CHECK -> "RadioButtonMenuItem.selectionForeground";
            case CHEVRON -> "Menu.selectionForeground";
            default -> null;
        };
        if (activeColorKey != null && component instanceof AbstractButton button
                && (button.getModel().isArmed() || button.getModel().isRollover())) {
            Color activeColor = UIManager.getColor(activeColorKey);
            if (activeColor != null) {
                return activeColor;
            }
        }
        Color color = UIManager.getColor(colorKey);
        if (color == null) {
            color = UIManager.getColor("Label.foreground");
        }
        return color != null ? color : ThemeManager.palette().mutedText();
    }

    private void paintSearch(Graphics2D g) {
        g.drawOval(2, 2, 8, 8);
        g.drawLine(9, 9, 14, 14);
    }

    private void paintMore(Graphics2D g) {
        g.fillOval(2, 6, 3, 3);
        g.fillOval(7, 6, 3, 3);
        g.fillOval(12, 6, 3, 3);
    }

    private void paintCheck(Graphics2D g) {
        Path2D path = new Path2D.Double();
        path.moveTo(3.2, 8.4);
        path.lineTo(6.6, 11.7);
        path.lineTo(12.9, 4.8);
        g.draw(path);
    }

    private void paintChevron(Graphics2D g) {
        Path2D path = new Path2D.Double();
        path.moveTo(6.2, 3);
        path.lineTo(10.8, 8);
        path.lineTo(6.2, 13);
        g.draw(path);
    }

    private void paintMenu(Graphics2D g) {
        g.drawLine(3, 5, 13, 5);
        g.drawLine(3, 8, 13, 8);
        g.drawLine(3, 11, 13, 11);
    }

    private void paintCopy(Graphics2D g) {
        g.drawRoundRect(5, 5, 8, 8, 2, 2);
        Path2D back = new Path2D.Double();
        back.moveTo(10.5, 5);
        back.lineTo(10.5, 3.6);
        back.quadTo(10.5, 2.5, 9.4, 2.5);
        back.lineTo(3.6, 2.5);
        back.quadTo(2.5, 2.5, 2.5, 3.6);
        back.lineTo(2.5, 9.4);
        back.quadTo(2.5, 10.5, 3.6, 10.5);
        back.lineTo(5, 10.5);
        g.draw(back);
    }

    private void paintSidebar(Graphics2D g) {
        g.drawRoundRect(2, 3, 12, 10, 2, 2);
        g.drawLine(6, 3, 6, 13);
    }

    private void paintExternalLink(Graphics2D g) {
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(9, 2.5);
        arrow.lineTo(13.5, 2.5);
        arrow.lineTo(13.5, 7);
        arrow.moveTo(13.5, 2.5);
        arrow.lineTo(7.5, 8.5);
        g.draw(arrow);
        Path2D box = new Path2D.Double();
        box.moveTo(7, 3.5);
        box.lineTo(3.5, 3.5);
        box.quadTo(2.5, 3.5, 2.5, 4.5);
        box.lineTo(2.5, 12.5);
        box.quadTo(2.5, 13.5, 3.5, 13.5);
        box.lineTo(11.5, 13.5);
        box.quadTo(12.5, 13.5, 12.5, 12.5);
        box.lineTo(12.5, 9);
        g.draw(box);
    }

    private void paintShield(Graphics2D g) {
        Path2D shield = new Path2D.Double();
        shield.moveTo(8, 2);
        shield.lineTo(13, 4);
        shield.lineTo(13, 8);
        shield.curveTo(13, 11.2, 10.6, 13.1, 8, 14.2);
        shield.curveTo(5.4, 13.1, 3, 11.2, 3, 8);
        shield.lineTo(3, 4);
        shield.closePath();
        g.draw(shield);
        Path2D tick = new Path2D.Double();
        tick.moveTo(5.8, 8.2);
        tick.lineTo(7.4, 9.8);
        tick.lineTo(10.5, 6.4);
        g.draw(tick);
    }

    private void paintChevronDown(Graphics2D g) {
        Path2D path = new Path2D.Double();
        path.moveTo(4, 6.2);
        path.lineTo(8, 10.2);
        path.lineTo(12, 6.2);
        g.draw(path);
    }
}
