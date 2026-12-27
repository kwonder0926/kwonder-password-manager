package com.kwonder.ui;

import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 按当前皮肤绘制应用窗口与界面内使用的多分辨率品牌图标。
 */
public final class AppIconFactory {
    private static final int[] WINDOW_ICON_SIZES = {16, 24, 32, 48, 64, 128, 256};

    private static ThemeType cachedTheme;
    private static List<Image> cachedWindowIcons;

    private AppIconFactory() {
    }

    public static synchronized List<Image> windowIconImages() {
        ThemeType theme = ThemeManager.currentTheme();
        if (cachedWindowIcons != null && cachedTheme == theme) {
            return cachedWindowIcons;
        }

        BufferedImage[] variants = new BufferedImage[WINDOW_ICON_SIZES.length];
        for (int i = 0; i < WINDOW_ICON_SIZES.length; i++) {
            variants[i] = renderImage(WINDOW_ICON_SIZES[i]);
        }
        BaseMultiResolutionImage multiResolutionImage =
                new BaseMultiResolutionImage(variants);
        List<Image> iconImages = new ArrayList<>(variants.length + 1);
        iconImages.add(multiResolutionImage);
        for (BufferedImage variant : variants) {
            iconImages.add(variant);
        }
        cachedTheme = theme;
        cachedWindowIcons = List.copyOf(iconImages);
        return cachedWindowIcons;
    }

    public static Icon createIcon(int size) {
        int iconSize = Math.max(8, size);
        return new Icon() {
            @Override
            public int getIconWidth() {
                return iconSize;
            }

            @Override
            public int getIconHeight() {
                return iconSize;
            }

            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.drawImage(renderImage(iconSize), x, y, null);
                } finally {
                    g.dispose();
                }
            }
        };
    }

    public static Image trayIconImage() {
        return new BaseMultiResolutionImage(
                renderImage(16),
                renderImage(24),
                renderImage(32),
                renderImage(48));
    }

    public static BufferedImage renderImage(int size) {
        int iconSize = Math.max(8, size);
        BufferedImage image = new BufferedImage(iconSize, iconSize,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                    RenderingHints.VALUE_STROKE_PURE);
            double scale = iconSize / 64.0;
            g.scale(scale, scale);
            paintIcon(g, ThemeManager.currentTheme());
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void paintIcon(Graphics2D g, ThemeType theme) {
        boolean classic = theme == ThemeType.WINDOWS_2000
                || theme == ThemeType.WINDOWS_XP;
        boolean apple = theme == ThemeType.MACOS_SEQUOIA
                || theme == ThemeType.IOS
                || theme == ThemeType.APPLE_LIQUID_GLASS;

        Color start;
        Color end;
        Color border;
        Color lock;
        Color keyhole;
        Color lockOutline;
        double arc;
        if (classic) {
            start = new Color(0xF5, 0x9E, 0x0B);
            end = new Color(0xD9, 0x77, 0x06);
            border = new Color(0x7C, 0x3F, 0x00);
            lock = Color.WHITE;
            keyhole = new Color(0x8A, 0x4B, 0x00);
            lockOutline = new Color(0x6B, 0x3F, 0x00);
            arc = 12;
        } else if (apple) {
            start = new Color(0x00, 0x7A, 0xFF);
            end = new Color(0x00, 0xC7, 0xBE);
            border = new Color(255, 255, 255, 185);
            lock = Color.WHITE;
            keyhole = new Color(0x00, 0x5E, 0xA8);
            lockOutline = null;
            arc = 20;
        } else if (theme == ThemeType.WINDOWS_11) {
            start = new Color(0x00, 0x67, 0xC0);
            end = new Color(0x00, 0x4C, 0x93);
            border = new Color(0x00, 0x3B, 0x72, 185);
            lock = Color.WHITE;
            keyhole = new Color(0x00, 0x67, 0xC0);
            lockOutline = null;
            arc = 13;
        } else {
            start = new Color(0x67, 0x50, 0xA4);
            end = new Color(0x4F, 0x37, 0x8B);
            border = new Color(0x3D, 0x2A, 0x70, 150);
            lock = new Color(0xF3, 0xED, 0xF7);
            keyhole = new Color(0x21, 0x00, 0x5D);
            lockOutline = null;
            arc = 20;
        }

        Shape shadow = new RoundRectangle2D.Double(4, 6, 56, 56, arc, arc);
        g.setColor(new Color(15, 23, 42, classic ? 50 : 34));
        g.fill(shadow);

        Shape badge = new RoundRectangle2D.Double(3.5, 3.5, 57, 57, arc, arc);
        g.setPaint(new GradientPaint(3, 3, start, 61, 61, end));
        g.fill(badge);

        Shape oldClip = g.getClip();
        g.clip(badge);
        g.setPaint(new GradientPaint(3, 3, new Color(255, 255, 255, 110),
                3, 35, new Color(255, 255, 255, 0)));
        g.fillRect(2, 2, 60, 34);
        if (theme == ThemeType.APPLE_LIQUID_GLASS || apple) {
            g.setColor(new Color(255, 255, 255, 42));
            g.fill(new java.awt.geom.Ellipse2D.Double(7, 5, 34, 26));
        }
        g.setClip(oldClip);

        g.setColor(border);
        g.setStroke(new BasicStroke(classic ? 2.1f : 1.25f));
        g.draw(new RoundRectangle2D.Double(4, 4, 56, 56, arc, arc));
        paintLock(g, lock, keyhole, lockOutline);
    }

    private static void paintLock(Graphics2D g, Color body, Color keyhole,
                                  Color outline) {
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(22, 31.5);
        shackle.lineTo(22, 23);
        shackle.curveTo(22, 10, 42, 10, 42, 23);
        shackle.lineTo(42, 31.5);

        if (outline != null) {
            g.setColor(outline);
            g.setStroke(new BasicStroke(7.4f, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(shackle);
        }
        g.setColor(body);
        g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.draw(shackle);

        Shape lockBody = new RoundRectangle2D.Double(14.5, 27.5, 35, 27, 8, 8);
        if (outline != null) {
            g.setColor(outline);
            g.fill(new RoundRectangle2D.Double(13.4, 26.4, 37.2, 29.2, 9, 9));
        }
        g.setColor(body);
        g.fill(lockBody);

        g.setColor(keyhole);
        g.fill(new java.awt.geom.Ellipse2D.Double(29, 36, 6.5, 6.5));
        g.fill(new RoundRectangle2D.Double(31.1, 40.6, 2.5, 7, 2.5, 2.5));
    }
}
