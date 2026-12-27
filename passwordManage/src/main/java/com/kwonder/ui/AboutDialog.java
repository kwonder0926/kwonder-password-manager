package com.kwonder.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * 关于对话框。
 */
public final class AboutDialog {

    private AboutDialog() {
    }

    public static void show(JFrame parent) {
        JDialog dialog = new JDialog(parent, "关于可豌豆密码库", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel panel = UIUtils.createDialogPanel(new BorderLayout(0, 18));
        panel.setBorder(new EmptyBorder(26, 30, 20, 30));

        JPanel heading = UIUtils.createPanel(new BorderLayout(14, 0));
        heading.add(UIUtils.createBrandMark(64), BorderLayout.WEST);
        JPanel titleBlock = UIUtils.createPanel(null);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("可豌豆 · 密码库");
        title.setFont(UIUtils.TITLE_FONT);
        UIUtils.styleTitleLabel(title);
        JLabel version = new JLabel("版本 1.3.0");
        UIUtils.applyFont(version, FontManager.Role.HINT);
        UIUtils.applyTextRole(version, UIUtils.TextRole.MUTED);
        titleBlock.add(title);
        titleBlock.add(Box.createVerticalStrut(5));
        titleBlock.add(version);
        heading.add(titleBlock, BorderLayout.CENTER);

        JLabel description = new JLabel("<html><div style='width:310px;line-height:1.65'>"
                + "密码数据保存在本机保险库中。请妥善保管主密码；忘记主密码后，已保存的数据将无法解密。"
                + "<br><br>联系作者：1225061683@qq.com</div></html>");
        description.setFont(UIUtils.UNIFIED_FONT);
        UIUtils.applyTextRole(description, UIUtils.TextRole.MUTED);

        JButton close = UIUtils.createStandardButton("完成");
        close.setPreferredSize(new Dimension(80, 34));
        close.addActionListener(e -> dialog.dispose());
        JPanel actions = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.add(close);

        panel.add(heading, BorderLayout.NORTH);
        panel.add(description, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        UIUtils.createWindowShell(dialog, "关于可豌豆密码库", null, panel,
                dialog::dispose, false);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(430, 260));
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }
}
