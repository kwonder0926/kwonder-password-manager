package com.kwonder.ui;

import com.formdev.flatlaf.util.FontUtils;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 统一管理内置字体、主题字体规则以及组件树的字体刷新。
 */
public final class FontManager {
    public static final String FONT_ROLE_PROPERTY = "themeFontRole";

    public enum Role {
        BODY,
        UI,
        PRIMARY_BUTTON,
        TITLE,
        HINT,
        MONO,
        MENU,
        TITLE_BAR
    }

    private static final String SANS_RESOURCE_OTF = "/fonts/AppSans-Regular.otf";
    private static final String SANS_RESOURCE_TTF = "/fonts/AppSans-Regular.ttf";
    private static final String MONO_RESOURCE = "/fonts/AppMono-Regular.ttf";
    private static final String CJK_PROBE = "中文菜单表格注释";

    private static Font embeddedSans;
    private static Font embeddedMono;
    private static Font bodyBase;
    private static Font uiBase;
    private static Font monoBase;
    private static boolean classic;
    private static boolean ios;

    static {
        embeddedSans = loadFirst(SANS_RESOURCE_OTF, SANS_RESOURCE_TTF);
        embeddedMono = loadFirst(MONO_RESOURCE);
        applyTheme(ThemeManager.currentTheme());
    }

    private FontManager() {
    }

    public static void applyTheme(ThemeType themeType) {
        classic = themeType == ThemeType.WINDOWS_2000
                || themeType == ThemeType.WINDOWS_XP;
        ios = themeType == ThemeType.IOS;
        if (classic) {
            bodyBase = compositeFont(resolveFamily("SimSun", "宋体", "Tahoma",
                    "Microsoft YaHei UI", Font.SANS_SERIF), Font.PLAIN, 12f);
            uiBase = compositeFont(resolveFamily("Tahoma", "SimSun",
                    "Microsoft YaHei UI", Font.SANS_SERIF), Font.PLAIN, 12f);
            monoBase = compositeFont(resolveFamily("Tahoma", "Consolas",
                    Font.MONOSPACED), Font.PLAIN, 12f);
        } else {
            String bodyFamily = embeddedSans != null ? embeddedSans.getFamily()
                    : resolveFamily("Microsoft YaHei UI", "Microsoft YaHei",
                    "Segoe UI", Font.SANS_SERIF);
            bodyBase = compositeFont(bodyFamily, Font.PLAIN, ios ? 14.5f : 13.5f);
            uiBase = bodyBase;
            String monoFamily = embeddedMono != null ? embeddedMono.getFamily()
                    : resolveFamily("Consolas", "JetBrains Mono",
                    Font.MONOSPACED);
            monoBase = compositeFont(monoFamily, Font.PLAIN, ios ? 14.5f : 13.5f);
        }
    }

    public static boolean isClassic() {
        return classic;
    }

    public static boolean isIos() {
        return ios;
    }

    public static Font bodyFont() {
        return bodyBase.deriveFont(classic ? 12f : ios ? 14.5f : 13.5f);
    }

    public static Font uiFont() {
        return uiBase.deriveFont(classic ? 12f : ios ? 14.5f : 13.5f);
    }

    public static Font titleFont() {
        return bodyBase.deriveFont(Font.BOLD, classic ? 16f : ios ? 21f : 20f);
    }

    public static Font hintFont() {
        return bodyBase.deriveFont(ios ? 14.5f : 12f);
    }

    public static Font monoFont() {
        return monoBase.deriveFont(classic ? 12f : ios ? 14.5f : 13.5f);
    }

    public static Font menuFont() {
        return uiBase.deriveFont(classic ? 12f : ios ? 14.5f : 13.5f);
    }

    public static Font titleBarFont() {
        return uiBase.deriveFont(Font.BOLD, classic ? 12f : ios ? 14.5f : 13f);
    }

    public static Font tableHeaderFont() {
        boolean mac = ThemeManager.currentTheme() == ThemeType.MACOS_SEQUOIA;
        return bodyBase.deriveFont(ios || mac ? Font.BOLD : Font.PLAIN,
                classic ? 12f : ios ? 14.5f : mac ? 12.5f : 13f);
    }

    public static Font primaryButtonFont() {
        return uiBase.deriveFont(ios ? Font.BOLD : Font.PLAIN,
                classic ? 12f : ios ? 14.5f : 13.5f);
    }

    public static Font largeButtonFont() {
        return primaryButtonFont().deriveFont(Font.BOLD, ios ? 14.5f : 14f);
    }

    public static void applyFont(Component component, Role role) {
        if (component == null) {
            return;
        }
        if (component instanceof JComponent jComponent) {
            jComponent.putClientProperty(FONT_ROLE_PROPERTY, role);
        }
        component.setFont(fontForRole(role, component.getFont()));
    }

    public static void refreshComponentTree(Component root) {
        if (root == null) {
            return;
        }
        refreshComponent(root);
    }

    private static void refreshComponent(Component component) {
        applyComponentFont(component);
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                refreshComponent(child);
            }
        }
    }

    private static void applyComponentFont(Component component) {
        if (!(component instanceof JComponent jComponent)) {
            return;
        }
        Object role = jComponent.getClientProperty(FONT_ROLE_PROPERTY);
        if (role instanceof Role fontRole) {
            component.setFont(fontForRole(fontRole, component.getFont()));
            return;
        }
        if (component instanceof JMenu || component instanceof JMenuItem
                || component instanceof JPopupMenu) {
            component.setFont(menuFont());
        } else if (component instanceof JTable) {
            component.setFont(bodyFont());
        } else if (component instanceof JTableHeader) {
            component.setFont(tableHeaderFont());
        } else if (component instanceof JTextComponent) {
            component.setFont(bodyFont());
        } else if (component instanceof JButton
                || component instanceof JCheckBox
                || component instanceof JRadioButton
                || component instanceof JToggleButton
                || component instanceof JComboBox
                || component instanceof JSpinner
                || component instanceof JSlider) {
            component.setFont(uiFont());
        } else if (component instanceof JLabel
                || component instanceof JEditorPane
                || component instanceof JTextPane
                || component instanceof JList
                || component instanceof JTree) {
            component.setFont(bodyFont());
        }
    }

    private static Font fontForRole(Role role, Font current) {
        Font font = switch (role) {
            case BODY -> bodyFont();
            case UI -> uiFont();
            case PRIMARY_BUTTON -> primaryButtonFont();
            case TITLE -> titleFont();
            case HINT -> hintFont();
            case MONO -> monoFont();
            case MENU -> menuFont();
            case TITLE_BAR -> titleBarFont();
        };
        if (role == Role.PRIMARY_BUTTON && !ios
                && current != null && current.isBold()) {
            return font.deriveFont(Font.BOLD);
        }
        if ((role == Role.BODY || role == Role.UI) && current != null
                && current.isBold()) {
            return font.deriveFont(Font.BOLD);
        }
        return font;
    }

    private static Font compositeFont(String family, int style, float size) {
        Font font = buildCompositeFont(family, style, size);
        if (font.canDisplayUpTo(CJK_PROBE) >= 0
                && embeddedSans != null
                && !embeddedSans.getFamily().equalsIgnoreCase(family)) {
            return buildCompositeFont(embeddedSans.getFamily(), style, size);
        }
        return font;
    }

    private static Font buildCompositeFont(String family, int style, float size) {
        int baseSize = Math.max(1, Math.round(size));
        Font composite = FontUtils.getCompositeFont(family, style, baseSize);
        return Math.abs(composite.getSize2D() - size) < .01f
                ? composite : composite.deriveFont(size);
    }

    private static Font loadFirst(String... resources) {
        for (String resource : resources) {
            try (InputStream input = FontManager.class.getResourceAsStream(resource)) {
                if (input == null) {
                    continue;
                }
                Font font = Font.createFont(Font.TRUETYPE_FONT, input);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                return font;
            } catch (Exception ex) {
                System.err.println("无法加载内置字体 " + resource + ": " + ex.getMessage());
            }
        }
        return null;
    }

    private static String resolveFamily(String... candidates) {
        Set<String> available;
        try {
            available = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .getAvailableFontFamilyNames()));
        } catch (Throwable ignored) {
            return candidates[candidates.length - 1];
        }
        for (String candidate : candidates) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return candidates[candidates.length - 1];
    }
}
