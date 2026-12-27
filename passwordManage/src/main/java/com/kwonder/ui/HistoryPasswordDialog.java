package com.kwonder.ui;

import com.kwonder.model.PasswordHistory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.util.List;
import java.util.function.Consumer;

/**
 * 查看单条记录的历史密码弹窗（默认掩码，支持逐条显示/隐藏与复制）。
 */
public final class HistoryPasswordDialog {

    private HistoryPasswordDialog() {
    }

    public static void show(Window owner, String entryTitle, List<PasswordHistory> histories,
                            Consumer<String> onCopied) {
        JDialog dialog = new JDialog(owner, "历史密码 - " + (entryTitle == null ? "" : entryTitle),
                Dialog.ModalityType.APPLICATION_MODAL);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 12));
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel title = UIUtils.createLabel(
                "历史密码（共 " + (histories == null ? 0 : histories.size()) + " 条，最新在前）",
                UIUtils.TextRole.TEXT);
        UIUtils.styleTitleLabel(title);
        title.setFont(FontManager.bodyFont().deriveFont(Font.BOLD, 15f));
        root.add(title, BorderLayout.NORTH);

        JPanel listCard = UIUtils.createCardPanel(new BorderLayout());
        JPanel header = UIUtils.createToolbarPanel(new BorderLayout(10, 0));
        header.setBorder(new EmptyBorder(7, 12, 7, 12));
        JLabel timeHeader = UIUtils.createLabel("修改时间", UIUtils.TextRole.MUTED);
        timeHeader.setPreferredSize(new Dimension(150, 18));
        JLabel pwHeader = UIUtils.createLabel("旧密码", UIUtils.TextRole.MUTED);
        JLabel opHeader = UIUtils.createLabel("操作", UIUtils.TextRole.MUTED);
        opHeader.setPreferredSize(new Dimension(136, 18));
        header.add(timeHeader, BorderLayout.WEST);
        header.add(pwHeader, BorderLayout.CENTER);
        header.add(opHeader, BorderLayout.EAST);
        listCard.add(header, BorderLayout.NORTH);

        JPanel rowsPanel = UIUtils.createPanel(null);
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        rowsPanel.setBorder(new EmptyBorder(4, 0, 4, 0));

        if (histories == null || histories.isEmpty()) {
            JLabel empty = UIUtils.createLabel("暂无历史密码记录", UIUtils.TextRole.MUTED);
            empty.setBorder(new EmptyBorder(24, 16, 24, 16));
            empty.setAlignmentX(Component.CENTER_ALIGNMENT);
            rowsPanel.add(empty);
        } else {
            for (int i = 0; i < histories.size(); i++) {
                PasswordHistory item = histories.get(i);
                rowsPanel.add(createRow(item, onCopied));
                if (i < histories.size() - 1) {
                    JPanel divider = UIUtils.createDividerPanel();
                    divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
                    divider.setPreferredSize(new Dimension(0, 1));
                    rowsPanel.add(divider);
                }
            }
        }

        JScrollPane scroll = new JScrollPane(rowsPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setPreferredSize(new Dimension(560, 260));
        listCard.add(scroll, BorderLayout.CENTER);
        root.add(listCard, BorderLayout.CENTER);

        JPanel footer = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton close = UIUtils.createStandardButton("关闭");
        close.setPreferredSize(new Dimension(80, 32));
        close.addActionListener(e -> dialog.dispose());
        footer.add(close);
        root.add(footer, BorderLayout.SOUTH);

        UIUtils.createWindowShell(dialog, "历史密码", null, root, dialog::dispose, false);
        dialog.pack();
        dialog.setSize(Math.max(600, dialog.getWidth()), Math.max(380, dialog.getHeight()));
        dialog.setMinimumSize(new Dimension(540, 300));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static JPanel createRow(PasswordHistory item, Consumer<String> onCopied) {
        JPanel row = UIUtils.createPanel(new BorderLayout(10, 0));
        row.setBorder(new EmptyBorder(8, 12, 8, 12));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        JLabel timeLabel = UIUtils.createLabel(
                item.getTimestamp() == null ? "-" : item.getTimestamp(),
                UIUtils.TextRole.MUTED);
        FontManager.applyFont(timeLabel, FontManager.Role.MONO);
        timeLabel.setPreferredSize(new Dimension(150, 24));

        JLabel valueLabel = UIUtils.createLabel("••••••••", UIUtils.TextRole.TEXT);
        FontManager.applyFont(valueLabel, FontManager.Role.MONO);
        String realPassword = item.getPassword() == null ? "" : item.getPassword();
        boolean[] revealed = {false};

        JPanel ops = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        ops.setPreferredSize(new Dimension(142, 30));

        JButton toggleBtn = UIUtils.createStandardButton("显示");
        toggleBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
        toggleBtn.setFont(FontManager.hintFont());
        toggleBtn.addActionListener(e -> {
            revealed[0] = !revealed[0];
            valueLabel.setText(revealed[0] ? realPassword : "••••••••");
            toggleBtn.setText(revealed[0] ? "隐藏" : "显示");
        });

        JButton copyBtn = UIUtils.createPrimaryButton("复制");
        copyBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
        copyBtn.setFont(FontManager.hintFont().deriveFont(Font.BOLD));
        copyBtn.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(realPassword), null);
            if (onCopied != null) {
                onCopied.accept("历史密码已复制到剪贴板");
            }
        });

        ops.add(toggleBtn);
        ops.add(copyBtn);

        row.add(timeLabel, BorderLayout.WEST);
        row.add(valueLabel, BorderLayout.CENTER);
        row.add(ops, BorderLayout.EAST);
        return row;
    }
}
