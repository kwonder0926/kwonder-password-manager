package com.kwonder.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.kwonder.theme.DialogScrim;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemePalette;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.JTextComponent;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

public final class UIUtils {
    public static final String TEXT_ROLE_PROPERTY = "themeTextRole";
    public static final String FIELD_ROLE_PROPERTY = "themeFieldRole";
    private static final String PASSWORD_CLIPBOARD_SUPPORT_PROPERTY =
            "kwonderPasswordClipboardSupport";
    private static final String UNDO_MANAGER_PROPERTY = "kwonderUndoManager";

    public static Color PRIMARY_COLOR = new Color(0, 103, 192);
    public static Color SECONDARY_COLOR = new Color(243, 243, 243);
    public static Color BACKGROUND_COLOR = new Color(243, 243, 243);
    public static Color SURFACE_COLOR = Color.WHITE;
    public static Color BORDER_COLOR = new Color(229, 229, 229);
    public static Color TEXT_COLOR = Color.BLACK;
    public static Color MUTED_TEXT_COLOR = new Color(76, 76, 76);
    public static Color WARNING_COLOR = new Color(174, 116, 22);
    public static Color SUCCESS_COLOR = new Color(49, 145, 91);
    public static Color SUCCESS_TEXT_COLOR = SUCCESS_COLOR;
    public static Color DANGER_COLOR = new Color(196, 43, 28);
    public static Color ACCENT_SOFT_COLOR = new Color(222, 235, 248);
    public static Color HAIRLINE_COLOR = new Color(218, 220, 224);
    public static Color TABLE_SELECTION_COLOR = new Color(222, 235, 248);

    public static Font UNIFIED_FONT = FontManager.bodyFont();
    private static Font MENU_FONT = FontManager.menuFont();
    public static Font LABEL_FONT = FontManager.bodyFont();
    public static Font TITLE_FONT = FontManager.titleFont();
    public static Font HINT_FONT = FontManager.hintFont();
    public static Font TABLE_HEADER_FONT = FontManager.tableHeaderFont();
    public static Font LARGE_BUTTON_FONT = FontManager.largeButtonFont();

    public enum TextRole {
        TEXT,
        MUTED,
        ACCENT,
        SUCCESS,
        WARNING,
        DANGER
    }

    public enum FieldRole {
        NORMAL,
        PLACEHOLDER,
        WARNING
    }

    private UIUtils() {
    }

    public static void installLookAndFeel() {
        ThemeManager.apply(ThemeManager.currentTheme());
    }

    public static void installGlobalFontDefaults() {
        String[] keys = {
                "OptionPane.font", "OptionPane.messageFont", "TextField.font",
                "FormattedTextField.font", "PasswordField.font", "TextArea.font",
                "TextPane.font", "EditorPane.font", "CheckBox.font",
                "RadioButton.font", "ToggleButton.font", "Label.font", "Button.font",
                "ComboBox.font", "List.font", "Table.font", "TableHeader.font",
                "Tree.font", "ToolTip.font", "TitledBorder.font", "Spinner.font",
                "Slider.font", "Menu.font", "MenuItem.font",
                "RadioButtonMenuItem.font", "CheckBoxMenuItem.font",
                "PopupMenu.font", "TitlePane.font"
        };
        for (String key : keys) {
            UIManager.put(key, UNIFIED_FONT);
        }
        UIManager.put("defaultFont", UNIFIED_FONT);
        UIManager.put("Table.font", FontManager.bodyFont());
        UIManager.put("TableHeader.font", FontManager.tableHeaderFont());
        UIManager.put("Button.font", FontManager.uiFont());
        UIManager.put("TitlePane.font", FontManager.titleBarFont());
        UIManager.put("Menu.font", MENU_FONT);
        UIManager.put("MenuItem.font", MENU_FONT);
        UIManager.put("RadioButtonMenuItem.font", MENU_FONT);
        UIManager.put("CheckBoxMenuItem.font", MENU_FONT);
        UIManager.put("PopupMenu.font", MENU_FONT);
        UIManager.put("OptionPane.informationIcon", createBrandIcon(32));
        UIManager.put("OptionPane.warningIcon", createBrandIcon(32));
        UIManager.put("OptionPane.questionIcon", createBrandIcon(32));
        UIManager.put("OptionPane.errorIcon", createBrandIcon(32));
    }

    public static void refreshThemeFonts() {
        UNIFIED_FONT = FontManager.bodyFont();
        MENU_FONT = FontManager.menuFont();
        LABEL_FONT = FontManager.bodyFont();
        TITLE_FONT = FontManager.titleFont();
        HINT_FONT = FontManager.hintFont();
        TABLE_HEADER_FONT = FontManager.tableHeaderFont();
        LARGE_BUTTON_FONT = FontManager.largeButtonFont();
    }

    public static void refreshThemeColors() {
        ThemePalette palette = ThemeManager.palette();
        PRIMARY_COLOR = palette.accent();
        SECONDARY_COLOR = palette.secondaryButton();
        BACKGROUND_COLOR = palette.background();
        SURFACE_COLOR = palette.surface();
        BORDER_COLOR = palette.border();
        TEXT_COLOR = palette.text();
        MUTED_TEXT_COLOR = palette.mutedText();
        ACCENT_SOFT_COLOR = palette.accentSoft();
        HAIRLINE_COLOR = palette.border();
        TABLE_SELECTION_COLOR = palette.selection();
        DANGER_COLOR = palette.danger();
        SUCCESS_TEXT_COLOR = successColor();
        WARNING_COLOR = warningColor();
    }

    public static void refreshThemeTree(Component root) {
        if (root == null) {
            return;
        }
        FontManager.refreshComponentTree(root);
        refreshThemeNode(root);
    }

    private static void refreshThemeNode(Component component) {
        if (component instanceof JLabel label) {
            Object role = label.getClientProperty(TEXT_ROLE_PROPERTY);
            if (role instanceof TextRole textRole) {
                label.setForeground(textColor(textRole));
            }
        }
        if (component instanceof JComponent jComponent) {
            Object role = jComponent.getClientProperty(FIELD_ROLE_PROPERTY);
            if (role instanceof FieldRole fieldRole && jComponent instanceof JTextComponent) {
                refreshField(jComponent, fieldRole);
            }
        }
        if (component instanceof JTable table) {
            ThemeManager.configureTable(table);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                refreshThemeNode(child);
            }
        }
    }

    public static Color textColor(TextRole role) {
        ThemePalette palette = ThemeManager.palette();
        return switch (role) {
            case MUTED -> palette.mutedText();
            case ACCENT -> palette.accent();
            case SUCCESS -> successColor();
            case WARNING -> warningColor();
            case DANGER -> palette.danger();
            case TEXT -> palette.text();
        };
    }

    public static void applyTextRole(Component component, TextRole role) {
        if (component instanceof JComponent jComponent) {
            jComponent.putClientProperty(TEXT_ROLE_PROPERTY, role);
        }
        if (component instanceof JLabel label) {
            label.setForeground(textColor(role));
        }
    }

    public static JLabel createLabel(String text, TextRole role) {
        JLabel label = new JLabel(text);
        FontManager.applyFont(label, FontManager.Role.BODY);
        applyTextRole(label, role);
        return label;
    }

    public static void styleFormLabel(JLabel label) {
        FontManager.applyFont(label, FontManager.Role.BODY);
        applyTextRole(label, TextRole.TEXT);
    }

    public static void styleTitleLabel(JLabel label) {
        FontManager.applyFont(label, FontManager.Role.TITLE);
        applyTextRole(label, TextRole.TEXT);
    }

    public static Color sortHeaderForeground(boolean active) {
        ThemePalette palette = ThemeManager.palette();
        if (!active) {
            return palette.mutedText();
        }
        return ThemeManager.currentTheme() == ThemeType.WINDOWS_2000
                ? palette.selectionForeground() : palette.accent();
    }

    public static Color sortHeaderBackground(boolean active) {
        ThemePalette palette = ThemeManager.palette();
        if (!active) {
            return palette.toolbar();
        }
        return ThemeManager.currentTheme() == ThemeType.WINDOWS_2000
                ? palette.selection() : palette.accentSoft();
    }

    private static Color successColor() {
        return switch (ThemeManager.currentTheme()) {
            case WINDOWS_2000 -> new Color(0, 128, 0);
            case WINDOWS_XP -> new Color(46, 125, 50);
            case MACOS_SEQUOIA, IOS -> new Color(52, 199, 89);
            case APPLE_LIQUID_GLASS -> new Color(21, 145, 92);
            case ANDROID_MATERIAL_3 -> new Color(0, 108, 58);
            default -> new Color(15, 123, 15);
        };
    }

    private static Color warningColor() {
        return switch (ThemeManager.currentTheme()) {
            case WINDOWS_2000 -> new Color(128, 96, 0);
            case WINDOWS_XP -> new Color(157, 91, 0);
            case MACOS_SEQUOIA, IOS -> new Color(255, 149, 0);
            default -> new Color(150, 94, 10);
        };
    }

    public static Icon createBrandIcon(int size) {
        return AppIconFactory.createIcon(size);
    }

    public static JLabel createBrandMark(int size) {
        JLabel mark = new JLabel(createBrandIcon(size));
        mark.getAccessibleContext().setAccessibleName("可豌豆密码库图标");
        mark.setToolTipText("可豌豆密码库");
        return mark;
    }

    public static JPanel createPanel(LayoutManager layout) {
        return new ThemeSurfacePanel(layout, ThemeSurfacePanel.Role.TRANSPARENT);
    }

    public static JPanel createCanvasPanel(LayoutManager layout) {
        return new ThemeSurfacePanel(layout, ThemeSurfacePanel.Role.CANVAS);
    }

    public static JPanel createToolbarPanel(LayoutManager layout) {
        return new ThemeSurfacePanel(layout, ThemeSurfacePanel.Role.TOOLBAR);
    }

    public static JPanel createCardPanel(LayoutManager layout) {
        return new ThemeSurfacePanel(layout, ThemeSurfacePanel.Role.CARD);
    }

    public static JPanel createDialogPanel(LayoutManager layout) {
        return new ThemeSurfacePanel(layout, ThemeSurfacePanel.Role.DIALOG);
    }

    public static JPanel createDividerPanel() {
        return new ThemeSurfacePanel(null, ThemeSurfacePanel.Role.DIVIDER);
    }

    public static JPanel createGlassPanel(LayoutManager layout) {
        return createCardPanel(layout);
    }

    public static JPanel createGlassBackdrop(LayoutManager layout) {
        return createCanvasPanel(layout);
    }

    public static JPanel createWindowShell(Window window, String title, String subtitle,
                                           JComponent content, Runnable closeAction,
                                           boolean allowMaximize) {
        if (window instanceof JFrame frame) {
            frame.setTitle(title);
        } else if (window instanceof JDialog dialog) {
            dialog.setTitle(title);
        }

        JPanel outer = createCanvasPanel(new BorderLayout());
        JPanel surface = createCanvasPanel(new BorderLayout());
        surface.add(content, BorderLayout.CENTER);
        outer.add(surface, BorderLayout.CENTER);

        if (window instanceof RootPaneContainer root) {
            JRootPane rootPane = root.getRootPane();
            rootPane.setContentPane(outer);
            rootPane.putClientProperty(FlatClientProperties.USE_WINDOW_DECORATIONS, true);
            rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND,
                    ThemeManager.palette().titleBarStart());
            rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_FOREGROUND,
                    ThemeManager.palette().titleBarForeground());
            rootPane.putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICON, true);
        }
        if (window instanceof JDialog dialog) {
            DialogScrim.install(dialog);
        }
        return outer;
    }

    public static JButton createButton(String text, String role) {
        ThemeButton button = new ThemeButton(text, role);
        FontManager.applyFont(button, ThemeButton.PRIMARY.equals(role)
                ? FontManager.Role.PRIMARY_BUTTON : FontManager.Role.BODY);
        return button;
    }

    public static JButton createStandardButton(String text) {
        return createButton(text, ThemeButton.STANDARD);
    }

    public static JButton createPrimaryButton(String text) {
        return createButton(text, ThemeButton.PRIMARY);
    }

    public static JButton createDangerButton(String text) {
        return createButton(text, ThemeButton.DANGER);
    }

    public static JButton createLargeButton(String text, String role) {
        JButton button = createButton(text, role);
        button.setFont(LARGE_BUTTON_FONT);
        button.setPreferredSize(new Dimension(200, 40));
        return button;
    }

    public static JButton createIconButton(String glyph, String accessibleName) {
        JButton button = createStandardButton(glyph);
        button.setFont(FontManager.bodyFont().deriveFont(Font.BOLD, 17f));
        button.setPreferredSize(new Dimension(38, 32));
        button.getAccessibleContext().setAccessibleName(accessibleName);
        return button;
    }

    public static JButton createIconButton(Icon icon, String accessibleName) {
        JButton button = createStandardButton("");
        button.setIcon(icon);
        button.setPreferredSize(new Dimension(38, 32));
        button.getAccessibleContext().setAccessibleName(accessibleName);
        return button;
    }

    public static void styleSearchField(JTextField field) {
        styleTextField(field);
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "搜索网站、用户名或链接");
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                ThemeVectorIcon.search(17));
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
    }

    public static void styleTextField(JTextField field) {
        FontManager.applyFont(field, FontManager.Role.BODY);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, false);
        setFieldRole(field, FieldRole.NORMAL);
        installUndoSupport(field);
    }

    public static void stylePasswordField(JPasswordField field) {
        FontManager.applyFont(field, FontManager.Role.MONO);
        field.setEchoChar('•');
        field.setPreferredSize(new Dimension(280, 34));
        field.setMinimumSize(new Dimension(120, 32));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, false);
        setFieldRole(field, FieldRole.NORMAL);
        installPasswordPasteSupport(field);
        installUndoSupport(field);
    }

    private static void installPasswordPasteSupport(JPasswordField field) {
        if (Boolean.TRUE.equals(field.getClientProperty(PASSWORD_CLIPBOARD_SUPPORT_PROPERTY))) {
            return;
        }
        field.putClientProperty(PASSWORD_CLIPBOARD_SUPPORT_PROPERTY, Boolean.TRUE);

        AbstractAction pasteAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pasteClipboardText(field);
            }
        };
        InputMap inputMap = field.getInputMap(JComponent.WHEN_FOCUSED);
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK),
                "kwonderPaste");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, InputEvent.SHIFT_DOWN_MASK),
                "kwonderPaste");
        field.getActionMap().put("kwonderPaste", pasteAction);

        AbstractAction copyAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelectedPasswordText(field);
            }
        };
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK),
                "kwonderCopy");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, InputEvent.CTRL_DOWN_MASK),
                "kwonderCopy");
        field.getActionMap().put("kwonderCopy", copyAction);

        JPopupMenu contextMenu = new JPopupMenu();
        JMenuItem copyItem = new JMenuItem("复制");
        copyItem.addActionListener(e -> copySelectedPasswordText(field));
        contextMenu.add(copyItem);
        JMenuItem pasteItem = new JMenuItem("粘贴");
        pasteItem.addActionListener(e -> pasteClipboardText(field));
        contextMenu.add(pasteItem);
        contextMenu.addSeparator();
        JMenuItem selectAllItem = new JMenuItem("全选");
        selectAllItem.addActionListener(e -> field.selectAll());
        contextMenu.add(selectAllItem);
        contextMenu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                copyItem.setEnabled(field.getSelectionStart() != field.getSelectionEnd());
                pasteItem.setEnabled(clipboardHasText());
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
            }
        });
        ThemeManager.registerThemeAwarePopup(contextMenu);
        field.setComponentPopupMenu(contextMenu);
    }

    private static void copySelectedPasswordText(JPasswordField field) {
        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start == end) {
            return;
        }

        char[] password = field.getPassword();
        try {
            String selectedText = new String(password, Math.min(start, end), Math.abs(end - start));
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(selectedText), null);
        } catch (IllegalStateException ex) {
            Toolkit.getDefaultToolkit().beep();
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    private static boolean clipboardHasText() {
        try {
            return Toolkit.getDefaultToolkit().getSystemClipboard()
                    .isDataFlavorAvailable(DataFlavor.stringFlavor);
        } catch (IllegalStateException ex) {
            return false;
        }
    }

    private static void pasteClipboardText(JPasswordField field) {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            if (!clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                return;
            }
            Object data = clipboard.getData(DataFlavor.stringFlavor);
            if (data instanceof String text && !text.isEmpty()) {
                field.replaceSelection(text);
            }
        } catch (Exception ex) {
            Toolkit.getDefaultToolkit().beep();
        }
    }

    public static void styleTextArea(JTextArea area) {
        FontManager.applyFont(area, FontManager.Role.BODY);
        area.setTabSize(4);
        area.setBorder(new EmptyBorder(7, 10, 7, 10));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        installUndoSupport(area);
    }

    /**
     * 为 Swing 文本输入组件统一安装撤销/重做（Ctrl+Z、Ctrl+Y、Ctrl+Shift+Z）。
     */
    public static void installUndoSupport(JTextComponent field) {
        if (field == null || field.getClientProperty(UNDO_MANAGER_PROPERTY) instanceof UndoManager) {
            return;
        }

        UndoManager undoManager = new UndoManager();
        undoManager.setLimit(100);
        field.putClientProperty(UNDO_MANAGER_PROPERTY, undoManager);

        javax.swing.event.UndoableEditListener editListener = e -> undoManager.addEdit(e.getEdit());
        field.getDocument().addUndoableEditListener(editListener);
        field.addPropertyChangeListener("document", evt -> {
            if (evt.getOldValue() instanceof javax.swing.text.Document oldDoc) {
                oldDoc.removeUndoableEditListener(editListener);
            }
            if (evt.getNewValue() instanceof javax.swing.text.Document newDoc) {
                newDoc.addUndoableEditListener(editListener);
            }
            undoManager.discardAllEdits();
        });

        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        InputMap inputMap = field.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = field.getActionMap();

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcutMask), "kwonderUndo");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Y, shortcutMask), "kwonderRedo");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcutMask | InputEvent.SHIFT_DOWN_MASK),
                "kwonderRedo");

        actionMap.put("kwonderUndo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!field.isEditable() || !field.isEnabled()) {
                    return;
                }
                if (undoManager.canUndo()) {
                    try {
                        undoManager.undo();
                    } catch (CannotUndoException ignored) {
                    }
                }
            }
        });
        actionMap.put("kwonderRedo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!field.isEditable() || !field.isEnabled()) {
                    return;
                }
                if (undoManager.canRedo()) {
                    try {
                        undoManager.redo();
                    } catch (CannotRedoException ignored) {
                    }
                }
            }
        });
    }

    /**
     * 在程序回填已有记录内容后清空撤销栈，避免用户一按 Ctrl+Z 就清空原始值。
     */
    public static void clearUndoHistory(JTextComponent... fields) {
        if (fields == null) {
            return;
        }
        for (JTextComponent field : fields) {
            if (field != null && field.getClientProperty(UNDO_MANAGER_PROPERTY) instanceof UndoManager undoManager) {
                undoManager.discardAllEdits();
            }
        }
    }

    public static void setFieldRole(JTextComponent field, FieldRole role) {
        field.putClientProperty(FIELD_ROLE_PROPERTY, role);
        refreshField(field, role);
    }

    public static void applyFont(Component component, FontManager.Role role) {
        FontManager.applyFont(component, role);
    }

    private static void refreshField(JComponent component, FieldRole role) {
        if (!(component instanceof JTextComponent field)) {
            return;
        }
        boolean isArea = field instanceof JTextArea;
        String prefix = isArea ? "TextArea" : "TextField";
        Color baseBackground = UIManager.getColor(prefix + ".background");
        Color foreground = UIManager.getColor(prefix + ".foreground");
        Color placeholder = UIManager.getColor(prefix + ".placeholderForeground");
        if (!field.isEnabled()) {
            foreground = UIManager.getColor(prefix + ".disabledForeground");
            baseBackground = UIManager.getColor(prefix + ".disabledBackground");
        }

        if (role == FieldRole.PLACEHOLDER && placeholder != null) {
            foreground = placeholder;
        } else if (role == FieldRole.WARNING) {
            foreground = warningColor();
            if (baseBackground == null) {
                baseBackground = ThemeManager.palette().surface();
            }
            baseBackground = mix(baseBackground, warningColor(), .11f);
        }
        if (foreground != null) {
            field.setForeground(foreground);
        }
        if (baseBackground != null) {
            field.setBackground(baseBackground);
        }
    }

    public static void setApplicationIcon(Window window) {
        if (window == null) {
            return;
        }
        try {
            window.setIconImages(AppIconFactory.windowIconImages());
        } catch (Exception e) {
            System.err.println("无法生成应用图标: " + e.getMessage());
        }
    }

    public static void showTextStart(JTextComponent field) {
        if (field == null) {
            return;
        }
        field.setCaretPosition(0);
        field.setSelectionStart(0);
        field.setSelectionEnd(0);
        field.scrollRectToVisible(new Rectangle(0, 0, 1,
                Math.max(1, field.getHeight())));
    }

    public static void showMessage(Component parent, String message, String title, int messageType) {
        JOptionPane.showMessageDialog(parent, message, title, messageType);
    }

    public static void disposeWindow(Window window, Runnable closeAction) {
        if (closeAction != null) {
            closeAction.run();
        } else if (window instanceof JDialog dialog) {
            dialog.dispose();
        } else {
            window.dispatchEvent(new java.awt.event.WindowEvent(window,
                    java.awt.event.WindowEvent.WINDOW_CLOSING));
        }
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
