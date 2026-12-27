package com.kwonder.ui;

import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemePalette;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

public final class ThemeSurfacePanel extends JPanel {
    public enum Role {
        TRANSPARENT,
        CANVAS,
        TOOLBAR,
        CARD,
        DIALOG,
        DIVIDER
    }

    private final Role role;

    public ThemeSurfacePanel(LayoutManager layout, Role role) {
        super(layout);
        this.role = role;
        setOpaque(false);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setOpaque(false);
    }

    @Override
    public Insets getInsets() {
        Insets insets = super.getInsets();
        if (role == Role.CARD && ThemeManager.currentTheme() == ThemeType.IOS) {
            return new Insets(insets.top + 8, insets.left + 8,
                    insets.bottom + 8, insets.right + 8);
        }
        return insets;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (role == Role.TRANSPARENT) {
            return;
        }
        ThemePalette palette = ThemeManager.palette();
        ThemeType theme = ThemeManager.currentTheme();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();

            if (role == Role.DIVIDER) {
                g.setColor(palette.border());
                g.fillRect(0, 0, width, height);
                return;
            }
            if (role == Role.CANVAS) {
                paintCanvas(g, theme, palette, width, height);
                return;
            }
            if (theme == ThemeType.APPLE_LIQUID_GLASS) {
                paintFrosted(g, role, width, height, palette);
                return;
            }

            int arc = switch (role) {
                case TOOLBAR -> theme == ThemeType.IOS ? 14
                        : theme == ThemeType.ANDROID_MATERIAL_3
                        ? Math.min(palette.arc(), 18)
                        : theme == ThemeType.WINDOWS_11 ? 6
                        : theme == ThemeType.MACOS_SEQUOIA ? 10 : palette.arc();
                case CARD -> theme == ThemeType.IOS ? 14
                        : theme == ThemeType.WINDOWS_11 ? 6
                        : theme == ThemeType.MACOS_SEQUOIA ? 10 : palette.arc();
                case DIALOG -> palette.windowArc();
                default -> 0;
            };
            if (theme == ThemeType.WINDOWS_2000) {
                paintWindows2000(g, role, width, height, palette);
                return;
            }

            Shape shape = new RoundRectangle2D.Double(.5, .5,
                    Math.max(0, width - 1), Math.max(0, height - 1), arc, arc);
            boolean iosCard = theme == ThemeType.IOS
                    && (role == Role.TOOLBAR || role == Role.CARD);
            Color fill = switch (role) {
                case TOOLBAR -> palette.toolbar();
                case CARD -> palette.surface();
                case DIALOG -> palette.surface();
                default -> palette.background();
            };
            if (iosCard) {
                g.setColor(new Color(15, 23, 42, 12));
                g.fill(new RoundRectangle2D.Double(0, 1.5,
                        Math.max(0, width - .5), Math.max(0, height - .5),
                        arc, arc));
            }
            if (theme == ThemeType.MACOS_SEQUOIA && role == Role.CARD) {
                g.setColor(new Color(15, 23, 42, 22));
                g.fill(new RoundRectangle2D.Double(0, 2, width, height, arc, arc));
            }
            if (theme == ThemeType.WINDOWS_11 && role == Role.CARD) {
                g.setColor(new Color(15, 35, 66, 12));
                g.fill(new RoundRectangle2D.Double(0, 1.5, width, height, arc, arc));
            }
            if (theme == ThemeType.MACOS_SEQUOIA && role == Role.TOOLBAR) {
                g.setPaint(new GradientPaint(0, 0, new Color(235, 235, 239),
                        0, height, new Color(220, 220, 225)));
            } else if (role == Role.CARD && theme == ThemeType.WINDOWS_XP) {
                g.setPaint(new GradientPaint(0, 0, Color.WHITE, 0, height, fill));
            } else {
                g.setPaint(fill);
            }
            g.fill(shape);

            if (theme == ThemeType.ANDROID_MATERIAL_3 && role == Role.TOOLBAR) {
                g.setColor(palette.background());
                g.fill(shape);
            }
            if (!iosCard && (theme != ThemeType.IOS || role == Role.DIALOG)) {
                g.setColor(theme == ThemeType.MACOS_SEQUOIA && role == Role.TOOLBAR
                        ? new Color(184, 184, 192) : palette.border());
                g.setStroke(new BasicStroke(1f));
                g.draw(shape);
            }
            if (theme == ThemeType.MACOS_SEQUOIA && role == Role.TOOLBAR) {
                Shape oldClip = g.getClip();
                g.clip(shape);
                g.setColor(new Color(255, 255, 255, 165));
                g.drawLine(1, 1, width - 2, 1);
                g.setColor(new Color(0, 0, 0, 22));
                g.drawLine(1, height - 1, width - 2, height - 1);
                g.setClip(oldClip);
            }
        } finally {
            g.dispose();
        }
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        ThemeType theme = ThemeManager.currentTheme();
        boolean roundedSurface = role == Role.TOOLBAR || role == Role.CARD
                || role == Role.DIALOG;
        boolean clipChildren = theme == ThemeType.APPLE_LIQUID_GLASS
                && roundedSurface
                || theme == ThemeType.IOS
                && (role == Role.TOOLBAR || role == Role.CARD);
        if (clipChildren) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int arc = theme == ThemeType.APPLE_LIQUID_GLASS
                        ? Math.max(10, Math.min(14, ThemeManager.palette().arc()))
                        : 14;
                g.clip(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(),
                        arc, arc));
                super.paintChildren(g);
            } finally {
                g.dispose();
            }
            return;
        }
        super.paintChildren(graphics);
    }

    private void paintCanvas(Graphics2D g, ThemeType theme, ThemePalette palette,
                             int width, int height) {
        if (theme == ThemeType.APPLE_LIQUID_GLASS) {
            paintLiquidBackdrop(g, width, height);
        } else if (theme == ThemeType.ANDROID_MATERIAL_3) {
            // Material 3 uses a clean flat canvas; no decorative rings behind the table.
            g.setColor(palette.background());
            g.fillRect(0, 0, width, height);
        } else {
            g.setColor(palette.background());
            g.fillRect(0, 0, width, height);
        }
    }

    private void paintFrosted(Graphics2D g, Role role, int width, int height,
                              ThemePalette palette) {
        int arc = Math.max(10, Math.min(14, palette.arc()));
        Shape shape = new RoundRectangle2D.Double(.75, .75,
                Math.max(0, width - 1.5), Math.max(0, height - 1.5), arc, arc);

        g.setColor(new Color(148, 163, 184, 30));
        g.fill(new RoundRectangle2D.Double(0, 1.5,
                Math.max(0, width - 1), Math.max(0, height - 1), arc, arc));

        Shape oldClip = g.getClip();
        g.clip(shape);
        paintLiquidSlice(g, width, height);
        g.setColor(new Color(255, 255, 255, 158));
        g.fill(shape);
        if (role == Role.TOOLBAR) {
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 115),
                    0, Math.max(1, height * .58f), new Color(255, 255, 255, 0)));
            g.fillRect(0, 0, width, Math.max(1, (int) (height * .58f)));
        }
        g.setClip(oldClip);

        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 242),
                width, height, new Color(148, 163, 184, 89)));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(shape);
        g.setColor(new Color(255, 255, 255, 105));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(2, 2,
                Math.max(0, width - 4), Math.max(0, height - 4), arc, arc));
    }

    private void paintLiquidBackdrop(Graphics2D g, int width, int height) {
        Component content = contentPane();
        if (content == null) {
            g.setPaint(new GradientPaint(0, 0, new Color(240, 244, 248),
                    width, height, new Color(233, 242, 250)));
            g.fillRect(0, 0, width, height);
            return;
        }
        Point point = SwingUtilities.convertPoint(this, 0, 0, content);
        BufferedImage backdrop = ThemeManager.liquidBackdrop(
                content.getWidth(), content.getHeight());
        g.drawImage(backdrop, 0, 0, width, height,
                point.x, point.y, point.x + width, point.y + height, this);
    }

    private void paintLiquidSlice(Graphics2D g, int width, int height) {
        Component content = contentPane();
        if (content == null) {
            g.setPaint(new GradientPaint(0, 0, new Color(240, 244, 248),
                    width, height, new Color(233, 242, 250)));
            g.fillRect(0, 0, width, height);
            return;
        }
        Point point = SwingUtilities.convertPoint(this, 0, 0, content);
        BufferedImage backdrop = ThemeManager.liquidBackdrop(
                content.getWidth(), content.getHeight());
        g.drawImage(backdrop, 0, 0, width, height,
                point.x, point.y, point.x + width, point.y + height, this);
    }

    private Component contentPane() {
        Window window = SwingUtilities.getWindowAncestor(this);
        return window instanceof RootPaneContainer container
                ? container.getContentPane() : null;
    }

    private void paintWindows2000(Graphics2D g, Role role, int width, int height,
                                  ThemePalette palette) {
        Color fill = role == Role.CARD ? Color.WHITE : palette.background();
        g.setColor(fill);
        g.fillRect(0, 0, width, height);
        if (role == Role.CARD) {
            g.setColor(new Color(0x40, 0x40, 0x40));
            g.drawRect(0, 0, width - 1, height - 1);
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.drawLine(1, 1, width - 2, 1);
            g.drawLine(1, 1, 1, height - 2);
            g.setColor(Color.WHITE);
            g.drawLine(1, height - 2, width - 2, height - 2);
            g.drawLine(width - 2, 1, width - 2, height - 2);
        } else {
            g.setColor(Color.WHITE);
            g.drawLine(0, 0, width - 1, 0);
            g.drawLine(0, 0, 0, height - 1);
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.drawLine(0, height - 1, width - 1, height - 1);
            g.drawLine(width - 1, 0, width - 1, height - 1);
        }
    }
}
