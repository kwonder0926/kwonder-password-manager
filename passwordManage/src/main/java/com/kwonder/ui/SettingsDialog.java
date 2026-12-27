package com.kwonder.ui;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import com.kwonder.desktop.GlobalHotkeyManager;
import com.kwonder.desktop.GuiSettings;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SettingsDialog {

    private SettingsDialog() {
    }

    public static boolean showDialog(JFrame parent) {
        GuiSettings s = GuiSettings.load();

        JDialog dialog = new JDialog(parent, "设置", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 14));
        root.setBorder(new EmptyBorder(20, 24, 18, 24));

        JPanel form = UIUtils.createPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;

        JCheckBox singleInstanceBox = new JCheckBox("单实例：从桌面/快捷方式再次启动时唤醒已打开的窗口（推荐）", s.isSingleInstanceEnabled());
        singleInstanceBox.setFont(UIUtils.UNIFIED_FONT);
        form.add(singleInstanceBox, gbc);

        gbc.gridy++;
        gbc.gridwidth = 1;
        JLabel portLabel = new JLabel("唤醒端口（1024–65535，冲突时请修改）：");
        portLabel.setFont(UIUtils.UNIFIED_FONT);
        form.add(portLabel, gbc);

        gbc.gridx = 1;
        SpinnerNumberModel portModel = new SpinnerNumberModel(s.getActivationPort(), 1024, 65535, 1);
        JSpinner portSpinner = new JSpinner(portModel);
        portSpinner.setFont(UIUtils.UNIFIED_FONT);
        form.add(portSpinner, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 1;
        JLabel closeActionLabel = new JLabel("关闭主窗口时：");
        closeActionLabel.setFont(UIUtils.UNIFIED_FONT);
        form.add(closeActionLabel, gbc);

        gbc.gridx = 1;
        JComboBox<String> closeActionCombo = new JComboBox<>(new String[]{
                "直接退出程序",
                "最小化到系统托盘"
        });
        closeActionCombo.setFont(UIUtils.UNIFIED_FONT);
        boolean traySupported = SystemTray.isSupported();
        closeActionCombo.setSelectedIndex(traySupported && s.isMinimizeToTrayOnClose() ? 1 : 0);
        if (!traySupported) {
            closeActionCombo.setEnabled(false);
            closeActionCombo.setToolTipText("当前系统环境不支持系统托盘");
        }
        form.add(closeActionCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 2;
        JCheckBox hotkeyBox = new JCheckBox("启用全局快捷键（任意窗口按下后，呼出/隐藏本程序）", s.isGlobalHotkeyEnabled());
        hotkeyBox.setFont(UIUtils.UNIFIED_FONT);
        form.add(hotkeyBox, gbc);

        gbc.gridy++;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        ButtonGroup hotkeyTypeGroup = new ButtonGroup();
        JRadioButton presetRadio = new JRadioButton("使用预设快捷键", !s.isUseCustomHotkey());
        presetRadio.setFont(UIUtils.UNIFIED_FONT);
        hotkeyTypeGroup.add(presetRadio);
        form.add(presetRadio, gbc);

        gbc.gridy++;
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 30, 6, 6);
        JLabel presetLabel = new JLabel("选择预设：");
        presetLabel.setFont(UIUtils.UNIFIED_FONT);
        form.add(presetLabel, gbc);

        gbc.gridx = 1;
        gbc.insets = new Insets(6, 6, 6, 6);
        DefaultComboBoxModel<GlobalHotkeyManager.HotkeyPreset> presetModel = new DefaultComboBoxModel<>();
        for (GlobalHotkeyManager.HotkeyPreset p : GlobalHotkeyManager.HotkeyPreset.values()) {
            if (p != GlobalHotkeyManager.HotkeyPreset.NONE) {
                presetModel.addElement(p);
            }
        }
        JComboBox<GlobalHotkeyManager.HotkeyPreset> presetCombo = new JComboBox<>(presetModel);
        presetCombo.setFont(UIUtils.UNIFIED_FONT);
        GlobalHotkeyManager.HotkeyPreset currentPreset = GlobalHotkeyManager.HotkeyPreset.fromId(s.getHotkeyPresetId());
        if (currentPreset == GlobalHotkeyManager.HotkeyPreset.NONE) {
            presetCombo.setSelectedItem(GlobalHotkeyManager.HotkeyPreset.CTRL_SHIFT_P);
        } else {
            presetCombo.setSelectedItem(currentPreset);
        }
        form.add(presetCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(6, 6, 6, 6);
        JRadioButton customRadio = new JRadioButton("自定义快捷键", s.isUseCustomHotkey());
        customRadio.setFont(UIUtils.UNIFIED_FONT);
        hotkeyTypeGroup.add(customRadio);
        form.add(customRadio, gbc);

        gbc.gridy++;
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 30, 6, 6);
        JLabel customLabel = new JLabel("录制快捷键：");
        customLabel.setFont(UIUtils.UNIFIED_FONT);
        form.add(customLabel, gbc);

        gbc.gridx = 1;
        gbc.insets = new Insets(6, 6, 6, 6);
        JPanel hotkeyPanel = UIUtils.createPanel(new BorderLayout(8, 0));

        JTextField hotkeyField = new JTextField(15);
        UIUtils.styleTextField(hotkeyField);
        hotkeyField.setEditable(false);
        hotkeyField.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hotkeyField.setHorizontalAlignment(JTextField.CENTER);
        hotkeyField.setToolTipText("点击此处并直接按键盘来设置快捷键");
        UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.PLACEHOLDER);

        if (s.isUseCustomHotkey() && s.getHotkeyKeyCode() >= 0) {
            hotkeyField.setText(GlobalHotkeyManager.formatHotkey(s.getHotkeyMask(), s.getHotkeyKeyCode()));
            UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.NORMAL);
        } else {
            hotkeyField.setText("点击设置快捷键...");
        }

        JButton clearButton = UIUtils.createStandardButton("清除");
        clearButton.setPreferredSize(new Dimension(80, 32));

        final int[] recordedNativeMask = {s.getHotkeyMask()};
        final int[] recordedNativeKeyCode = {s.getHotkeyKeyCode()};
        final NativeKeyListener[] recordHookListener = {null};
        final boolean[] isRecording = {false};

        Runnable stopRecording = () -> {
            if (!isRecording[0]) return;
            isRecording[0] = false;
            if (recordHookListener[0] != null) {
                try {
                    GlobalScreen.removeNativeKeyListener(recordHookListener[0]);
                } catch (Exception ignored) {}
                recordHookListener[0] = null;
            }
            if (recordedNativeKeyCode[0] < 0) {
                hotkeyField.setText("点击设置快捷键...");
                UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.PLACEHOLDER);
            } else {
                UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.NORMAL);
            }
        };

        Runnable startRecording = () -> {
            if (isRecording[0]) return;
            
            // 确保钩子已注册（会先配置可写的 native 库目录）
            try {
                GlobalHotkeyManager.ensureNativeHookRegistered();
            } catch (Throwable ex) {
                String reason = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                System.err.println("无法注册 NativeHook（已跳过录制）: " + ex);
                JOptionPane.showMessageDialog(dialog,
                        "无法初始化全局快捷键监听：" + reason + "\n请检查是否被安全软件拦截。",
                        "快捷键不可用", JOptionPane.WARNING_MESSAGE);
                return;
            }

            isRecording[0] = true;
            hotkeyField.setText("正在录制，请按键...");
            UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.WARNING);

            recordHookListener[0] = new NativeKeyListener() {
                @Override
                public void nativeKeyPressed(NativeKeyEvent ke) {
                    int keyCode = ke.getKeyCode();
                    // 仅过滤基础修饰键，防止录制出只有 Ctrl 的快捷键
                    if (keyCode == NativeKeyEvent.VC_CONTROL || 
                        keyCode == NativeKeyEvent.VC_SHIFT || 
                        keyCode == NativeKeyEvent.VC_ALT || 
                        keyCode == NativeKeyEvent.VC_META) {
                        
                        return;
                    }

                    int m = ke.getModifiers();
                    int mask = 0;
                    if ((m & NativeKeyEvent.CTRL_MASK) != 0) mask |= NativeKeyEvent.CTRL_MASK;
                    if ((m & NativeKeyEvent.ALT_MASK) != 0) mask |= NativeKeyEvent.ALT_MASK;
                    if ((m & NativeKeyEvent.SHIFT_MASK) != 0) mask |= NativeKeyEvent.SHIFT_MASK;
                    if ((m & NativeKeyEvent.META_MASK) != 0) mask |= NativeKeyEvent.META_MASK;

                    recordedNativeMask[0] = mask;
                    recordedNativeKeyCode[0] = keyCode;

                    String hotkeyText = GlobalHotkeyManager.formatHotkey(mask, keyCode);
                    String conflict = GlobalHotkeyManager.detectConflict(mask, keyCode);

                    SwingUtilities.invokeLater(() -> {
                        hotkeyField.setText(hotkeyText);
                        UIUtils.setFieldRole(hotkeyField, UIUtils.FieldRole.NORMAL);
                        if (conflict != null) {
                            JOptionPane.showMessageDialog(dialog,
                                "警告：\"" + hotkeyText + "\" 与系统功能冲突 (" + conflict + ")，建议更换。",
                                "快捷键冲突", JOptionPane.WARNING_MESSAGE);
                        }
                        // 录制完成后，将焦点移开以结束录制状态
                        dialog.requestFocusInWindow();
                    });
                }
            };
            GlobalScreen.addNativeKeyListener(recordHookListener[0]);
        };

        hotkeyField.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                if (customRadio.isSelected()) {
                    startRecording.run();
                }
            }
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                stopRecording.run();
            }
        });

        // 点击输入框即可获得焦点
        hotkeyField.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (customRadio.isSelected()) {
                    hotkeyField.requestFocusInWindow();
                }
            }
        });

        clearButton.addActionListener(e -> {
            recordedNativeMask[0] = -1;
            recordedNativeKeyCode[0] = -1;
            hotkeyField.setText("点击设置快捷键...");
            dialog.requestFocusInWindow();
        });

        hotkeyPanel.add(hotkeyField, BorderLayout.CENTER);
        hotkeyPanel.add(clearButton, BorderLayout.EAST);
        form.add(hotkeyPanel, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 2;
        JLabel hint = new JLabel("<html><small>点击“自定义快捷键”输入框后直接按键盘即可录制。保存后立即生效。<br>" +
            "ESC 键可在主界面随时最小化程序；全局快捷键支持“呼出/隐藏”一键切换。</small></html>");
        UIUtils.applyFont(hint, FontManager.Role.HINT);
        UIUtils.applyTextRole(hint, UIUtils.TextRole.MUTED);
        form.add(hint, gbc);

        Runnable updateEnableState = () -> {
            boolean hotkeyEnabled = hotkeyBox.isSelected();
            presetRadio.setEnabled(hotkeyEnabled);
            customRadio.setEnabled(hotkeyEnabled);
            presetCombo.setEnabled(hotkeyEnabled && presetRadio.isSelected());
            presetLabel.setEnabled(hotkeyEnabled && presetRadio.isSelected());
            customLabel.setEnabled(hotkeyEnabled && customRadio.isSelected());
            hotkeyField.setEnabled(hotkeyEnabled && customRadio.isSelected());
            clearButton.setEnabled(hotkeyEnabled && customRadio.isSelected());
            UIUtils.setFieldRole(hotkeyField, recordedNativeKeyCode[0] < 0
                    ? UIUtils.FieldRole.PLACEHOLDER : UIUtils.FieldRole.NORMAL);
        };

        hotkeyBox.addActionListener(evt -> updateEnableState.run());
        presetRadio.addActionListener(evt -> updateEnableState.run());
        customRadio.addActionListener(evt -> updateEnableState.run());

        updateEnableState.run();

        root.add(form, BorderLayout.CENTER);

        JPanel buttons = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        JButton ok = UIUtils.createPrimaryButton("完成");
        ok.setPreferredSize(new Dimension(80, 34));
        JButton cancel = UIUtils.createStandardButton("取消");
        cancel.setPreferredSize(new Dimension(72, 34));
        buttons.add(cancel);
        buttons.add(ok);
        root.add(buttons, BorderLayout.SOUTH);

        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent we) {
                stopRecording.run();
            }
        });

        final boolean originalSingleInstance = s.isSingleInstanceEnabled();
        final int originalPort = s.getActivationPort();
        final boolean[] restartRequired = {false};
        ok.addActionListener(evt -> {
            if (hotkeyBox.isSelected() && customRadio.isSelected() && recordedNativeKeyCode[0] < 0) {
                JOptionPane.showMessageDialog(dialog, "请先设置一个自定义快捷键", "提示", JOptionPane.WARNING_MESSAGE);
                return;
            }

            boolean newSingleInstance = singleInstanceBox.isSelected();
            int newPort = (Integer) portSpinner.getValue();
            s.setSingleInstanceEnabled(newSingleInstance);
            s.setActivationPort(newPort);
            s.setMinimizeToTrayOnClose(traySupported && closeActionCombo.getSelectedIndex() == 1);
            s.setGlobalHotkeyEnabled(hotkeyBox.isSelected());

            if (customRadio.isSelected()) {
                s.setUseCustomHotkey(true);
                s.setHotkeyMask(recordedNativeMask[0]);
                s.setHotkeyKeyCode(recordedNativeKeyCode[0]);
                s.setHotkeyPresetId("NONE");
            } else {
                s.setUseCustomHotkey(false);
                GlobalHotkeyManager.HotkeyPreset sel = (GlobalHotkeyManager.HotkeyPreset) presetCombo.getSelectedItem();
                s.setHotkeyPresetId(sel != null ? sel.name() : "CTRL_SHIFT_P");
                s.setHotkeyMask(-1);
                s.setHotkeyKeyCode(-1);
            }

            try {
                s.save();
                restartRequired[0] = (newSingleInstance != originalSingleInstance)
                        || (newPort != originalPort);
                stopRecording.run();
                GlobalHotkeyManager.get().apply(parent, s);
                if (hotkeyBox.isSelected() && !GlobalHotkeyManager.get().isHookRegistered()) {
                    String err = GlobalHotkeyManager.get().getLastError();
                    JOptionPane.showMessageDialog(dialog,
                            "设置已保存，但全局快捷键注册失败"
                                    + (err != null && !err.isBlank() ? "：" + err : "。")
                                    + "\n请检查是否被安全软件拦截。",
                            "快捷键提示", JOptionPane.WARNING_MESSAGE);
                }
                dialog.dispose();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "保存失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        });
        cancel.addActionListener(evt -> {
            stopRecording.run();
            dialog.dispose();
        });

        UIUtils.createWindowShell(dialog, "设置", null, root,
                () -> {
                    stopRecording.run();
                    dialog.dispose();
                }, false);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return restartRequired[0];
    }
}
