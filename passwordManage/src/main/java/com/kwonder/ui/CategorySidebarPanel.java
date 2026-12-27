package com.kwonder.ui;

import com.kwonder.model.PasswordEntry;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemePalette;
import com.kwonder.theme.ThemeType;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 主界面左侧可折叠分类导航栏：支持全部、我的收藏、未分类与自定义分类筛选，以及新建/重命名/删除分类。
 */
public final class CategorySidebarPanel extends JPanel {

    public enum FilterKind {
        ALL,
        FAVORITES,
        UNCATEGORIZED,
        CATEGORY
    }

    public record FilterSelection(FilterKind kind, String categoryName) {
        public static final FilterSelection ALL = new FilterSelection(FilterKind.ALL, null);
        public static final FilterSelection FAVORITES = new FilterSelection(FilterKind.FAVORITES, null);
        public static final FilterSelection UNCATEGORIZED =
                new FilterSelection(FilterKind.UNCATEGORIZED, PasswordEntry.DEFAULT_CATEGORY);

        public boolean matches(PasswordEntry entry) {
            if (entry == null) {
                return false;
            }
            return switch (kind) {
                case ALL -> true;
                case FAVORITES -> entry.isFavorite();
                case UNCATEGORIZED -> PasswordEntry.DEFAULT_CATEGORY.equals(
                        PasswordEntry.normalizeCategory(entry.getCategory()));
                case CATEGORY -> categoryName != null && categoryName.equals(
                        PasswordEntry.normalizeCategory(entry.getCategory()));
            };
        }
    }

    private final Consumer<FilterSelection> onSelectionChanged;
    private final Consumer<String> onCreateCategory;
    private final BiConsumer<String, String> onRenameCategory;
    private final Consumer<String> onDeleteCategory;

    private final JPanel itemsPanel;
    private final JButton addCategoryButton;
    private FilterSelection selection = FilterSelection.ALL;
    private List<String> customCategories = new ArrayList<>();
    private List<PasswordEntry> currentEntries = new ArrayList<>();
    private final List<SidebarItem> itemComponents = new ArrayList<>();

    public CategorySidebarPanel(Consumer<FilterSelection> onSelectionChanged,
                                Consumer<String> onCreateCategory,
                                BiConsumer<String, String> onRenameCategory,
                                Consumer<String> onDeleteCategory) {
        super(new BorderLayout());
        this.onSelectionChanged = onSelectionChanged;
        this.onCreateCategory = onCreateCategory;
        this.onRenameCategory = onRenameCategory;
        this.onDeleteCategory = onDeleteCategory;

        setOpaque(false);
        setPreferredSize(new Dimension(176, 0));
        setMinimumSize(new Dimension(164, 0));

        JPanel card = UIUtils.createCardPanel(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(10, 8, 8, 8));

        JLabel header = UIUtils.createLabel("分类导航", UIUtils.TextRole.MUTED);
        FontManager.applyFont(header, FontManager.Role.HINT);
        header.setFont(FontManager.hintFont().deriveFont(Font.BOLD));
        header.setBorder(new EmptyBorder(0, 6, 2, 6));
        card.add(header, BorderLayout.NORTH);

        itemsPanel = UIUtils.createPanel(null);
        itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(itemsPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(scroll, BorderLayout.CENTER);

        addCategoryButton = UIUtils.createStandardButton("＋ 新建分类");
        addCategoryButton.setFont(FontManager.hintFont());
        addCategoryButton.setBorder(new EmptyBorder(6, 10, 6, 10));
        addCategoryButton.setToolTipText("创建一个新的记录分类");
        addCategoryButton.addActionListener(e -> promptCreateCategory());
        card.add(addCategoryButton, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);
        rebuildItems();
    }

    public FilterSelection getSelection() {
        return selection;
    }

    public void setSelection(FilterSelection newSelection) {
        this.selection = newSelection == null ? FilterSelection.ALL : newSelection;
        for (SidebarItem item : itemComponents) {
            item.repaint();
        }
    }

    public void updateData(List<PasswordEntry> entries, List<String> categories) {
        this.currentEntries = entries == null ? List.of() : new ArrayList<>(entries);
        this.customCategories = categories == null ? List.of() : new ArrayList<>(categories);
        if (selection.kind() == FilterKind.CATEGORY
                && !this.customCategories.contains(selection.categoryName())) {
            this.selection = FilterSelection.ALL;
        }
        rebuildItems();
    }

    private void rebuildItems() {
        itemsPanel.removeAll();
        itemComponents.clear();

        int total = currentEntries.size();
        int favoriteCount = 0;
        int uncategorizedCount = 0;
        Map<String, Integer> categoryCounts = new HashMap<>();

        for (PasswordEntry entry : currentEntries) {
            if (entry.isFavorite()) {
                favoriteCount++;
            }
            String cat = PasswordEntry.normalizeCategory(entry.getCategory());
            if (PasswordEntry.DEFAULT_CATEGORY.equals(cat)) {
                uncategorizedCount++;
            } else {
                categoryCounts.merge(cat, 1, Integer::sum);
            }
        }

        addItem(new SidebarItem("全部记录", total, FilterSelection.ALL, false));
        addItem(new SidebarItem("★ 我的收藏", favoriteCount, FilterSelection.FAVORITES, false));

        itemsPanel.add(Box.createVerticalStrut(6));
        JPanel divider = UIUtils.createDividerPanel();
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setPreferredSize(new Dimension(0, 1));
        itemsPanel.add(divider);
        itemsPanel.add(Box.createVerticalStrut(6));

        JLabel groupLabel = UIUtils.createLabel("分类", UIUtils.TextRole.MUTED);
        FontManager.applyFont(groupLabel, FontManager.Role.HINT);
        groupLabel.setBorder(new EmptyBorder(0, 8, 4, 8));
        groupLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        itemsPanel.add(groupLabel);

        addItem(new SidebarItem(PasswordEntry.DEFAULT_CATEGORY, uncategorizedCount,
                FilterSelection.UNCATEGORIZED, false));

        for (String category : customCategories) {
            int count = categoryCounts.getOrDefault(category, 0);
            addItem(new SidebarItem(category, count,
                    new FilterSelection(FilterKind.CATEGORY, category), true));
        }

        itemsPanel.add(Box.createVerticalGlue());
        itemsPanel.revalidate();
        itemsPanel.repaint();
    }

    private void addItem(SidebarItem item) {
        itemComponents.add(item);
        itemsPanel.add(item);
        itemsPanel.add(Box.createVerticalStrut(2));
    }

    private void selectItem(FilterSelection target) {
        this.selection = target;
        for (SidebarItem item : itemComponents) {
            item.repaint();
        }
        if (onSelectionChanged != null) {
            onSelectionChanged.accept(target);
        }
    }

    private void promptCreateCategory() {
        String name = JOptionPane.showInputDialog(
                SwingUtilities.getWindowAncestor(this),
                "请输入新分类名称：",
                "新建分类",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return;
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (PasswordEntry.DEFAULT_CATEGORY.equals(trimmed)) {
            UIUtils.showMessage(this, "“未分类”为系统保留分组，请使用其他名称。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (customCategories.contains(trimmed)) {
            UIUtils.showMessage(this, "分类“" + trimmed + "”已存在。", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (onCreateCategory != null) {
            onCreateCategory.accept(trimmed);
        }
    }

    private void promptRenameCategory(String oldName) {
        String name = (String) JOptionPane.showInputDialog(
                SwingUtilities.getWindowAncestor(this),
                "请输入新的分类名称：",
                "重命名分类",
                JOptionPane.PLAIN_MESSAGE,
                null,
                null,
                oldName);
        if (name == null) {
            return;
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty() || trimmed.equals(oldName)) {
            return;
        }
        if (PasswordEntry.DEFAULT_CATEGORY.equals(trimmed)) {
            UIUtils.showMessage(this, "“未分类”为系统保留分组，请使用其他名称。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (customCategories.contains(trimmed)) {
            UIUtils.showMessage(this, "分类“" + trimmed + "”已存在。", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (onRenameCategory != null) {
            onRenameCategory.accept(oldName, trimmed);
        }
    }

    private void promptDeleteCategory(String category) {
        int result = JOptionPane.showConfirmDialog(
                SwingUtilities.getWindowAncestor(this),
                "确定要删除分类“" + category + "”吗？\n该分类下的记录将自动归入“未分类”。",
                "删除分类",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (result == JOptionPane.YES_OPTION && onDeleteCategory != null) {
            onDeleteCategory.accept(category);
        }
    }

    private JPopupMenu createCategoryPopup(String categoryName) {
        JPopupMenu menu = new JPopupMenu();
        ThemeManager.registerThemeAwarePopup(menu);
        JMenuItem renameItem = new JMenuItem("重命名");
        renameItem.addActionListener(e -> promptRenameCategory(categoryName));
        JMenuItem deleteItem = new JMenuItem("删除分类");
        deleteItem.addActionListener(e -> promptDeleteCategory(categoryName));
        menu.add(renameItem);
        menu.add(deleteItem);
        return menu;
    }

    private final class SidebarItem extends JPanel {
        private final String title;
        private final int count;
        private final FilterSelection filter;
        private final boolean customCategory;
        private boolean hovered;

        private SidebarItem(String title, int count, FilterSelection filter, boolean customCategory) {
            super(new BorderLayout(6, 0));
            this.title = title;
            this.count = count;
            this.filter = filter;
            this.customCategory = customCategory;

            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setBorder(new EmptyBorder(6, 10, 6, 8));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            setPreferredSize(new Dimension(150, 32));
            setToolTipText(title + " (" + count + ")");

            if (customCategory) {
                JPopupMenu popup = createCategoryPopup(title);
                setComponentPopupMenu(popup);
            }

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        selectItem(filter);
                    }
                }
            });
        }

        private boolean isSelected() {
            return selection.equals(filter);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            ThemePalette palette = ThemeManager.palette();
            ThemeType theme = ThemeManager.currentTheme();
            boolean selected = isSelected();
            int w = getWidth();
            int h = getHeight();
            int arc = theme == ThemeType.WINDOWS_2000 ? 0 : Math.min(palette.arc(), 10);

            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                if (selected) {
                    g.setColor(palette.selection());
                    g.fillRoundRect(0, 0, w, h, arc, arc);
                    if (theme == ThemeType.WINDOWS_11) {
                        g.setColor(palette.accent());
                        int ph = Math.max(14, h - 12);
                        g.fillRoundRect(2, (h - ph) / 2, 3, ph, 3, 3);
                    }
                } else if (hovered) {
                    g.setColor(palette.hover());
                    g.fillRoundRect(0, 0, w, h, arc, arc);
                }

                Color fg = selected ? palette.selectionForeground() : palette.text();
                Color countColor = selected
                        ? (theme == ThemeType.MACOS_SEQUOIA || theme == ThemeType.WINDOWS_2000
                        ? palette.selectionForeground() : palette.mutedText())
                        : palette.mutedText();

                Font labelFont = selected
                        ? FontManager.bodyFont().deriveFont(Font.BOLD)
                        : FontManager.bodyFont();
                g.setFont(labelFont);
                FontMetrics fm = g.getFontMetrics();
                String countText = String.valueOf(count);
                g.setFont(FontManager.hintFont());
                FontMetrics cm = g.getFontMetrics();
                int countWidth = cm.stringWidth(countText);

                int leftPad = selected && theme == ThemeType.WINDOWS_11 ? 11 : 9;
                int rightPad = 9;
                int maxTitleWidth = Math.max(20, w - leftPad - rightPad - countWidth - 8);
                String displayTitle = ellipsize(title, fm, maxTitleWidth);

                g.setFont(labelFont);
                g.setColor(fg);
                int textY = (h - fm.getHeight()) / 2 + fm.getAscent();
                g.drawString(displayTitle, leftPad, textY);

                g.setFont(FontManager.hintFont());
                g.setColor(countColor);
                int countY = (h - cm.getHeight()) / 2 + cm.getAscent();
                g.drawString(countText, w - rightPad - countWidth, countY);
            } finally {
                g.dispose();
            }
        }

        private String ellipsize(String text, FontMetrics fm, int maxWidth) {
            if (fm.stringWidth(text) <= maxWidth) {
                return text;
            }
            String ellipsis = "…";
            int ellipsisWidth = fm.stringWidth(ellipsis);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (fm.stringWidth(sb.toString() + c) + ellipsisWidth > maxWidth) {
                    break;
                }
                sb.append(c);
            }
            return sb + ellipsis;
        }
    }
}
