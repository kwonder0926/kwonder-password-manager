package com.kwonder.ui;

import com.kwonder.model.PasswordEntry;
import com.kwonder.util.SecurityHealthChecker;
import com.kwonder.util.SecurityHealthChecker.DuplicateIssue;
import com.kwonder.util.SecurityHealthChecker.HealthReport;
import com.kwonder.util.SecurityHealthChecker.StaleIssue;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 密码健康度检查（安全体检）弹窗。
 */
public final class SecurityHealthDialog {

    private SecurityHealthDialog() {
    }

    public static void show(JFrame parent,
                            Supplier<List<PasswordEntry>> entriesSupplier,
                            Consumer<PasswordEntry> onEditEntry) {
        JDialog dialog = new JDialog(parent, "安全体检", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 12));
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        // 顶部评分与统计徽章
        JPanel summaryCard = UIUtils.createCardPanel(new BorderLayout(16, 0));
        summaryCard.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel scoreBlock = UIUtils.createPanel(null);
        scoreBlock.setLayout(new BoxLayout(scoreBlock, BoxLayout.Y_AXIS));
        JLabel scoreCaption = UIUtils.createLabel("综合健康评分", UIUtils.TextRole.MUTED);
        FontManager.applyFont(scoreCaption, FontManager.Role.HINT);
        JLabel scoreValue = UIUtils.createLabel("100 分", UIUtils.TextRole.SUCCESS);
        scoreValue.setFont(FontManager.titleFont().deriveFont(Font.BOLD, 28f));
        scoreBlock.add(scoreCaption);
        scoreBlock.add(Box.createVerticalStrut(2));
        scoreBlock.add(scoreValue);
        summaryCard.add(scoreBlock, BorderLayout.WEST);

        JPanel badges = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        JLabel weakBadge = createBadge("弱密码: 0", UIUtils.TextRole.DANGER);
        JLabel dupBadge = createBadge("重复密码: 0", UIUtils.TextRole.WARNING);
        JLabel staleBadge = createBadge("长期未更新: 0", UIUtils.TextRole.MUTED);
        badges.add(weakBadge);
        badges.add(dupBadge);
        badges.add(staleBadge);
        summaryCard.add(badges, BorderLayout.CENTER);
        root.add(summaryCard, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(FontManager.uiFont());

        JPanel weakPanel = UIUtils.createPanel(null);
        weakPanel.setLayout(new BoxLayout(weakPanel, BoxLayout.Y_AXIS));
        JPanel dupPanel = UIUtils.createPanel(null);
        dupPanel.setLayout(new BoxLayout(dupPanel, BoxLayout.Y_AXIS));
        JPanel stalePanel = UIUtils.createPanel(null);
        stalePanel.setLayout(new BoxLayout(stalePanel, BoxLayout.Y_AXIS));

        tabs.addTab("弱密码 (0)", wrapScroll(weakPanel));
        tabs.addTab("重复密码 (0)", wrapScroll(dupPanel));
        tabs.addTab("长期未更新 (0)", wrapScroll(stalePanel));
        root.add(tabs, BorderLayout.CENTER);

        Runnable[] refresher = new Runnable[1];
        refresher[0] = () -> {
            HealthReport report = SecurityHealthChecker.analyze(entriesSupplier.get());
            int score = report.score();
            scoreValue.setText(score + " 分");
            if (score >= 85) {
                UIUtils.applyTextRole(scoreValue, UIUtils.TextRole.SUCCESS);
            } else if (score >= 60) {
                UIUtils.applyTextRole(scoreValue, UIUtils.TextRole.WARNING);
            } else {
                UIUtils.applyTextRole(scoreValue, UIUtils.TextRole.DANGER);
            }

            weakBadge.setText("弱密码: " + report.weakEntries().size());
            UIUtils.applyTextRole(weakBadge, report.weakEntries().isEmpty()
                    ? UIUtils.TextRole.SUCCESS : UIUtils.TextRole.DANGER);
            dupBadge.setText("重复密码: " + report.duplicateIssues().size()
                    + (report.duplicateGroupCount() > 0 ? "（" + report.duplicateGroupCount() + "组）" : ""));
            UIUtils.applyTextRole(dupBadge, report.duplicateIssues().isEmpty()
                    ? UIUtils.TextRole.SUCCESS : UIUtils.TextRole.WARNING);
            staleBadge.setText("长期未更新: " + report.staleEntries().size());
            UIUtils.applyTextRole(staleBadge, report.staleEntries().isEmpty()
                    ? UIUtils.TextRole.SUCCESS : UIUtils.TextRole.WARNING);

            tabs.setTitleAt(0, "弱密码 (" + report.weakEntries().size() + ")");
            tabs.setTitleAt(1, "重复密码 (" + report.duplicateIssues().size() + ")");
            tabs.setTitleAt(2, "长期未更新 (" + report.staleEntries().size() + ")");

            Consumer<PasswordEntry> editAndRefresh = entry -> {
                onEditEntry.accept(entry);
                refresher[0].run();
            };

            populateWeak(weakPanel, report.weakEntries(), editAndRefresh);
            populateDuplicates(dupPanel, report.duplicateIssues(), editAndRefresh);
            populateStale(stalePanel, report.staleEntries(), editAndRefresh);
        };

        JPanel footer = UIUtils.createPanel(new BorderLayout());
        JLabel note = UIUtils.createLabel("注：API 密钥类型自动跳过弱密码与超过 180 天未更新检测。",
                UIUtils.TextRole.MUTED);
        FontManager.applyFont(note, FontManager.Role.HINT);
        footer.add(note, BorderLayout.WEST);

        JPanel buttons = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton rescanBtn = UIUtils.createStandardButton("重新体检");
        rescanBtn.addActionListener(e -> refresher[0].run());
        JButton closeBtn = UIUtils.createPrimaryButton("完成");
        closeBtn.setPreferredSize(new Dimension(80, 32));
        closeBtn.addActionListener(e -> dialog.dispose());
        buttons.add(rescanBtn);
        buttons.add(closeBtn);
        footer.add(buttons, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        refresher[0].run();

        UIUtils.createWindowShell(dialog, "安全体检", null, root, dialog::dispose, false);
        dialog.setSize(720, 520);
        dialog.setMinimumSize(new Dimension(620, 420));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JLabel createBadge(String text, UIUtils.TextRole role) {
        JLabel label = UIUtils.createLabel(text, role);
        FontManager.applyFont(label, FontManager.Role.BODY);
        label.setFont(FontManager.bodyFont().deriveFont(Font.BOLD, 12.5f));
        label.setBorder(new EmptyBorder(4, 10, 4, 10));
        return label;
    }

    private static JScrollPane wrapScroll(JPanel panel) {
        JPanel card = UIUtils.createCardPanel(new BorderLayout());
        card.add(panel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        return scroll;
    }

    private static void populateWeak(JPanel panel, List<PasswordEntry> entries,
                                     Consumer<PasswordEntry> onEdit) {
        panel.removeAll();
        if (entries.isEmpty()) {
            addEmptyState(panel, "未发现弱密码，做得不错！");
        } else {
            for (int i = 0; i < entries.size(); i++) {
                PasswordEntry entry = entries.get(i);
                String subtitle = safeUserHint(entry) + "  ·  分类：" + entry.getCategory();
                panel.add(createIssueRow(entry, entry.getSite(), subtitle, "弱密码",
                        UIUtils.TextRole.DANGER, onEdit));
                if (i < entries.size() - 1) {
                    panel.add(rowDivider());
                }
            }
        }
        panel.revalidate();
        panel.repaint();
    }

    private static void populateDuplicates(JPanel panel, List<DuplicateIssue> issues,
                                           Consumer<PasswordEntry> onEdit) {
        panel.removeAll();
        if (issues.isEmpty()) {
            addEmptyState(panel, "未发现重复使用的密码！");
        } else {
            for (int i = 0; i < issues.size(); i++) {
                DuplicateIssue issue = issues.get(i);
                PasswordEntry entry = issue.entry();
                String subtitle = safeUserHint(entry) + "  ·  分类：" + entry.getCategory()
                        + "  ·  类型：" + entry.getEntryType().getDisplayName();
                panel.add(createIssueRow(entry, entry.getSite(), subtitle,
                        "重复组 #" + issue.groupIndex() + "（" + issue.groupSize() + " 条）",
                        UIUtils.TextRole.WARNING, onEdit));
                if (i < issues.size() - 1) {
                    panel.add(rowDivider());
                }
            }
        }
        panel.revalidate();
        panel.repaint();
    }

    private static void populateStale(JPanel panel, List<StaleIssue> issues,
                                      Consumer<PasswordEntry> onEdit) {
        panel.removeAll();
        if (issues.isEmpty()) {
            addEmptyState(panel, "所有记录都在 180 天内更新过！");
        } else {
            for (int i = 0; i < issues.size(); i++) {
                StaleIssue issue = issues.get(i);
                PasswordEntry entry = issue.entry();
                String subtitle = safeUserHint(entry) + "  ·  上次修改：" + entry.getModifiedTime();
                panel.add(createIssueRow(entry, entry.getSite(), subtitle,
                        "已 " + issue.daysSinceModified() + " 天未更新",
                        UIUtils.TextRole.WARNING, onEdit));
                if (i < issues.size() - 1) {
                    panel.add(rowDivider());
                }
            }
        }
        panel.revalidate();
        panel.repaint();
    }

    private static void addEmptyState(JPanel panel, String message) {
        JLabel label = UIUtils.createLabel(message, UIUtils.TextRole.SUCCESS);
        label.setBorder(new EmptyBorder(36, 18, 36, 18));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(label);
    }

    private static JPanel createIssueRow(PasswordEntry entry, String titleText, String subtitleText,
                                         String tagText, UIUtils.TextRole tagRole,
                                         Consumer<PasswordEntry> onEdit) {
        JPanel row = UIUtils.createPanel(new BorderLayout(12, 0));
        row.setBorder(new EmptyBorder(10, 14, 10, 14));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JPanel left = UIUtils.createPanel(null);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel title = UIUtils.createLabel(titleText, UIUtils.TextRole.TEXT);
        title.setFont(FontManager.bodyFont().deriveFont(Font.BOLD));
        JLabel sub = UIUtils.createLabel(subtitleText, UIUtils.TextRole.MUTED);
        FontManager.applyFont(sub, FontManager.Role.HINT);
        left.add(title);
        left.add(Box.createVerticalStrut(2));
        left.add(sub);

        JPanel right = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        JLabel tag = UIUtils.createLabel(tagText, tagRole);
        FontManager.applyFont(tag, FontManager.Role.HINT);
        tag.setFont(FontManager.hintFont().deriveFont(Font.BOLD));
        JButton fixBtn = UIUtils.createPrimaryButton("去修改");
        fixBtn.setBorder(new EmptyBorder(5, 12, 5, 12));
        fixBtn.setFont(FontManager.hintFont().deriveFont(Font.BOLD));
        fixBtn.addActionListener(e -> onEdit.accept(entry));
        right.add(tag);
        right.add(fixBtn);

        row.add(left, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private static JPanel rowDivider() {
        JPanel d = UIUtils.createDividerPanel();
        d.setPreferredSize(new Dimension(0, 1));
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return d;
    }

    private static String safeUserHint(PasswordEntry entry) {
        String u = entry.getUsername();
        return (u == null || u.isBlank()) ? "无账号" : u;
    }
}
