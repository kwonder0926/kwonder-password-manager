package com.kwonder.theme;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;
import com.kwonder.ui.FontManager;
import com.kwonder.ui.ThemeRootPaneUI;
import com.kwonder.ui.ThemeVectorIcon;
import com.kwonder.ui.UIUtils;

import javax.swing.*;
import javax.swing.plaf.UIResource;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class ThemeManager {
    private static final Map<ThemeType, ThemePalette> PALETTES = new EnumMap<>(ThemeType.class);
    private static final Set<JPopupMenu> POPUP_MENUS =
            java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private static ThemeType currentTheme = ThemeType.WINDOWS_11;
    private static BufferedImage liquidBackdrop;
    private static int liquidBackdropWidth;
    private static int liquidBackdropHeight;

    static {
        PALETTES.put(ThemeType.APPLE_LIQUID_GLASS, new ThemePalette(
                new Color(240, 244, 248), new Color(255, 255, 255, 242),
                new Color(255, 255, 255, 242), new Color(15, 23, 42, 52),
                new Color(15, 23, 42), new Color(71, 85, 105),
                new Color(0, 122, 255), new Color(224, 238, 255),
                new Color(214, 232, 255), new Color(15, 23, 42),
                new Color(248, 250, 252), new Color(255, 255, 255, 150),
                new Color(15, 23, 42),
                new Color(180, 35, 24), new Color(255, 232, 230, 220),
                new Color(180, 35, 24),
                new Color(224, 234, 251), new Color(241, 229, 252),
                new Color(15, 23, 42),
                14, 16, 2, false, true, false));
        PALETTES.put(ThemeType.MACOS_SEQUOIA, new ThemePalette(
                new Color(236, 236, 238), Color.WHITE, new Color(228, 228, 232),
                new Color(190, 190, 196), new Color(29, 29, 31), new Color(102, 102, 108),
                new Color(0, 122, 255), new Color(204, 227, 255),
                new Color(0, 112, 243), Color.WHITE,
                new Color(243, 243, 246), Color.WHITE, new Color(29, 29, 31),
                new Color(255, 59, 48), new Color(255, 240, 239),
                new Color(215, 0, 21),
                new Color(236, 236, 239), new Color(218, 218, 222), new Color(29, 29, 31),
                9, 12, 3, true, false, false));
        PALETTES.put(ThemeType.WINDOWS_11, new ThemePalette(
                new Color(238, 242, 247), Color.WHITE, new Color(247, 249, 252),
                new Color(212, 219, 228), new Color(24, 28, 34), new Color(92, 102, 114),
                new Color(0, 95, 184), new Color(204, 228, 247),
                new Color(186, 218, 247), new Color(12, 25, 44),
                new Color(236, 242, 249), new Color(252, 253, 255), new Color(24, 28, 34),
                new Color(196, 43, 28), new Color(253, 231, 233),
                new Color(180, 35, 24),
                new Color(228, 236, 246), new Color(238, 242, 247), new Color(24, 28, 34),
                4, 8, 2, false, false, false));
        PALETTES.put(ThemeType.WINDOWS_XP, new ThemePalette(
                new Color(236, 233, 216), Color.WHITE, new Color(236, 233, 216),
                new Color(112, 111, 145), Color.BLACK, new Color(69, 69, 69),
                new Color(60, 157, 38), new Color(247, 243, 228),
                new Color(0, 84, 227), Color.WHITE,
                new Color(248, 179, 48), new Color(255, 253, 245), Color.BLACK,
                new Color(217, 67, 54), new Color(246, 213, 210), Color.WHITE,
                new Color(0, 84, 227), new Color(111, 169, 250), Color.WHITE,
                3, 6, 1, false, false, false));
        PALETTES.put(ThemeType.WINDOWS_2000, new ThemePalette(
                new Color(212, 208, 200), Color.WHITE, new Color(212, 208, 200),
                new Color(128, 128, 128), Color.BLACK, new Color(68, 68, 68),
                new Color(10, 36, 106), new Color(212, 208, 200),
                new Color(10, 36, 106), Color.WHITE,
                new Color(212, 208, 200), new Color(212, 208, 200), Color.BLACK,
                Color.BLACK, new Color(212, 208, 200), Color.BLACK,
                new Color(10, 36, 106), new Color(166, 202, 240), Color.WHITE,
                0, 0, 0, false, false, true));
        PALETTES.put(ThemeType.IOS, new ThemePalette(
                new Color(242, 242, 247), Color.WHITE, Color.WHITE,
                new Color(226, 226, 232), Color.BLACK, new Color(110, 110, 115),
                new Color(0, 122, 255), new Color(224, 238, 255),
                new Color(224, 238, 255), Color.BLACK,
                new Color(245, 245, 247), Color.WHITE, Color.BLACK,
                new Color(255, 59, 48), new Color(255, 235, 234),
                new Color(215, 0, 21),
                new Color(245, 245, 247), new Color(245, 245, 247), Color.BLACK,
                12, 14, 2, true, false, false));
        PALETTES.put(ThemeType.ANDROID_MATERIAL_3, new ThemePalette(
                new Color(254, 247, 255), Color.WHITE, new Color(254, 247, 255),
                new Color(203, 194, 214), new Color(29, 25, 43),
                new Color(73, 69, 79), new Color(103, 80, 164),
                new Color(232, 222, 248), new Color(232, 222, 248),
                new Color(29, 25, 43), new Color(243, 237, 247),
                new Color(232, 222, 248), new Color(29, 25, 43),
                new Color(65, 0, 2), new Color(255, 218, 214),
                new Color(65, 0, 2),
                new Color(254, 247, 255), new Color(254, 247, 255),
                new Color(29, 25, 43),
                999, 20, 2, false, false, false));
    }

    private ThemeManager() {
    }

    public static ThemePalette palette() {
        return PALETTES.get(currentTheme);
    }

    public static ThemeType currentTheme() {
        return currentTheme;
    }

    public static void apply(ThemeType themeType, Window... requestedWindows) {
        currentTheme = themeType;
        FontManager.applyTheme(themeType);
        UIUtils.refreshThemeFonts();
        ThemePalette palette = palette();
        liquidBackdrop = null;
        FlatLaf lookAndFeel = createLookAndFeel(themeType);
        try {
            FlatLaf.setUseNativeWindowDecorations(true);
            UIManager.setLookAndFeel(lookAndFeel);
            applyUiDefaults(themeType, palette);
            UIUtils.refreshThemeColors();
            UIUtils.installGlobalFontDefaults();

            Set<Window> windows = java.util.Collections.newSetFromMap(new WeakHashMap<>());
            windows.addAll(java.util.Arrays.asList(requestedWindows));
            windows.addAll(java.util.Arrays.asList(Window.getWindows()));
            for (Window window : windows) {
                if (window == null) {
                    continue;
                }
                configureWindow(window);
                SwingUtilities.updateComponentTreeUI(window);
                configureWindow(window);
                UIUtils.setApplicationIcon(window);
                UIUtils.refreshThemeTree(window);
                window.invalidate();
                window.validate();
                window.repaint();
            }
            for (JPopupMenu popupMenu : POPUP_MENUS) {
                SwingUtilities.updateComponentTreeUI(popupMenu);
                UIUtils.refreshThemeTree(popupMenu);
                popupMenu.repaint();
            }
        } catch (Exception e) {
            throw new IllegalStateException("无法切换主题", e);
        }
    }

    public static void registerThemeAwarePopup(JPopupMenu popupMenu) {
        if (popupMenu != null) {
            POPUP_MENUS.add(popupMenu);
        }
    }

    private static FlatLaf createLookAndFeel(ThemeType themeType) {
        return switch (themeType) {
            case APPLE_LIQUID_GLASS, MACOS_SEQUOIA, IOS -> new FlatMacLightLaf();
            case WINDOWS_11, WINDOWS_XP, WINDOWS_2000, ANDROID_MATERIAL_3 ->
                    new FlatLightLaf();
        };
    }

    private static void configureWindow(Window window) {
        if (!(window instanceof RootPaneContainer rootPaneContainer)) {
            return;
        }
        JRootPane rootPane = rootPaneContainer.getRootPane();
        ThemePalette palette = palette();
        rootPane.putClientProperty(FlatClientProperties.USE_WINDOW_DECORATIONS, true);
        rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND,
                palette.titleBarStart());
        rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_FOREGROUND,
                palette.titleBarForeground());
        rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICON, true);
        rootPane.putClientProperty(FlatClientProperties.MENU_BAR_EMBEDDED, false);
    }

    private static void applyUiDefaults(ThemeType themeType, ThemePalette palette) {
        UIManager.put("defaultFont", UIUtils.UNIFIED_FONT);
        UIManager.put("RootPaneUI", ThemeRootPaneUI.class.getName());
        UIManager.put("Component.arc", palette.arc());
        UIManager.put("Component.focusWidth", palette.focusWidth());
        UIManager.put("Component.focusColor", new Color(
                palette.accent().getRed(), palette.accent().getGreen(),
                palette.accent().getBlue(), themeType == ThemeType.MACOS_SEQUOIA ? 70 : 110));
        UIManager.put("Component.borderColor", palette.border());
        UIManager.put("Component.focusedBorderColor", palette.accent());
        UIManager.put("Component.disabledBorderColor", palette.border());
        UIManager.put("TextComponent.arc", palette.arc());
        Color inputSelection = themeType == ThemeType.WINDOWS_2000
                ? palette.selection() : palette.accentSoft();
        Color inputSelectionForeground = themeType == ThemeType.WINDOWS_2000
                ? palette.selectionForeground() : palette.text();
        UIManager.put("TextComponent.selectionBackground", inputSelection);
        UIManager.put("TextComponent.selectionForeground", inputSelectionForeground);
        UIManager.put("TextField.background", inputBackground(themeType, palette));
        UIManager.put("FormattedTextField.background", inputBackground(themeType, palette));
        UIManager.put("PasswordField.background", inputBackground(themeType, palette));
        UIManager.put("TextField.foreground", palette.text());
        UIManager.put("FormattedTextField.foreground", palette.text());
        UIManager.put("PasswordField.foreground", palette.text());
        UIManager.put("TextField.placeholderForeground", palette.mutedText());
        UIManager.put("FormattedTextField.placeholderForeground", palette.mutedText());
        UIManager.put("PasswordField.placeholderForeground", palette.mutedText());
        UIManager.put("TextField.caretForeground", palette.accent());
        UIManager.put("FormattedTextField.caretForeground", palette.accent());
        UIManager.put("PasswordField.caretForeground", palette.accent());
        UIManager.put("TextArea.background", palette.surface());
        UIManager.put("TextArea.foreground", palette.text());
        UIManager.put("TextArea.caretForeground", palette.accent());
        UIManager.put("TextArea.selectionBackground", inputSelection);
        UIManager.put("TextArea.selectionForeground", inputSelectionForeground);
        UIManager.put("TextField.showClearButton", false);
        UIManager.put("PasswordField.showRevealButton", false);

        UIManager.put("Button.arc", palette.arc());
        UIManager.put("Button.background", palette.secondaryButton());
        UIManager.put("Button.foreground", palette.secondaryButtonText());
        UIManager.put("Button.borderColor", palette.border());
        UIManager.put("Button.focusedBorderColor", palette.accent());
        UIManager.put("Button.hoverBackground", palette.hover());
        UIManager.put("Button.pressedBackground", palette.accentSoft());
        UIManager.put("Button.disabledBackground", palette.background());
        UIManager.put("Button.disabledText", palette.mutedText());
        UIManager.put("CheckBox.arc", Math.min(palette.arc(), 8));
        UIManager.put("RadioButton.arc", Math.min(palette.arc(), 8));

        UIManager.put("Table.background", palette.surface());
        UIManager.put("Table.foreground", palette.text());
        UIManager.put("Table.gridColor", tableGridColor(themeType, palette));
        UIManager.put("Table.selectionBackground", palette.selection());
        UIManager.put("Table.selectionForeground", palette.selectionForeground());
        UIManager.put("Table.selectionInactiveBackground",
                switch (themeType) {
                    case WINDOWS_2000 -> palette.selection();
                    case MACOS_SEQUOIA -> new Color(178, 210, 252);
                    case WINDOWS_11 -> new Color(196, 224, 249);
                    default -> palette.accentSoft();
                });
        UIManager.put("Table.selectionInactiveForeground",
                switch (themeType) {
                    case WINDOWS_2000 -> palette.selectionForeground();
                    case MACOS_SEQUOIA -> new Color(12, 28, 52);
                    case WINDOWS_11 -> new Color(12, 25, 44);
                    default -> palette.text();
                });
        UIManager.put("Table.alternateRowColor",
                palette.zebraStriping() ? palette.hover() : null);
        UIManager.put("Table.showVerticalLines", isClassicTheme(themeType));
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.rowHeight", themeRowHeight());
        UIManager.put("TableHeader.height", themeHeaderHeight());
        UIManager.put("TableHeader.background", palette.toolbar());
        UIManager.put("TableHeader.foreground", palette.text());
        UIManager.put("TableHeader.separatorColor", palette.border());

        UIManager.put("ScrollBar.width", themeType == ThemeType.WINDOWS_2000 ? 16 : 11);
        UIManager.put("ScrollBar.thumb", palette.mutedText());
        UIManager.put("ScrollBar.track", palette.background());
        UIManager.put("ScrollBar.hoverThumbColor", palette.accent());
        UIManager.put("ScrollBar.pressedThumbColor", palette.accent());
        UIManager.put("ScrollBar.thumbArc", themeType == ThemeType.WINDOWS_2000
                ? 0 : themeType == ThemeType.WINDOWS_XP ? 3 : 999);
        UIManager.put("ScrollBar.trackArc", themeType == ThemeType.WINDOWS_2000 ? 0 : 999);
        UIManager.put("ScrollBar.showButtons",
                themeType == ThemeType.WINDOWS_2000 || themeType == ThemeType.WINDOWS_XP);
        UIManager.put("ScrollBar.squareButtons", themeType == ThemeType.WINDOWS_2000);

        UIManager.put("Panel.background", palette.background());
        UIManager.put("Label.foreground", palette.text());
        UIManager.put("Label.disabledForeground", palette.mutedText());
        UIManager.put("CheckBox.foreground", palette.text());
        UIManager.put("CheckBox.disabledText", palette.mutedText());
        UIManager.put("RadioButton.foreground", palette.text());
        UIManager.put("RadioButton.disabledText", palette.mutedText());
        UIManager.put("ToggleButton.foreground", palette.text());
        UIManager.put("ToggleButton.disabledText", palette.mutedText());
        UIManager.put("OptionPane.background",
                themeType == ThemeType.WINDOWS_2000
                        ? palette.background() : palette.surface());
        UIManager.put("OptionPane.messageForeground", palette.text());
        UIManager.put("ToolTip.background", themeType == ThemeType.WINDOWS_2000
                ? new Color(255, 255, 225) : palette.surface());
        UIManager.put("ToolTip.foreground", palette.text());
        UIManager.put("ToolTip.borderColor", palette.border());
        UIManager.put("Spinner.background", palette.surface());
        UIManager.put("Spinner.foreground", palette.text());
        UIManager.put("ComboBox.background", palette.surface());
        UIManager.put("ComboBox.foreground", palette.text());
        UIManager.put("ComboBox.selectionBackground", palette.selection());
        UIManager.put("ComboBox.selectionForeground", palette.selectionForeground());
        UIManager.put("List.background", palette.surface());
        UIManager.put("List.foreground", palette.text());
        UIManager.put("List.selectionBackground", palette.selection());
        UIManager.put("List.selectionForeground", palette.selectionForeground());

        Color menuBackground = themeType == ThemeType.WINDOWS_2000
                ? palette.background() : palette.surface();
        int popupRadius = themeType == ThemeType.WINDOWS_2000
                ? 0 : Math.min(palette.arc(), 14);
        UIManager.put("PopupMenu.border", new ThemeMenuBorder());
        UIManager.put("PopupMenu.background", menuBackground);
        UIManager.put("PopupMenu.borderColor", palette.border());
        UIManager.put("Popup.borderCornerRadius", popupRadius);
        UIManager.put("PopupMenu.borderCornerRadius", popupRadius);
        UIManager.put("Popup.dropShadowPainted",
                themeType != ThemeType.WINDOWS_2000 && themeType != ThemeType.WINDOWS_XP);
        UIManager.put("PopupMenu.borderInsets", themeType == ThemeType.WINDOWS_2000
                ? new Insets(2, 2, 2, 2) : new Insets(4, 1, 4, 1));
        UIManager.put("Menu.background", menuBackground);
        UIManager.put("Menu.foreground", palette.text());
        UIManager.put("Menu.selectionBackground", palette.selection());
        UIManager.put("Menu.selectionForeground", palette.selectionForeground());
        UIManager.put("Menu.disabledForeground", palette.mutedText());
        UIManager.put("MenuItem.background", menuBackground);
        UIManager.put("MenuItem.foreground", palette.text());
        UIManager.put("MenuItem.selectionBackground", palette.selection());
        UIManager.put("MenuItem.selectionForeground", palette.selectionForeground());
        UIManager.put("MenuItem.acceleratorForeground", palette.mutedText());
        UIManager.put("MenuItem.acceleratorSelectionForeground",
                palette.selectionForeground());
        UIManager.put("MenuItem.disabledForeground", palette.mutedText());
        UIManager.put("MenuItem.selectionType", "default");
        UIManager.put("RadioButtonMenuItem.background", menuBackground);
        UIManager.put("RadioButtonMenuItem.foreground", palette.text());
        UIManager.put("RadioButtonMenuItem.selectionBackground", palette.selection());
        UIManager.put("RadioButtonMenuItem.selectionForeground",
                palette.selectionForeground());
        UIManager.put("RadioButtonMenuItem.icon.checkmarkColor", palette.text());
        UIManager.put("RadioButtonMenuItem.checkIcon",
                new ThemeVectorIcon(ThemeVectorIcon.Kind.CHECK, 14,
                        "RadioButtonMenuItem.icon.checkmarkColor"));
        UIManager.put("Menu.arrowIcon", new ThemeVectorIcon(
                ThemeVectorIcon.Kind.CHEVRON, 12, "MenuItem.foreground"));
        UIManager.put("PopupMenuSeparator.foreground", palette.border());

        UIManager.put("TitlePane.useWindowDecorations", true);
        UIManager.put("TitlePane.background", palette.titleBarStart());
        UIManager.put("TitlePane.inactiveBackground", palette.titleBarEnd());
        UIManager.put("TitlePane.foreground", palette.titleBarForeground());
        UIManager.put("TitlePane.inactiveForeground", palette.titleBarForeground());
        UIManager.put("TitlePane.unifiedBackground", false);
        UIManager.put("TitlePane.borderColor", palette.border());
        UIManager.put("TitlePane.centerTitle", themeType == ThemeType.MACOS_SEQUOIA);
        UIManager.put("TitlePane.showIcon", true);
        UIManager.put("TitlePane.closeHoverBackground", palette.danger());
        UIManager.put("TitlePane.closeHoverForeground", Color.WHITE);
        UIManager.put("TitlePane.closePressedBackground", palette.danger().darker());
        UIManager.put("TitlePane.closePressedForeground", Color.WHITE);
        UIManager.put("TitlePane.font", FontManager.titleBarFont());
        wrapThemeColors();
    }

    private static void wrapThemeColors() {
        String[] keys = {
                "Component.focusColor", "Component.borderColor",
                "Component.focusedBorderColor", "Component.disabledBorderColor",
                "TextComponent.selectionBackground", "TextComponent.selectionForeground",
                "TextField.background", "FormattedTextField.background",
                "PasswordField.background", "TextField.foreground",
                "FormattedTextField.foreground", "PasswordField.foreground",
                "TextField.placeholderForeground", "FormattedTextField.placeholderForeground",
                "PasswordField.placeholderForeground", "TextField.caretForeground",
                "FormattedTextField.caretForeground", "PasswordField.caretForeground",
                "TextArea.background", "TextArea.foreground", "TextArea.caretForeground",
                "TextArea.selectionBackground", "TextArea.selectionForeground",
                "Button.background", "Button.foreground", "Button.borderColor",
                "Button.focusedBorderColor", "Button.hoverBackground",
                "Button.pressedBackground", "Button.disabledBackground",
                "Button.disabledText",
                "Table.background", "Table.foreground", "Table.gridColor",
                "Table.selectionBackground", "Table.selectionForeground",
                "Table.selectionInactiveBackground", "Table.selectionInactiveForeground",
                "Table.alternateRowColor", "TableHeader.background",
                "TableHeader.foreground", "TableHeader.separatorColor",
                "ScrollBar.thumb", "ScrollBar.track", "ScrollBar.hoverThumbColor",
                "ScrollBar.pressedThumbColor", "Panel.background",
                "Label.foreground", "Label.disabledForeground",
                "CheckBox.foreground", "CheckBox.disabledText",
                "RadioButton.foreground", "RadioButton.disabledText",
                "ToggleButton.foreground", "ToggleButton.disabledText",
                "OptionPane.background", "OptionPane.messageForeground",
                "ToolTip.background", "ToolTip.foreground", "ToolTip.borderColor",
                "Spinner.background", "Spinner.foreground",
                "ComboBox.background", "ComboBox.foreground",
                "ComboBox.selectionBackground", "ComboBox.selectionForeground",
                "List.background", "List.foreground", "List.selectionBackground",
                "List.selectionForeground", "PopupMenu.background",
                "PopupMenu.borderColor", "Menu.background", "Menu.foreground",
                "Menu.selectionBackground", "Menu.selectionForeground",
                "Menu.disabledForeground", "MenuItem.background", "MenuItem.foreground",
                "MenuItem.selectionBackground", "MenuItem.selectionForeground",
                "MenuItem.acceleratorForeground", "MenuItem.acceleratorSelectionForeground",
                "MenuItem.disabledForeground", "RadioButtonMenuItem.background",
                "RadioButtonMenuItem.foreground", "RadioButtonMenuItem.selectionBackground",
                "RadioButtonMenuItem.selectionForeground",
                "RadioButtonMenuItem.icon.checkmarkColor", "PopupMenuSeparator.foreground",
                "TitlePane.background", "TitlePane.inactiveBackground",
                "TitlePane.foreground", "TitlePane.inactiveForeground",
                "TitlePane.borderColor", "TitlePane.closeHoverBackground",
                "TitlePane.closeHoverForeground", "TitlePane.closePressedBackground",
                "TitlePane.closePressedForeground"
        };
        for (String key : keys) {
            Object value = UIManager.get(key);
            if (value instanceof Color color && !(color instanceof UIResource)) {
                UIManager.put(key, new ThemeColor(color));
            }
        }
    }

    private static Color inputBackground(ThemeType themeType, ThemePalette palette) {
        if (themeType == ThemeType.APPLE_LIQUID_GLASS) {
            return new Color(255, 255, 255, 242);
        }
        return palette.surface();
    }

    public static ThemeButtonStyle buttonStyle(String role) {
        ThemePalette palette = palette();
        String normalizedRole = role == null ? "standard" : role;
        return switch (currentTheme) {
            case WINDOWS_2000 -> new ThemeButtonStyle(
                    palette.secondaryButton(), palette.secondaryButtonText(),
                    new Color(128, 128, 128), palette.secondaryButton(),
                    new Color(128, 128, 128), 0, ThemeButtonStyle.Treatment.CLASSIC_BEVEL);
            case WINDOWS_XP -> xpButtonStyle(normalizedRole, palette);
            case WINDOWS_11 -> windows11ButtonStyle(normalizedRole, palette);
            case MACOS_SEQUOIA -> macButtonStyle(normalizedRole, palette);
            case APPLE_LIQUID_GLASS -> glassButtonStyle(normalizedRole, palette);
            case IOS -> iosButtonStyle(normalizedRole, palette);
            case ANDROID_MATERIAL_3 -> materialButtonStyle(normalizedRole, palette);
        };
    }

    private static ThemeButtonStyle xpButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    new Color(60, 157, 38), Color.WHITE, new Color(43, 110, 27),
                    new Color(73, 173, 49), new Color(40, 90, 22), 3,
                    ThemeButtonStyle.Treatment.XP_GRADIENT);
            case "danger" -> new ThemeButtonStyle(
                    palette.danger(), palette.dangerForeground(), new Color(165, 42, 33),
                    new Color(229, 91, 80), new Color(145, 35, 28), 3,
                    ThemeButtonStyle.Treatment.XP_GRADIENT);
            default -> new ThemeButtonStyle(
                    palette.secondaryButton(), palette.secondaryButtonText(), palette.border(),
                    new Color(255, 250, 235), palette.hover(), 3,
                    ThemeButtonStyle.Treatment.XP_GRADIENT);
        };
    }

    private static ThemeButtonStyle windows11ButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    palette.accent(), Color.WHITE, new Color(0, 82, 160),
                    new Color(16, 108, 194), new Color(0, 69, 138), 4,
                    ThemeButtonStyle.Treatment.FLAT);
            case "danger" -> new ThemeButtonStyle(
                    palette.dangerSoft(), palette.dangerForeground(), new Color(240, 191, 196),
                    new Color(251, 213, 216), new Color(224, 152, 158), 4,
                    ThemeButtonStyle.Treatment.FLAT);
            default -> new ThemeButtonStyle(
                    palette.secondaryButton(), palette.secondaryButtonText(), new Color(206, 214, 224),
                    palette.hover(), new Color(172, 184, 199), 4,
                    ThemeButtonStyle.Treatment.FLAT);
        };
    }

    private static ThemeButtonStyle macButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    palette.accent(), Color.WHITE, new Color(0, 98, 204),
                    new Color(0, 107, 224), new Color(0, 86, 184), 9,
                    ThemeButtonStyle.Treatment.FLAT);
            case "danger" -> new ThemeButtonStyle(
                    Color.WHITE, palette.dangerForeground(), new Color(243, 181, 177),
                    new Color(255, 245, 244), new Color(235, 132, 127), 9,
                    ThemeButtonStyle.Treatment.FLAT);
            default -> new ThemeButtonStyle(
                    Color.WHITE, palette.secondaryButtonText(), new Color(190, 190, 198),
                    new Color(246, 246, 249), new Color(166, 166, 176), 9,
                    ThemeButtonStyle.Treatment.FLAT);
        };
    }

    private static ThemeButtonStyle glassButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    new Color(0, 122, 255, 220), Color.WHITE,
                    new Color(255, 255, 255, 210), new Color(0, 105, 225, 235),
                    new Color(255, 255, 255, 220), 999,
                    ThemeButtonStyle.Treatment.GLASS);
            case "danger" -> new ThemeButtonStyle(
                    new Color(255, 235, 233, 175), palette.dangerForeground(),
                    new Color(255, 255, 255, 225), new Color(255, 222, 219, 205),
                    new Color(255, 255, 255, 230), 999,
                    ThemeButtonStyle.Treatment.GLASS);
            default -> new ThemeButtonStyle(
                    new Color(255, 255, 255, 158), palette.secondaryButtonText(),
                    new Color(255, 255, 255, 242), new Color(255, 255, 255, 205),
                    new Color(255, 255, 255, 235), 999,
                    ThemeButtonStyle.Treatment.GLASS);
        };
    }

    private static ThemeButtonStyle iosButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    palette.accent(), Color.WHITE, palette.accent(),
                    new Color(0, 112, 235), new Color(0, 100, 210), 999,
                    ThemeButtonStyle.Treatment.FLAT);
            case "danger" -> new ThemeButtonStyle(
                    palette.dangerSoft(), palette.dangerForeground(), palette.dangerSoft(),
                    new Color(255, 220, 218), palette.dangerSoft(), 999,
                    ThemeButtonStyle.Treatment.FLAT);
            default -> new ThemeButtonStyle(
                    Color.WHITE, palette.accent(), new Color(226, 226, 232),
                    new Color(245, 248, 255), new Color(207, 220, 255), 999,
                    ThemeButtonStyle.Treatment.FLAT);
        };
    }

    private static ThemeButtonStyle materialButtonStyle(String role, ThemePalette palette) {
        return switch (role) {
            case "primary" -> new ThemeButtonStyle(
                    palette.accent(), Color.WHITE, palette.accent(),
                    new Color(81, 62, 134), palette.accent(), 999,
                    ThemeButtonStyle.Treatment.FLAT);
            case "danger" -> new ThemeButtonStyle(
                    palette.dangerSoft(), palette.dangerForeground(), palette.dangerSoft(),
                    new Color(255, 202, 196), palette.dangerSoft(), 999,
                    ThemeButtonStyle.Treatment.FLAT);
            default -> new ThemeButtonStyle(
                    palette.secondaryButton(), palette.secondaryButtonText(),
                    palette.secondaryButton(), new Color(218, 203, 232),
                    palette.secondaryButton(), 999, ThemeButtonStyle.Treatment.FLAT);
        };
    }

    public static int themeRowHeight() {
        return switch (currentTheme) {
            case WINDOWS_2000 -> 32;
            case WINDOWS_XP -> 36;
            case MACOS_SEQUOIA -> 34;
            case WINDOWS_11 -> 40;
            default -> 38;
        };
    }

    public static int themeHeaderHeight() {
        return switch (currentTheme) {
            case WINDOWS_2000 -> 30;
            case WINDOWS_XP -> 36;
            case MACOS_SEQUOIA -> 34;
            case WINDOWS_11 -> 40;
            default -> 40;
        };
    }

    public static boolean isClassicTheme() {
        return isClassicTheme(currentTheme);
    }

    public static boolean isModernTheme() {
        return !isClassicTheme();
    }

    public static boolean isClassicTheme(ThemeType themeType) {
        return themeType == ThemeType.WINDOWS_2000
                || themeType == ThemeType.WINDOWS_XP;
    }

    public static boolean isModernTheme(ThemeType themeType) {
        return !isClassicTheme(themeType);
    }

    public static void configureTable(JTable table) {
        if (table == null) {
            return;
        }
        boolean classic = isClassicTheme();
        table.setRowHeight(themeRowHeight());
        table.setShowGrid(classic);
        table.setShowVerticalLines(classic);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(classic
                ? new Dimension(1, 1) : new Dimension(0, 1));
        Color grid = UIManager.getColor("Table.gridColor");
        if (grid != null) {
            table.setGridColor(grid);
        }
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setPreferredSize(new Dimension(0, themeHeaderHeight()));
        }
        table.repaint();
    }

    private static Color tableGridColor(ThemeType themeType, ThemePalette palette) {
        return isModernTheme(themeType)
                ? mix(palette.border(), palette.surface(), .58f)
                : palette.border();
    }

    private static Color mix(Color first, Color second, float amount) {
        float clamped = Math.max(0f, Math.min(1f, amount));
        return new Color(
                Math.round(first.getRed() + (second.getRed() - first.getRed()) * clamped),
                Math.round(first.getGreen() + (second.getGreen() - first.getGreen()) * clamped),
                Math.round(first.getBlue() + (second.getBlue() - first.getBlue()) * clamped),
                Math.round(first.getAlpha() + (second.getAlpha() - first.getAlpha()) * clamped));
    }

    public static boolean usesLiquidBackground() {
        return currentTheme == ThemeType.APPLE_LIQUID_GLASS;
    }

    public static BufferedImage liquidBackdrop(int width, int height) {
        int safeWidth = Math.max(1, width);
        int safeHeight = Math.max(1, height);
        if (liquidBackdrop != null && liquidBackdropWidth == safeWidth
                && liquidBackdropHeight == safeHeight) {
            return liquidBackdrop;
        }
        BufferedImage source = new BufferedImage(safeWidth, safeHeight,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = source.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(240, 244, 248));
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.setPaint(new RadialGradientPaint(
                    new Point((int) (safeWidth * .16), (int) (safeHeight * .10)),
                    Math.max(safeWidth, safeHeight) * .58f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(56, 189, 248, 71), new Color(56, 189, 248, 0)}));
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.setPaint(new RadialGradientPaint(
                    new Point((int) (safeWidth * .84), (int) (safeHeight * .78)),
                    Math.max(safeWidth, safeHeight) * .56f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(167, 139, 250, 64), new Color(167, 139, 250, 0)}));
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.setPaint(new RadialGradientPaint(
                    new Point((int) (safeWidth * .66), (int) (safeHeight * .16)),
                    Math.max(safeWidth, safeHeight) * .46f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(52, 211, 153, 51), new Color(52, 211, 153, 0)}));
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.setPaint(new RadialGradientPaint(
                    new Point((int) (safeWidth * .92), (int) (safeHeight * .34)),
                    Math.max(safeWidth, safeHeight) * .34f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(56, 189, 248, 38), new Color(56, 189, 248, 0)}));
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.setPaint(new RadialGradientPaint(
                    new Point((int) (safeWidth * .22), (int) (safeHeight * .86)),
                    Math.max(safeWidth, safeHeight) * .38f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(52, 211, 153, 31), new Color(52, 211, 153, 0)}));
            g.fillRect(0, 0, safeWidth, safeHeight);
        } finally {
            g.dispose();
        }
        liquidBackdrop = gaussianBlur(source, 18);
        liquidBackdropWidth = safeWidth;
        liquidBackdropHeight = safeHeight;
        return liquidBackdrop;
    }

    public static BufferedImage gaussianBlur(BufferedImage source, int radius) {
        if (radius <= 0) {
            return source;
        }
        int size = radius * 2 + 1;
        float[] kernelData = new float[size];
        float sigma = Math.max(.5f, radius / 2f);
        float total = 0f;
        for (int i = -radius; i <= radius; i++) {
            float weight = (float) Math.exp(-(i * i) / (2f * sigma * sigma));
            kernelData[i + radius] = weight;
            total += weight;
        }
        for (int i = 0; i < kernelData.length; i++) {
            kernelData[i] /= total;
        }
        BufferedImage horizontal = new BufferedImage(source.getWidth(), source.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        new ConvolveOp(new Kernel(size, 1, kernelData),
                ConvolveOp.EDGE_NO_OP, null).filter(source, horizontal);
        BufferedImage blurred = new BufferedImage(source.getWidth(), source.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        new ConvolveOp(new Kernel(1, size, kernelData),
                ConvolveOp.EDGE_NO_OP, null).filter(horizontal, blurred);
        return blurred;
    }

    private static final class ThemeColor extends Color implements UIResource {
        private ThemeColor(Color color) {
            super(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
        }
    }
}
