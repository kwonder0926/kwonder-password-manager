package com.kwonder;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatClientProperties;
import com.kwonder.desktop.GlobalHotkeyManager;
import com.kwonder.desktop.GuiSettings;
import com.kwonder.desktop.SingleInstanceActivator;
import com.kwonder.desktop.TrayManager;
import com.kwonder.model.CustomField;
import com.kwonder.model.EntryType;
import com.kwonder.model.PasswordEntry;
import com.kwonder.model.PasswordHistory;
import com.kwonder.storage.AppPaths;
import com.kwonder.storage.PasswordVaultService;
import com.kwonder.theme.ThemeManager;
import com.kwonder.theme.ThemeSettings;
import com.kwonder.theme.ThemeType;
import com.kwonder.ui.AboutDialog;
import com.kwonder.ui.CategorySidebarPanel;
import com.kwonder.ui.FontManager;
import com.kwonder.ui.HistoryPasswordDialog;
import com.kwonder.ui.SecurityHealthDialog;
import com.kwonder.ui.SettingsDialog;
import com.kwonder.ui.ThemeVectorIcon;
import com.kwonder.ui.UIUtils;
import com.kwonder.util.EncryptionUtil;
import com.kwonder.util.PasswordGeneratorUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 密码管理器主界面：认证与 Swing UI；条目持久化由 {@link PasswordVaultService}（SQLite + 字段加密）完成。
 */
public class PasswordManagerV2 extends JFrame {

    private static volatile PasswordManagerV2 INSTANCE;

    private static final int COL_INDEX = 0;
    private static final int COL_FAVORITE = 1;
    private static final int COL_SITE = 2;
    private static final int COL_URL = 3;
    private static final int COL_USERNAME = 4;
    private static final int COL_PASSWORD = 5;
    private static final int COL_NOTES = 6;
    private static final int COL_CREATED = 7;
    private static final int COL_MODIFIED = 8;
    private static final int COL_ID = 9;

    private JTable passwordTable;
    private DefaultTableModel tableModel;
    private JTextField searchField;
    private CategorySidebarPanel sidebarPanel;
    private JButton toggleSidebarButton;
    private JButton addButton, editButton, deleteButton;
    private JButton copyUsernameButton, copyPasswordButton, copyUrlButton, openUrlButton, moreCopyButton;
    private JButton generatePasswordButton, healthCheckButton;
    private JButton sortStatusButton;
    private JPopupMenu morePopupMenu;
    private JPopupMenu moreCopyPopupMenu;
    private JPopupMenu tablePopupMenu;
    private JDialog authDialog;
    private TrayManager trayManager;
    private volatile boolean unlocked;
    private boolean guiInitialized;
    private Timer mainWindowShowGuard;
    private List<PasswordEntry> passwords = new ArrayList<>();
    private List<String> categories = new ArrayList<>();
    private String masterPassword;
    private javax.crypto.SecretKey encryptionKey;
    private PasswordVaultService vault;
    private boolean showUsername = false;
    private final AtomicBoolean exitStarted = new AtomicBoolean(false);

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "lcd");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.dpiaware", "true");
        FlatLaf.setUseNativeWindowDecorations(true);
        UIUtils.installLookAndFeel();
        UIUtils.installGlobalFontDefaults();
        ThemeManager.apply(ThemeSettings.load());

        try {
            AppPaths.initialize();
        } catch (IOException e) {
            e.printStackTrace();
            System.exit(1);
        }

        // 在任何类触发 JNativeHook 加载前指定可写 native 目录
        GlobalHotkeyManager.configureNativeLibraryPath();

        GuiSettings guiSettings = GuiSettings.load();
        if (guiSettings.isSingleInstanceEnabled()) {
            if (!SingleInstanceActivator.tryAcquirePrimary(guiSettings.getActivationPort())) {
                System.exit(0);
            }
        }

        SwingUtilities.invokeLater(() -> new PasswordManagerV2());
    }

    public PasswordManagerV2() {
        INSTANCE = this;
        setType(Window.Type.NORMAL);
        initializeTray();
        initializeApp();
    }

    private void initializeTray() {
        trayManager = new TrayManager(
                this::restoreFromTray,
                this::lockVault,
                this::exitApplication,
                () -> unlocked);
        trayManager.install();
    }

    private void initializeApp() {
        if (Files.exists(AppPaths.configFile())) {
            showLoginDialog();
        } else {
            showSetupDialog();
        }
    }

    private void reloadFromVault() {
        if (vault == null) {
            passwords = new ArrayList<>();
            categories = new ArrayList<>();
            if (sidebarPanel != null) {
                sidebarPanel.updateData(passwords, categories);
            }
            return;
        }
        try {
            passwords = new ArrayList<>(vault.loadAll());
            categories = new ArrayList<>(vault.listCategories());
        } catch (SQLException e) {
            UIUtils.showMessage(this, "读取数据库失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            passwords = new ArrayList<>();
            categories = new ArrayList<>();
        }
        if (sidebarPanel != null) {
            sidebarPanel.updateData(passwords, categories);
        }
    }

    private void closeVaultQuietly() {
        if (vault != null) {
            try {
                vault.close();
            } catch (Exception ignored) {
                // ignore
            }
            vault = null;
        }
    }

    /**
     * 立刻隐藏窗口，资源清理放到后台并设置兜底超时，避免 SQLite/JNativeHook
     * 卡住 EDT 时出现“点关闭没反应”。
     */
    private void exitApplication() {
        if (!exitStarted.compareAndSet(false, true)) {
            return;
        }

        if (trayManager != null) {
            trayManager.dispose();
        }
        setVisible(false);
        dispose();

        Thread hotkeyShutdown = new Thread(
                GlobalHotkeyManager.get()::shutdown,
                "pw-manager-hotkey-shutdown");
        hotkeyShutdown.setDaemon(true);
        hotkeyShutdown.start();

        Thread cleanupThread = new Thread(() -> {
            SingleInstanceActivator.shutdown();
            closeVaultQuietly();
            System.exit(0);
        }, "pw-manager-exit-cleanup");
        cleanupThread.setDaemon(true);
        cleanupThread.start();

        Thread failSafeExit = new Thread(() -> {
            try {
                Thread.sleep(3000L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            System.exit(0);
        }, "pw-manager-exit-failsafe");
        failSafeExit.setDaemon(true);
        failSafeExit.start();
    }

    private boolean openVaultAfterUnlock() {
        try {
            closeVaultQuietly();
            vault = PasswordVaultService.open(encryptionKey);
            vault.migrateFromLegacyDatIfNeeded(encryptionKey);
            reloadFromVault();
            return true;
        } catch (Exception e) {
            UIUtils.showMessage(this, "无法打开数据库: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /**
     * 显示初始设置对话框
     */
    private void showSetupDialog() {
        // 不要用尚未显示的主窗口作为模态对话框 owner：
        // Windows 在对话框销毁时可能把 owner 恢复为“隐藏”，导致解锁后主窗口
        // 只创建了原生窗口却不可见，必须再次启动程序才能唤醒。
        JDialog setupDialog = new JDialog((Window) null, "创建密码库",
                Dialog.ModalityType.APPLICATION_MODAL);
        authDialog = setupDialog;
        UIUtils.setApplicationIcon(setupDialog);
        setupDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        installAuthDialogCloseGuard(setupDialog);
        setupDialog.setSize(520, 420);
        setupDialog.setLocationRelativeTo(null);

        JPanel panel = UIUtils.createDialogPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(24, 36, 22, 36));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(12, 10, 12, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("设置您的主密码");
        titleLabel.setIcon(UIUtils.createBrandIcon(36));
        titleLabel.setIconTextGap(11);
        titleLabel.setFont(UIUtils.TITLE_FONT.deriveFont(Font.BOLD, 20f));
        UIUtils.styleTitleLabel(titleLabel);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        panel.add(titleLabel, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel passwordLabel = new JLabel("主密码:");
        UIUtils.styleFormLabel(passwordLabel);
        panel.add(passwordLabel, gbc);

        JPasswordField passwordField = new JPasswordField(25);
        UIUtils.stylePasswordField(passwordField);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(passwordField, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel confirmLabel = new JLabel("确认密码:");
        UIUtils.styleFormLabel(confirmLabel);
        panel.add(confirmLabel, gbc);

        JPasswordField confirmField = new JPasswordField(25);
        UIUtils.stylePasswordField(confirmField);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(confirmField, gbc);

        JLabel strengthLabel = new JLabel("密码强度: 未输入");
        strengthLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(strengthLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);
        gbc.gridy = 3;
        gbc.gridx = 1;
        gbc.insets = new Insets(-5, 10, 10, 10);
        panel.add(strengthLabel, gbc);
        gbc.insets = new Insets(12, 10, 12, 10);
        
        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        JLabel hintLabel = new JLabel("<html><center>提示：主密码是访问所有数据的唯一凭证。<br><b>请务必牢记，丢失后无法找回！</b></center></html>");
        hintLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(hintLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(hintLabel, UIUtils.TextRole.MUTED);
        panel.add(hintLabel, gbc);

        passwordField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { updateStrength(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { updateStrength(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { updateStrength(); }

            private void updateStrength() {
                SwingUtilities.invokeLater(() -> {
                    String password = new String(passwordField.getPassword());
                    if (password.isEmpty()) {
                        strengthLabel.setText("密码强度: 未输入");
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);
                        return;
                    }
                    String strength = PasswordGeneratorUtil.evaluatePasswordStrength(password);
                    strengthLabel.setText("密码强度: " + strength);
                    if (strength.equals("强")) {
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.SUCCESS);
                    } else if (strength.equals("中")) {
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.WARNING);
                    } else {
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.DANGER);
                    }
                });
            }
        });

        JButton setupButton = UIUtils.createLargeButton("创建密码库", "primary");
        gbc.gridy = 5;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(20, 10, 10, 10);
        panel.add(setupButton, gbc);

        setupButton.addActionListener(e -> {
            String password = new String(passwordField.getPassword());
            String confirm = new String(confirmField.getPassword());

            if (password.length() < 6) {
                UIUtils.showMessage(this, "密码长度不能少于6位", "提示", JOptionPane.WARNING_MESSAGE);
                passwordField.requestFocus();
                return;
            }

            if (!password.equals(confirm)) {
                UIUtils.showMessage(this, "两次输入的密码不一致", "错误", JOptionPane.ERROR_MESSAGE);
                confirmField.setText("");
                confirmField.requestFocus();
                return;
            }

            masterPassword = password;
            encryptionKey = EncryptionUtil.generateKey(password);
            saveConfig();
            if (!openVaultAfterUnlock()) return;
            unlocked = true;
            setupDialog.dispose();
            authDialog = null;
        });

        UIUtils.createWindowShell(setupDialog, "创建密码库", null, panel,
                setupDialog::dispose, false);
        setupDialog.setSize(520, 420);
        setupDialog.setLocationRelativeTo(null);
        setupDialog.setVisible(true);

        if (masterPassword == null || !unlocked) {
            System.exit(0);
        }
        SwingUtilities.invokeLater(this::showMainWindowAfterAuthentication);
    }

    /**
     * 显示登录对话框
     */
    private void showLoginDialog() {
        // 同上：认证对话框使用独立的共享 owner，避免主窗口被模态对话框
        // 的销毁流程错误地恢复为隐藏状态。
        JDialog loginDialog = new JDialog((Window) null, "解锁密码库",
                Dialog.ModalityType.APPLICATION_MODAL);
        authDialog = loginDialog;
        UIUtils.setApplicationIcon(loginDialog);
        loginDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        installAuthDialogCloseGuard(loginDialog);
        loginDialog.setSize(500, 320);
        loginDialog.setLocationRelativeTo(null);

        JPanel panel = UIUtils.createDialogPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(28, 42, 24, 42));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("解锁密码库");
        titleLabel.setIcon(UIUtils.createBrandIcon(42));
        titleLabel.setIconTextGap(12);
        titleLabel.setFont(UIUtils.TITLE_FONT.deriveFont(Font.BOLD, 21f));
        UIUtils.styleTitleLabel(titleLabel);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        panel.add(titleLabel, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel passwordLabel = new JLabel("主密码:");
        UIUtils.styleFormLabel(passwordLabel);
        panel.add(passwordLabel, gbc);

        JPasswordField passwordField = new JPasswordField(25);
        UIUtils.stylePasswordField(passwordField);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(passwordField, gbc);

        JLabel passwordLengthLabel = new JLabel("0 个字符");
        passwordLengthLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(passwordLengthLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(passwordLengthLabel, UIUtils.TextRole.MUTED);
        gbc.gridy = 2;
        gbc.gridx = 1;
        gbc.insets = new Insets(-5, 10, 10, 10);
        panel.add(passwordLengthLabel, gbc);
        gbc.insets = new Insets(10, 10, 10, 10);

        passwordField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
            private void update() {
                SwingUtilities.invokeLater(() -> {
                    passwordLengthLabel.setText(passwordField.getPassword().length + " 个字符");
                });
            }
        });

        JButton loginButton = UIUtils.createLargeButton("解锁", "primary");
        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(15, 10, 5, 10);
        panel.add(loginButton, gbc);

        loginButton.addActionListener(e -> {
            String password = new String(passwordField.getPassword());
            if (verifyMasterPassword(password)) {
                masterPassword = password;
                encryptionKey = EncryptionUtil.generateKey(password);
                if (!openVaultAfterUnlock()) return;
                unlocked = true;
                loginDialog.dispose();
                authDialog = null;
            } else {
                UIUtils.showMessage(this, "主密码校验失败，请重试", "验证失败", JOptionPane.ERROR_MESSAGE);
                passwordField.setText("");
                passwordField.requestFocus();
            }
        });

        passwordField.addActionListener(e -> loginButton.doClick());

        UIUtils.createWindowShell(loginDialog, "解锁密码库", null, panel,
                loginDialog::dispose, false);
        loginDialog.setSize(500, 320);
        loginDialog.setLocationRelativeTo(null);
        loginDialog.setVisible(true);

        if (masterPassword == null || !unlocked) {
            System.exit(0);
        }
        SwingUtilities.invokeLater(this::showMainWindowAfterAuthentication);
    }

    private void installAuthDialogCloseGuard(JDialog dialog) {
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (!unlocked) {
                    if (trayManager != null) {
                        trayManager.dispose();
                    }
                    System.exit(0);
                }
            }
        });
    }

    /**
     * 认证对话框是完全模态的。必须在它彻底关闭后再显示主窗口，
     * 否则 Windows 可能仍把主窗口视为该模态对话框的隐藏所有者窗口，
     * 导致登录框消失后主界面没有出现在任务栏。
     */
    private void showMainWindowAfterAuthentication() {
        if (exitStarted.get() || !unlocked) {
            return;
        }
        try {
            if (!guiInitialized) {
                initializeGUI();
                guiInitialized = true;
            } else {
                updateTable();
            }
        } catch (Throwable ex) {
            // GUI 初始化期间任何异常都不能让程序陷入
            // “只剩托盘图标、永远无法打开窗口”的死锁状态
            System.err.println("[GUI] 主界面初始化出现异常（仍将尝试显示窗口）: " + ex);
            ex.printStackTrace();
        }
        setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
        setVisible(true);
        validate();
        toFront();
        requestFocus();
        setAlwaysOnTop(true);
        setAlwaysOnTop(false);
        repaint();
        if (trayManager != null) {
            trayManager.refreshMenuState();
        }

        // 主窗口首次映射完成后再强制置顶一次，避免 Windows 在模态窗口
        // 销毁过程中把所有者窗口留在隐藏状态。
        SwingUtilities.invokeLater(this::reassertMainWindowVisible);
        startMainWindowShowGuard();
    }

    private JLabel statusLabel;

    /**
     * 初始化主界面
     */
    private void initializeGUI() {
        setTitle("密码库");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1240, 760);
        setMinimumSize(new Dimension(1060, 640));
        setLocationRelativeTo(null);
        UIUtils.setApplicationIcon(this);

        JPanel contentPanel = UIUtils.createPanel(new BorderLayout(0, 10));
        contentPanel.setBorder(new EmptyBorder(12, 18, 10, 18));

        JPanel topPanel = createTopPanel();
        contentPanel.add(topPanel, BorderLayout.NORTH);

        sidebarPanel = createCategorySidebar();
        sidebarPanel.setVisible(!GuiSettings.load().isSidebarCollapsed());
        sidebarPanel.updateData(passwords, categories);

        JPanel tablePanel = createTablePanel();
        JPanel centerPanel = UIUtils.createPanel(new BorderLayout(10, 0));
        centerPanel.add(sidebarPanel, BorderLayout.WEST);
        centerPanel.add(tablePanel, BorderLayout.CENTER);
        contentPanel.add(centerPanel, BorderLayout.CENTER);

        JPanel bottomPanel = createBottomPanel();
        contentPanel.add(bottomPanel, BorderLayout.SOUTH);

        JPanel bodyPanel = UIUtils.createPanel(new BorderLayout(0, 0));
        bodyPanel.add(contentPanel, BorderLayout.CENTER);

        JPanel statusBar = UIUtils.createPanel(new BorderLayout());
        statusBar.setPreferredSize(new Dimension(0, 29));
        statusLabel = new JLabel("0 条记录");
        statusLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(statusLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(statusLabel, UIUtils.TextRole.MUTED);
        statusLabel.setBorder(new EmptyBorder(0, 19, 0, 0));
        statusBar.add(statusLabel, BorderLayout.WEST);
        JLabel securityLabel = new JLabel("仅存本机  ·  加密保险库");
        securityLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(securityLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(securityLabel, UIUtils.TextRole.MUTED);
        securityLabel.setBorder(new EmptyBorder(0, 0, 0, 19));
        statusBar.add(securityLabel, BorderLayout.EAST);
        bodyPanel.add(statusBar, BorderLayout.SOUTH);

        UIUtils.createWindowShell(this, "密码库", null, bodyPanel,
                this::handleMainWindowClosing, true);

        passwordTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateStatusLabel(passwordTable.getRowCount());
                updateActionAvailability();
            }
        });
        installMainShortcuts();

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                handleMainWindowClosing();
            }
        });

        // 添加 ESC 键最小化功能
        JRootPane rootPane = getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "minimizeWindow");
        rootPane.getActionMap().put("minimizeWindow", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setState(JFrame.ICONIFIED);
            }
        });

        updateTable();
        registerGlobalHotkeyAsync();
    }

    /**
     * 全局快捷键（JNativeHook）的注册绝不能阻塞或拖垮 EDT：
     * 在管理员上下文或安全软件拦截下，registerNativeHook() 可能长时间阻塞
     * 或抛出 native 错误，若发生在 EDT 上会导致主窗口永远无法显示，
     * 只剩托盘图标且无法恢复。因此放到独立线程执行。
     */
    private void registerGlobalHotkeyAsync() {
        Thread t = new Thread(() -> {
            try {
                refreshGlobalHotkey();
            } catch (Throwable ex) {
                System.err.println("[Hotkey] 全局快捷键初始化失败（已忽略）: " + ex);
            }
        }, "pw-manager-hotkey-init");
        t.setDaemon(true);
        t.start();
    }

    private JPopupMenu createOverflowMenu() {
        JPopupMenu menu = new JPopupMenu();
        morePopupMenu = menu;
        ThemeManager.registerThemeAwarePopup(menu);

        JMenu themeMenu = new JMenu("切换皮肤主题");
        JPopupMenu themePopupMenu = themeMenu.getPopupMenu();
        ThemeManager.registerThemeAwarePopup(themePopupMenu);
        ButtonGroup themeGroup = new ButtonGroup();
        Map<ThemeType, JRadioButtonMenuItem> themeItems = new EnumMap<>(ThemeType.class);
        for (ThemeType themeType : ThemeType.values()) {
            JRadioButtonMenuItem themeItem =
                    new JRadioButtonMenuItem(themeType.getDisplayName());
            themeItem.setSelected(themeType == ThemeManager.currentTheme());
            themeGroup.add(themeItem);
            themeItems.put(themeType, themeItem);
            themeItem.addActionListener(e -> {
                ThemeManager.apply(themeType, this);
                ThemeSettings.save(themeType);
                if (trayManager != null) {
                    trayManager.refreshIcon();
                    trayManager.refreshMenuState();
                }
                SwingUtilities.updateComponentTreeUI(morePopupMenu);
                SwingUtilities.updateComponentTreeUI(themePopupMenu);
                morePopupMenu.pack();
                themePopupMenu.pack();
                morePopupMenu.repaint();
                themePopupMenu.repaint();
            });
            themeMenu.add(themeItem);
        }
        themeMenu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                JRadioButtonMenuItem current =
                        themeItems.get(ThemeManager.currentTheme());
                if (current != null) {
                    current.setSelected(true);
                }
            }

            @Override
            public void menuDeselected(MenuEvent e) {
            }

            @Override
            public void menuCanceled(MenuEvent e) {
            }
        });
        menu.add(themeMenu);
        menu.addSeparator();

        JMenuItem lockItem = new JMenuItem("锁定密码库");
        lockItem.addActionListener(e -> lockVault());
        menu.add(lockItem);

        JMenuItem changeMasterPwItem = new JMenuItem("修改主密码…");
        changeMasterPwItem.addActionListener(e -> showChangeMasterPasswordDialog());
        menu.add(changeMasterPwItem);
        menu.addSeparator();

        JMenuItem healthItem = new JMenuItem("安全体检…");
        healthItem.addActionListener(e -> showSecurityHealthDialog());
        menu.add(healthItem);

        JMenuItem importItem = new JMenuItem("导入…");
        importItem.addActionListener(e -> importPasswords());
        menu.add(importItem);

        JMenuItem exportItem = new JMenuItem("导出…");
        exportItem.addActionListener(e -> exportPasswords());
        menu.add(exportItem);

        JMenuItem backupItem = new JMenuItem("备份保险库…");
        backupItem.addActionListener(e -> backupDatabase());
        menu.add(backupItem);

        JMenuItem settingsItem = new JMenuItem("设置…");
        settingsItem.addActionListener(e -> {
            if (SettingsDialog.showDialog(this)) {
                UIUtils.showMessage(this,
                        "单实例模式与唤醒端口的修改将在下次启动程序时生效。",
                        "提示",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });
        menu.add(settingsItem);
        menu.addSeparator();

        JMenuItem aboutItem = new JMenuItem("关于可豌豆密码库");
        aboutItem.addActionListener(e -> AboutDialog.show(this));
        menu.add(aboutItem);

        JMenuItem exitItem = new JMenuItem("退出");
        exitItem.addActionListener(e -> exitApplication());
        menu.add(exitItem);
        return menu;
    }

    private void handleMainWindowClosing() {
        GuiSettings settings = GuiSettings.load();
        if (settings.isMinimizeToTrayOnClose()
                && trayManager != null
                && trayManager.isInstalled()) {
            hideToTray();
            return;
        }
        exitApplication();
    }

    private void hideToTray() {
        if (mainWindowShowGuard != null) {
            mainWindowShowGuard.stop();
        }
        setVisible(false);
        if (trayManager != null) {
            trayManager.refreshMenuState();
        }
    }

    private void refreshGlobalHotkey() {
        GlobalHotkeyManager.get().apply(this, GuiSettings.load(),
                PasswordManagerV2::toggleWindowFromHotkey);
    }

    public static void toggleWindowFromHotkey() {
        PasswordManagerV2 app = INSTANCE;
        if (app == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (app.exitStarted.get()) {
                return;
            }
            if (!app.unlocked) {
                app.bringAuthDialogToFront();
                return;
            }
            boolean isVisible = app.isVisible();
            boolean isMinimized = (app.getExtendedState() & JFrame.ICONIFIED) != 0;
            boolean isActive = app.isActive();
            if (!isVisible || isMinimized || !isActive) {
                app.bringMainFrameToFront();
            } else {
                GuiSettings settings = GuiSettings.load();
                if (settings.isMinimizeToTrayOnClose()
                        && app.trayManager != null
                        && app.trayManager.isInstalled()) {
                    app.hideToTray();
                } else {
                    app.setExtendedState(app.getExtendedState() | JFrame.ICONIFIED);
                }
            }
        });
    }

    private void lockVault() {
        if (!unlocked) {
            return;
        }
        unlocked = false;
        setVisible(false);
        closeVaultQuietly();
        masterPassword = null;
        encryptionKey = null;
        if (trayManager != null) {
            trayManager.refreshMenuState();
        }
        showLoginDialog();
    }

    private void restoreFromTray() {
        SwingUtilities.invokeLater(() -> {
            if (exitStarted.get()) {
                return;
            }
            if (unlocked) {
                bringMainFrameToFront();
            } else {
                bringAuthDialogToFront();
            }
        });
    }

    public static boolean isUnlocked() {
        PasswordManagerV2 app = INSTANCE;
        return app != null && app.unlocked;
    }

    public static void raiseToFrontIfRunning() {
        PasswordManagerV2 app = INSTANCE;
        if (app == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (app.unlocked) {
                app.bringMainFrameToFront();
            } else {
                app.bringAuthDialogToFront();
            }
        });
    }

    private void bringMainFrameToFront() {
        if (exitStarted.get() || !unlocked) {
            return;
        }
        if (!guiInitialized || !isDisplayable() || !isVisible()) {
            showMainWindowAfterAuthentication();
            return;
        }
        reassertMainWindowVisible();
    }

    private void startMainWindowShowGuard() {
        if (mainWindowShowGuard != null) {
            mainWindowShowGuard.stop();
        }
        int[] remainingChecks = {8};
        Timer guard = new Timer(200, null);
        guard.addActionListener(event -> {
            remainingChecks[0]--;
            if (exitStarted.get() || !unlocked || remainingChecks[0] <= 0) {
                guard.stop();
                return;
            }
            if (!isDisplayable() || !isVisible()) {
                reassertMainWindowVisible();
            }
        });
        mainWindowShowGuard = guard;
        guard.start();
    }

    private void reassertMainWindowVisible() {
        if (exitStarted.get() || !unlocked) {
            return;
        }
        setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
        setVisible(true);
        validate();
        toFront();
        requestFocus();
        setAlwaysOnTop(true);
        setAlwaysOnTop(false);
        repaint();
    }

    private void bringAuthDialogToFront() {
        JDialog dialog = authDialog;
        if (dialog == null || !dialog.isDisplayable()) {
            return;
        }
        if (!dialog.isVisible()) {
            dialog.setVisible(true);
        }
        dialog.toFront();
        dialog.requestFocus();
        dialog.setAlwaysOnTop(true);
        dialog.setAlwaysOnTop(false);
        dialog.repaint();
    }

    private JPanel createTopPanel() {
        JPanel panel = UIUtils.createToolbarPanel(new BorderLayout(12, 0));
        panel.setPreferredSize(new Dimension(0, 42));

        JPanel searchCluster = UIUtils.createPanel(new FlowLayout(FlowLayout.LEFT, 9, 4));

        toggleSidebarButton = UIUtils.createIconButton(
                ThemeVectorIcon.sidebar(17), "折叠/展开分类栏");
        toggleSidebarButton.setToolTipText("折叠或展开左侧分类栏");
        toggleSidebarButton.setPreferredSize(new Dimension(36, 34));
        toggleSidebarButton.addActionListener(e -> toggleSidebar());
        searchCluster.add(toggleSidebarButton);

        searchField = new JTextField(26);
        UIUtils.styleSearchField(searchField);
        searchField.setPreferredSize(new Dimension(340, 34));
        searchField.setToolTipText("搜索网站、用户名、链接或备注（Ctrl+F）");
        searchField.addActionListener(e -> searchPasswords());
        searchCluster.add(searchField);

        sortStatusButton = UIUtils.createStandardButton("排序：默认顺序");
        sortStatusButton.setToolTipText("点击任意表头进行单列排序；点击此按钮可清除排序");
        sortStatusButton.addActionListener(e -> clearTableSort());
        searchCluster.add(sortStatusButton);
        panel.add(searchCluster, BorderLayout.CENTER);

        JPanel actions = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));

        JButton moreButton = UIUtils.createIconButton(
                ThemeVectorIcon.more(18), "更多操作");
        moreButton.setToolTipText("更多操作");
        JPopupMenu overflowMenu = createOverflowMenu();
        moreButton.addActionListener(e -> overflowMenu.show(moreButton,
                moreButton.getWidth() - overflowMenu.getPreferredSize().width,
                moreButton.getHeight() + 4));
        actions.add(moreButton);

        addButton = UIUtils.createPrimaryButton("＋  新增");
        addButton.setFont(UIUtils.UNIFIED_FONT.deriveFont(Font.BOLD));
        addButton.setPreferredSize(new Dimension(100, 34));
        addButton.setToolTipText("添加一条新的密码记录（Ctrl+N）");
        addButton.addActionListener(e -> showPasswordDialog(null));
        actions.add(addButton);
        panel.add(actions, BorderLayout.EAST);

        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { searchPasswords(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { searchPasswords(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { searchPasswords(); }
        });

        return panel;
    }

    private CategorySidebarPanel createCategorySidebar() {
        return new CategorySidebarPanel(
                selection -> updateTable(),
                name -> {
                    try {
                        vault.addCategory(name);
                        reloadFromVault();
                        showStatusFeedback("已新建分类：" + name);
                    } catch (SQLException ex) {
                        UIUtils.showMessage(this, "新建分类失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                    }
                },
                (oldName, newName) -> {
                    try {
                        vault.renameCategory(oldName, newName);
                        boolean wasSelected = sidebarPanel != null
                                && sidebarPanel.getSelection().kind() == CategorySidebarPanel.FilterKind.CATEGORY
                                && oldName.equals(sidebarPanel.getSelection().categoryName());
                        reloadFromVault();
                        if (wasSelected) {
                            sidebarPanel.setSelection(new CategorySidebarPanel.FilterSelection(
                                    CategorySidebarPanel.FilterKind.CATEGORY, newName));
                        }
                        updateTable();
                        showStatusFeedback("分类已重命名为：" + newName);
                    } catch (SQLException ex) {
                        UIUtils.showMessage(this, "重命名分类失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                    }
                },
                category -> {
                    try {
                        vault.deleteCategory(category);
                        reloadFromVault();
                        updateTable();
                        showStatusFeedback("已删除分类，相关记录已归入“未分类”");
                    } catch (SQLException ex) {
                        UIUtils.showMessage(this, "删除分类失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                    }
                }
        );
    }

    private void toggleSidebar() {
        if (sidebarPanel == null) {
            return;
        }
        boolean nextVisible = !sidebarPanel.isVisible();
        sidebarPanel.setVisible(nextVisible);
        GuiSettings settings = GuiSettings.load();
        settings.setSidebarCollapsed(!nextVisible);
        try {
            settings.save();
        } catch (IOException ex) {
            System.err.println("保存侧边栏状态失败: " + ex.getMessage());
        }
        revalidate();
        repaint();
    }

    private JPanel createTablePanel() {
        JPanel panel = UIUtils.createCardPanel(new BorderLayout());

        String[] columns = {"序号", "★", "网站/应用", "URL", "用户名", "密码", "备注", "创建时间", "修改时间", "ID"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == COL_INDEX || columnIndex == COL_ID) return Long.class;
                if (columnIndex == COL_FAVORITE) return Boolean.class;
                return String.class;
            }
        };

        passwordTable = new JTable(tableModel);
        UIUtils.applyFont(passwordTable, FontManager.Role.BODY);
        ThemeManager.configureTable(passwordTable);
        passwordTable.setFillsViewportHeight(true);
        passwordTable.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        // 自定义表头渲染，为用户名列添加切换图标
        passwordTable.getTableHeader().setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                label.setOpaque(true);
                label.setHorizontalAlignment(JLabel.CENTER);

                int modelColumn = table.convertColumnIndexToModel(column);
                boolean unsortable = modelColumn == COL_PASSWORD || modelColumn == COL_FAVORITE;
                label.setCursor(unsortable
                        ? Cursor.getDefaultCursor()
                        : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                javax.swing.SortOrder sortOrder = null;
                RowSorter.SortKey userKey = currentUserSortKey(table.getRowSorter());
                if (userKey != null && userKey.getColumn() == modelColumn) {
                    sortOrder = userKey.getSortOrder();
                }
                String title = String.valueOf(value);
                boolean activeSort = sortOrder != null;
                Font headerFont = FontManager.tableHeaderFont();
                label.setFont(activeSort && !headerFont.isBold()
                        ? headerFont.deriveFont(Font.BOLD) : headerFont);
                label.setForeground(UIUtils.sortHeaderForeground(activeSort));
                label.setBackground(UIUtils.sortHeaderBackground(activeSort));
                int rightBorder = ThemeManager.isClassicTheme() ? 1 : 0;
                label.setBorder(BorderFactory.createMatteBorder(
                        0, 0, 1, rightBorder, UIManager.getColor("TableHeader.separatorColor")));
                if (modelColumn == COL_USERNAME) {
                    String icon = showUsername ? "○" : "●";
                    title += " " + icon;
                }
                if (sortOrder == javax.swing.SortOrder.ASCENDING) {
                    title += "  ↑";
                    label.setToolTipText("当前按“" + value + "”升序排列（收藏始终置顶）");
                } else if (sortOrder == javax.swing.SortOrder.DESCENDING) {
                    title += "  ↓";
                    label.setToolTipText("当前按“" + value + "”降序排列（收藏始终置顶）");
                } else {
                    label.setToolTipText(null);
                }
                if (modelColumn == COL_PASSWORD) {
                    label.setToolTipText("密码列仅用于显示，不参与排序");
                } else if (modelColumn == COL_FAVORITE) {
                    label.setToolTipText("单击星标切换收藏；收藏记录始终置顶");
                }
                label.setText(title);
                return label;
            }
        });

        // 收藏列始终作为第一排序键 DESC，用户单列三态排序作第二排序键
        javax.swing.table.TableRowSorter<DefaultTableModel> sorter = new javax.swing.table.TableRowSorter<DefaultTableModel>(tableModel) {
            @Override
            public void toggleSortOrder(int column) {
                if (column == COL_FAVORITE || column == COL_PASSWORD || column == COL_ID) {
                    return;
                }
                JTableHeader header = passwordTable.getTableHeader();
                Point p = header.getMousePosition();
                if (p != null) {
                    int viewCol = header.columnAtPoint(p);
                    if (viewCol >= 0) {
                        int modelCol = passwordTable.convertColumnIndexToModel(viewCol);
                        if (modelCol == COL_USERNAME) {
                            Rectangle rect = header.getHeaderRect(viewCol);
                            if (p.x - rect.x > rect.width - 45) {
                                return;
                            }
                        }
                    }
                }

                SortKey current = currentUserSortKey(this);
                if (current != null && current.getColumn() == column) {
                    if (current.getSortOrder() == SortOrder.DESCENDING) {
                        setSortKeys(List.of(new SortKey(COL_FAVORITE, SortOrder.DESCENDING)));
                        return;
                    }
                    if (current.getSortOrder() == SortOrder.ASCENDING) {
                        setSortKeys(List.of(
                                new SortKey(COL_FAVORITE, SortOrder.DESCENDING),
                                new SortKey(column, SortOrder.DESCENDING)));
                        return;
                    }
                }
                setSortKeys(List.of(
                        new SortKey(COL_FAVORITE, SortOrder.DESCENDING),
                        new SortKey(column, SortOrder.ASCENDING)));
            }
        };
        sorter.setSortsOnUpdates(true);
        sorter.setSortable(COL_PASSWORD, false);
        sorter.setSortable(COL_ID, false);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(COL_FAVORITE, SortOrder.DESCENDING)));
        passwordTable.setRowSorter(sorter);
        sorter.addRowSorterListener(e -> {
            passwordTable.getTableHeader().repaint();
            updateSortIndicator();
            persistTableSort();
        });
        restoreTableSort();

        // 监听表头点击（仅处理用户名显示切换逻辑）
        passwordTable.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int viewCol = passwordTable.getTableHeader().columnAtPoint(e.getPoint());
                if (viewCol < 0) return;
                int modelCol = passwordTable.convertColumnIndexToModel(viewCol);

                if (modelCol == COL_USERNAME) {
                    Rectangle rect = passwordTable.getTableHeader().getHeaderRect(viewCol);
                    if (e.getX() - rect.x > rect.width - 45) {
                        showUsername = !showUsername;
                        passwordTable.getTableHeader().repaint();
                        updateTable();
                    }
                }
            }
        });

        passwordTable.getTableHeader().setOpaque(true);
        passwordTable.getTableHeader().setPreferredSize(
                new Dimension(0, ThemeManager.themeHeaderHeight()));
        passwordTable.getTableHeader().setReorderingAllowed(false);
        passwordTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        PaddingCellRenderer paddingRenderer = new PaddingCellRenderer();
        TableColumnModel columnModel = passwordTable.getColumnModel();
        for (int i = 0; i < columnModel.getColumnCount(); i++) {
            columnModel.getColumn(i).setCellRenderer(paddingRenderer);
        }

        columnModel.getColumn(COL_INDEX).setPreferredWidth(46);
        columnModel.getColumn(COL_INDEX).setMaxWidth(60);
        columnModel.getColumn(COL_INDEX).setCellRenderer(new PaddingCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                setText(String.valueOf(row + 1));
                return this;
            }
        });

        columnModel.getColumn(COL_FAVORITE).setPreferredWidth(38);
        columnModel.getColumn(COL_FAVORITE).setMinWidth(34);
        columnModel.getColumn(COL_FAVORITE).setMaxWidth(48);
        columnModel.getColumn(COL_FAVORITE).setCellRenderer(new FavoriteCellRenderer());

        columnModel.getColumn(COL_SITE).setPreferredWidth(140);
        columnModel.getColumn(COL_URL).setPreferredWidth(190);
        columnModel.getColumn(COL_USERNAME).setPreferredWidth(120);
        columnModel.getColumn(COL_PASSWORD).setMinWidth(105);
        columnModel.getColumn(COL_PASSWORD).setPreferredWidth(115);
        columnModel.getColumn(COL_NOTES).setPreferredWidth(160);
        columnModel.getColumn(COL_CREATED).setPreferredWidth(145);
        columnModel.getColumn(COL_MODIFIED).setPreferredWidth(145);

        columnModel.getColumn(COL_PASSWORD).setCellRenderer(new PasswordCellRenderer());
        columnModel.removeColumn(columnModel.getColumn(COL_ID));

        tablePopupMenu = createTableContextMenu();
        passwordTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewRow = passwordTable.rowAtPoint(e.getPoint());
                int viewCol = passwordTable.columnAtPoint(e.getPoint());
                if (viewRow >= 0 && viewCol >= 0
                        && passwordTable.convertColumnIndexToModel(viewCol) == COL_FAVORITE) {
                    return;
                }
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    editSelectedPassword();
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                handleTableMouse(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    showTableContextMenu(e);
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(passwordTable);
        scrollPane.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                passwordTable.clearSelection();
            }
        });

        panel.add(scrollPane, BorderLayout.CENTER);
        updateSortIndicator();

        return panel;
    }

    private void handleTableMouse(MouseEvent e) {
        int viewRow = passwordTable.rowAtPoint(e.getPoint());
        if (viewRow == -1) {
            passwordTable.clearSelection();
            return;
        }
        if (e.isPopupTrigger()) {
            showTableContextMenu(e);
            return;
        }
        if (SwingUtilities.isLeftMouseButton(e)) {
            int viewCol = passwordTable.columnAtPoint(e.getPoint());
            if (viewCol >= 0 && passwordTable.convertColumnIndexToModel(viewCol) == COL_FAVORITE) {
                toggleFavoriteAtViewRow(viewRow);
            }
        }
    }

    private void toggleFavoriteAtViewRow(int viewRow) {
        int modelRow = passwordTable.convertRowIndexToModel(viewRow);
        long id = parseIdFromModelRow(modelRow);
        if (id <= 0) {
            return;
        }
        PasswordEntry entry = findPasswordEntryById(id);
        if (entry == null) {
            return;
        }
        boolean nextFav = !entry.isFavorite();
        try {
            vault.setFavorite(entry.getId(), nextFav);
            entry.setFavorite(nextFav);
            tableModel.setValueAt(nextFav, modelRow, COL_FAVORITE);
            if (sidebarPanel != null) {
                sidebarPanel.updateData(passwords, categories);
            }
            if (sidebarPanel != null
                    && sidebarPanel.getSelection().kind() == CategorySidebarPanel.FilterKind.FAVORITES
                    && !nextFav) {
                updateTable();
            }
            showStatusFeedback(nextFav ? "已收藏并置顶" : "已取消收藏");
        } catch (SQLException ex) {
            UIUtils.showMessage(this, "更新收藏状态失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JPopupMenu createTableContextMenu() {
        JPopupMenu menu = new JPopupMenu();
        ThemeManager.registerThemeAwarePopup(menu);
        return menu;
    }

    private void showTableContextMenu(MouseEvent e) {
        int viewRow = passwordTable.rowAtPoint(e.getPoint());
        if (viewRow < 0) {
            return;
        }
        if (!passwordTable.isRowSelected(viewRow)) {
            passwordTable.setRowSelectionInterval(viewRow, viewRow);
        }
        PasswordEntry selected = getSelectedEntry();
        boolean single = passwordTable.getSelectedRowCount() == 1 && selected != null;
        EntryType type = selected != null ? selected.getEntryType() : EntryType.WEBSITE;

        tablePopupMenu.removeAll();
        JMenuItem openItem = new JMenuItem("打开网址");
        openItem.setEnabled(single && !nz(selected.getUrl()).isBlank());
        openItem.addActionListener(ev -> openSelectedUrl());
        tablePopupMenu.add(openItem);
        tablePopupMenu.addSeparator();

        JMenuItem copyPwItem = new JMenuItem(type.getCopyPasswordLabel());
        copyPwItem.setEnabled(single);
        copyPwItem.addActionListener(ev -> copyPassword());
        tablePopupMenu.add(copyPwItem);

        JMenuItem copyUserItem = new JMenuItem(type.getCopyUsernameLabel());
        copyUserItem.setEnabled(single);
        copyUserItem.addActionListener(ev -> copyUsername());
        tablePopupMenu.add(copyUserItem);

        JMenuItem copyUrlItem = new JMenuItem(type.getCopyUrlLabel());
        copyUrlItem.setEnabled(single);
        copyUrlItem.addActionListener(ev -> copyUrl());
        tablePopupMenu.add(copyUrlItem);

        tablePopupMenu.addSeparator();
        JMenuItem favItem = new JMenuItem(single && selected.isFavorite() ? "取消收藏" : "收藏置顶");
        favItem.setEnabled(single);
        favItem.addActionListener(ev -> toggleFavoriteAtViewRow(passwordTable.getSelectedRow()));
        tablePopupMenu.add(favItem);

        JMenuItem editItem = new JMenuItem("编辑记录");
        editItem.setEnabled(single);
        editItem.addActionListener(ev -> editSelectedPassword());
        tablePopupMenu.add(editItem);

        JMenuItem deleteItem = new JMenuItem("删除");
        deleteItem.setEnabled(passwordTable.getSelectedRowCount() > 0);
        deleteItem.addActionListener(ev -> deleteSelectedPassword());
        tablePopupMenu.add(deleteItem);

        tablePopupMenu.show(passwordTable, e.getX(), e.getY());
    }

    private RowSorter.SortKey currentUserSortKey(RowSorter<?> sorter) {
        if (sorter == null) {
            return null;
        }
        for (RowSorter.SortKey key : sorter.getSortKeys()) {
            if (key.getColumn() != COL_FAVORITE) {
                return key;
            }
        }
        return null;
    }

    private void updateSortIndicator() {
        if (sortStatusButton == null || passwordTable == null) return;
        RowSorter.SortKey key = currentUserSortKey(passwordTable.getRowSorter());
        if (key == null) {
            sortStatusButton.setText("排序：默认（收藏置顶）");
            sortStatusButton.setToolTipText("当前为默认顺序：收藏置顶 + 创建时间倒序；点击表头可进行单列排序");
            return;
        }
        int modelColumn = key.getColumn();
        if (modelColumn < 0 || modelColumn >= tableModel.getColumnCount()) return;
        String direction = key.getSortOrder() == SortOrder.DESCENDING ? "↓" : "↑";
        sortStatusButton.setText("排序：" + tableModel.getColumnName(modelColumn) + " " + direction);
        sortStatusButton.setToolTipText("当前按“" + tableModel.getColumnName(modelColumn)
                + "”排序（收藏始终置顶）；点击此提示可清除排序");
    }

    private void restoreTableSort() {
        if (passwordTable == null || passwordTable.getRowSorter() == null) {
            return;
        }
        GuiSettings settings = GuiSettings.load();
        int column = settings.getTableSortColumn();
        javax.swing.SortOrder order = parseTableSortOrder(settings.getTableSortOrder());
        if (column <= COL_FAVORITE || column == COL_PASSWORD || column >= COL_ID
                || order == null) {
            passwordTable.getRowSorter().setSortKeys(
                    List.of(new RowSorter.SortKey(COL_FAVORITE, SortOrder.DESCENDING)));
            return;
        }
        passwordTable.getRowSorter().setSortKeys(List.of(
                new RowSorter.SortKey(COL_FAVORITE, SortOrder.DESCENDING),
                new RowSorter.SortKey(column, order)));
    }

    private void persistTableSort() {
        GuiSettings settings = GuiSettings.load();
        RowSorter.SortKey key = currentUserSortKey(
                passwordTable == null ? null : passwordTable.getRowSorter());
        if (key == null) {
            settings.setTableSortColumn(-1);
            settings.setTableSortOrder("NONE");
        } else {
            settings.setTableSortColumn(key.getColumn());
            settings.setTableSortOrder(key.getSortOrder().name());
        }
        try {
            settings.save();
        } catch (IOException e) {
            System.err.println("保存表格排序失败: " + e.getMessage());
        }
    }

    private static javax.swing.SortOrder parseTableSortOrder(String value) {
        if ("ASCENDING".equalsIgnoreCase(value)) {
            return javax.swing.SortOrder.ASCENDING;
        }
        if ("DESCENDING".equalsIgnoreCase(value)) {
            return javax.swing.SortOrder.DESCENDING;
        }
        return null;
    }

    private void clearTableSort() {
        if (passwordTable == null || passwordTable.getRowSorter() == null) return;
        passwordTable.getRowSorter().setSortKeys(
                List.of(new RowSorter.SortKey(COL_FAVORITE, SortOrder.DESCENDING)));
        passwordTable.getTableHeader().repaint();
        updateSortIndicator();
    }

    private JPanel createBottomPanel() {
        JPanel panel = UIUtils.createToolbarPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(7, 10, 7, 10));

        editButton = UIUtils.createStandardButton("编辑");
        editButton.setToolTipText("修改选中的记录（双击行或 Ctrl+E）");
        deleteButton = UIUtils.createDangerButton("删除");
        deleteButton.setToolTipText("删除选中的一条或多条记录（Delete）");
        copyUsernameButton = UIUtils.createStandardButton("复制用户名");
        copyUsernameButton.setToolTipText("将选中行的用户名/账号复制到剪贴板");
        copyPasswordButton = UIUtils.createPrimaryButton("复制密码");
        copyPasswordButton.setIcon(ThemeVectorIcon.copy(14));
        copyPasswordButton.setIconTextGap(6);
        copyPasswordButton.setFont(UIUtils.UNIFIED_FONT.deriveFont(Font.BOLD));
        copyPasswordButton.setToolTipText("最常用：将选中行的密码或 API Key 复制到剪贴板");
        copyUrlButton = UIUtils.createStandardButton("复制链接");
        copyUrlButton.setToolTipText("将选中行的 URL / Base URL 复制到剪贴板");
        openUrlButton = UIUtils.createStandardButton("打开网址");
        openUrlButton.setIcon(ThemeVectorIcon.externalLink(13));
        openUrlButton.setIconTextGap(5);
        openUrlButton.setToolTipText("使用默认浏览器打开当前记录的网址");
        moreCopyButton = UIUtils.createStandardButton("更多复制");
        moreCopyButton.setIcon(ThemeVectorIcon.chevronDown(12));
        moreCopyButton.setHorizontalTextPosition(SwingConstants.LEFT);
        moreCopyButton.setIconTextGap(4);
        moreCopyButton.setToolTipText("复制当前记录的自定义字段");
        moreCopyPopupMenu = new JPopupMenu();
        ThemeManager.registerThemeAwarePopup(moreCopyPopupMenu);
        generatePasswordButton = UIUtils.createStandardButton("密码生成器");
        generatePasswordButton.setToolTipText("打开密码生成工具（Ctrl+G）");
        healthCheckButton = UIUtils.createStandardButton("安全体检");
        healthCheckButton.setIcon(ThemeVectorIcon.shield(14));
        healthCheckButton.setIconTextGap(5);
        healthCheckButton.setToolTipText("检查弱密码、重复密码与超过 180 天未更新的记录");

        editButton.addActionListener(e -> editSelectedPassword());
        deleteButton.addActionListener(e -> deleteSelectedPassword());
        copyUsernameButton.addActionListener(e -> copyUsername());
        copyPasswordButton.addActionListener(e -> copyPassword());
        copyUrlButton.addActionListener(e -> copyUrl());
        openUrlButton.addActionListener(e -> openSelectedUrl());
        moreCopyButton.addActionListener(e -> showMoreCopyMenu());
        generatePasswordButton.addActionListener(e -> showPasswordGenerator());
        healthCheckButton.addActionListener(e -> showSecurityHealthDialog());

        configureBottomButton(editButton, 12);
        configureBottomButton(deleteButton, 12);
        configureBottomButton(copyUsernameButton, 12);
        configureBottomButton(copyPasswordButton, 16);
        configureBottomButton(copyUrlButton, 12);
        configureBottomButton(openUrlButton, 12);
        configureBottomButton(moreCopyButton, 12);
        configureBottomButton(generatePasswordButton, 12);
        configureBottomButton(healthCheckButton, 12);

        JPanel leftActions = UIUtils.createPanel(null);
        leftActions.setLayout(new BoxLayout(leftActions, BoxLayout.X_AXIS));
        leftActions.add(editButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(deleteButton);
        leftActions.add(Box.createHorizontalStrut(10));
        leftActions.add(createToolbarDivider());
        leftActions.add(Box.createHorizontalStrut(10));
        leftActions.add(copyUsernameButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(copyPasswordButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(copyUrlButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(openUrlButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(moreCopyButton);
        leftActions.add(Box.createHorizontalStrut(10));
        leftActions.add(createToolbarDivider());
        leftActions.add(Box.createHorizontalStrut(10));
        leftActions.add(generatePasswordButton);
        leftActions.add(Box.createHorizontalStrut(6));
        leftActions.add(healthCheckButton);
        leftActions.add(Box.createHorizontalGlue());

        panel.add(leftActions, BorderLayout.CENTER);
        updateActionAvailability();

        return panel;
    }

    private void showMoreCopyMenu() {
        PasswordEntry entry = getSelectedEntry();
        if (entry == null || entry.getCustomFields().isEmpty()) {
            return;
        }
        moreCopyPopupMenu.removeAll();
        for (CustomField field : entry.getCustomFields()) {
            String name = field.getName().isBlank() ? "未命名字段" : field.getName();
            String preview = field.isSensitive() ? " (已脱敏)" : "";
            JMenuItem item = new JMenuItem("复制 " + name + preview);
            item.addActionListener(e -> {
                copyToClipboard(nz(field.getValue()));
                showStatusFeedback(name + " 已复制到剪贴板");
            });
            moreCopyPopupMenu.add(item);
        }
        moreCopyPopupMenu.pack();
        int y = -moreCopyPopupMenu.getPreferredSize().height - 4;
        moreCopyPopupMenu.show(moreCopyButton, 0, y);
    }

    private void openSelectedUrl() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length != 1) {
            UIUtils.showMessage(this, "请选择一条记录后再打开网址", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        PasswordEntry entry = getSelectedEntry();
        if (entry != null) {
            openEntryUrl(entry.getUrl());
        }
    }

    private void openEntryUrl(String rawUrl) {
        String trimmed = rawUrl == null ? "" : rawUrl.trim();
        if (trimmed.isEmpty()) {
            UIUtils.showMessage(this, "该记录未填写网址。", "无法打开网址", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String normalized = trimmed;
        if (!trimmed.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")) {
            normalized = "https://" + trimmed;
        }
        try {
            URI uri = URI.create(normalized);
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new IllegalArgumentException("URL 缺少有效域名");
            }
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                UIUtils.showMessage(this, "当前系统环境不支持自动打开浏览器。", "无法打开网址", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Desktop.getDesktop().browse(uri);
            showStatusFeedback("已调用系统浏览器打开：" + host);
        } catch (Exception ex) {
            UIUtils.showMessage(this, "网址格式非法或无法打开：\n" + trimmed + "\n（" + ex.getMessage() + "）",
                    "无法打开网址", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void showSecurityHealthDialog() {
        SecurityHealthDialog.show(
                this,
                () -> new ArrayList<>(passwords),
                entry -> {
                    PasswordEntry latest = findPasswordEntryById(entry.getId());
                    if (latest != null) {
                        showPasswordDialog(latest);
                    }
                }
        );
    }

    private void configureBottomButton(JButton button) {
        configureBottomButton(button, 14);
    }

    private void configureBottomButton(JButton button, int horizontalPadding) {
        button.setPreferredSize(null);
        button.setMinimumSize(null);
        button.setMaximumSize(null);
        button.setMargin(new Insets(6, horizontalPadding, 6, horizontalPadding));
        button.setBorder(new EmptyBorder(6, horizontalPadding, 6, horizontalPadding));
        button.setAlignmentY(Component.CENTER_ALIGNMENT);
    }

    private Component createToolbarDivider() {
        JPanel divider = UIUtils.createDividerPanel();
        divider.setPreferredSize(new Dimension(1, 20));
        divider.setMaximumSize(new Dimension(1, 20));
        divider.setMinimumSize(new Dimension(1, 20));
        divider.setAlignmentY(Component.CENTER_ALIGNMENT);
        return divider;
    }

    private void installMainShortcuts() {
        JRootPane root = getRootPane();
        bindShortcut(root, KeyStroke.getKeyStroke(KeyEvent.VK_N, java.awt.event.InputEvent.CTRL_DOWN_MASK), "newEntry", () -> showPasswordDialog(null));
        bindShortcut(root, KeyStroke.getKeyStroke(KeyEvent.VK_F, java.awt.event.InputEvent.CTRL_DOWN_MASK), "focusSearch", () -> {
            searchField.requestFocusInWindow();
            searchField.selectAll();
        });
        bindShortcut(root, KeyStroke.getKeyStroke(KeyEvent.VK_G, java.awt.event.InputEvent.CTRL_DOWN_MASK), "openGenerator", this::showPasswordGenerator);
        bindShortcut(root, KeyStroke.getKeyStroke(KeyEvent.VK_E, java.awt.event.InputEvent.CTRL_DOWN_MASK), "editEntry", this::editSelectedPassword);
        bindShortcut(root, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteEntry", this::deleteSelectedPassword);
    }

    private void bindShortcut(JRootPane root, KeyStroke key, String name, Runnable action) {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        root.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    private void updateActionAvailability() {
        if (passwordTable == null) return;
        int count = passwordTable.getSelectedRowCount();
        boolean single = count == 1;
        PasswordEntry selected = single ? getSelectedEntry() : null;
        EntryType type = selected != null ? selected.getEntryType() : EntryType.WEBSITE;

        if (editButton != null) editButton.setEnabled(single);
        if (deleteButton != null) deleteButton.setEnabled(count > 0);
        if (copyUsernameButton != null) {
            copyUsernameButton.setText(type.getCopyUsernameLabel());
            copyUsernameButton.setEnabled(single);
        }
        if (copyPasswordButton != null) {
            copyPasswordButton.setText(type.getCopyPasswordLabel());
            copyPasswordButton.setEnabled(single);
        }
        if (copyUrlButton != null) {
            copyUrlButton.setText(type.getCopyUrlLabel());
            copyUrlButton.setEnabled(single);
        }
        if (openUrlButton != null) {
            openUrlButton.setEnabled(single && selected != null && !nz(selected.getUrl()).isBlank());
        }
        if (moreCopyButton != null) {
            int customCount = selected == null ? 0 : selected.getCustomFields().size();
            moreCopyButton.setEnabled(single && customCount > 0);
            moreCopyButton.setToolTipText(customCount > 0
                    ? "复制自定义字段（共 " + customCount + " 项）"
                    : "当前记录无自定义字段");
        }
    }

    private void showPasswordDialog(PasswordEntry entry) {
        JDialog dialog = new JDialog(this, entry == null ? "添加密码" : "编辑密码", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 12));
        root.setBorder(new EmptyBorder(16, 24, 16, 24));

        JPanel form = UIUtils.createPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 8, 4, 8);

        JComboBox<EntryType> typeCombo = new JComboBox<>(EntryType.values());
        typeCombo.setFont(UIUtils.UNIFIED_FONT);
        typeCombo.setSelectedItem(entry == null ? EntryType.WEBSITE : entry.getEntryType());

        DefaultComboBoxModel<String> categoryModel = new DefaultComboBoxModel<>();
        categoryModel.addElement(PasswordEntry.DEFAULT_CATEGORY);
        for (String cat : categories) {
            if (!PasswordEntry.DEFAULT_CATEGORY.equals(cat)) {
                categoryModel.addElement(cat);
            }
        }
        JComboBox<String> categoryCombo = new JComboBox<>(categoryModel);
        categoryCombo.setFont(UIUtils.UNIFIED_FONT);
        if (entry != null) {
            String cat = PasswordEntry.normalizeCategory(entry.getCategory());
            if (categoryModel.getIndexOf(cat) < 0) {
                categoryModel.addElement(cat);
            }
            categoryCombo.setSelectedItem(cat);
        } else if (sidebarPanel != null
                && sidebarPanel.getSelection().kind() == CategorySidebarPanel.FilterKind.CATEGORY) {
            categoryCombo.setSelectedItem(sidebarPanel.getSelection().categoryName());
        } else {
            categoryCombo.setSelectedItem(PasswordEntry.DEFAULT_CATEGORY);
        }

        JCheckBox favoriteBox = new JCheckBox("收藏置顶",
                entry != null ? entry.isFavorite()
                        : sidebarPanel != null && sidebarPanel.getSelection().kind() == CategorySidebarPanel.FilterKind.FAVORITES);
        favoriteBox.setFont(UIUtils.UNIFIED_FONT);

        JPanel metaRow = UIUtils.createPanel(new GridBagLayout());
        GridBagConstraints mg = new GridBagConstraints();
        mg.insets = new Insets(0, 0, 0, 10);
        mg.gridy = 0;
        mg.gridx = 0;
        mg.weightx = 0.48;
        mg.fill = GridBagConstraints.HORIZONTAL;
        metaRow.add(typeCombo, mg);
        mg.gridx = 1;
        mg.weightx = 0.52;
        metaRow.add(categoryCombo, mg);
        mg.gridx = 2;
        mg.weightx = 0;
        mg.insets = new Insets(0, 0, 0, 0);
        mg.fill = GridBagConstraints.NONE;
        metaRow.add(favoriteBox, mg);

        JTextField siteField = new JTextField(22);
        UIUtils.styleTextField(siteField);
        siteField.setMinimumSize(new Dimension(200, 32));

        JTextField urlField = new JTextField(22);
        UIUtils.styleTextField(urlField);
        urlField.setMinimumSize(new Dimension(200, 32));
        urlField.setHorizontalAlignment(JTextField.LEFT);
        urlField.putClientProperty(FlatClientProperties.SELECT_ALL_ON_FOCUS_POLICY,
                FlatClientProperties.SELECT_ALL_ON_FOCUS_POLICY_NEVER);

        JTextField usernameField = new JTextField(22);
        UIUtils.styleTextField(usernameField);
        usernameField.setMinimumSize(new Dimension(200, 32));

        JPasswordField passwordField = new JPasswordField(22);
        UIUtils.stylePasswordField(passwordField);

        JLabel strengthLabel = new JLabel("强度: 未输入");
        strengthLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(strengthLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);

        int historyCount = entry == null ? 0 : entry.getHistory().size();
        JButton historyButton = new JButton(historyCount > 0 ? "历史密码 (" + historyCount + ")" : "暂无历史");
        historyButton.setFont(FontManager.hintFont());
        historyButton.setBorderPainted(false);
        historyButton.setContentAreaFilled(false);
        historyButton.setFocusPainted(false);
        historyButton.setOpaque(false);
        historyButton.setBorder(new EmptyBorder(0, 6, 0, 2));
        historyButton.setEnabled(historyCount > 0);
        historyButton.setCursor(historyCount > 0
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        historyButton.setForeground(historyCount > 0
                ? ThemeManager.palette().accent() : ThemeManager.palette().mutedText());
        if (entry != null && historyCount > 0) {
            historyButton.addActionListener(e -> HistoryPasswordDialog.show(
                    dialog, siteField.getText().trim(), entry.getHistory(), this::showStatusFeedback));
        }

        passwordField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
            private void update() {
                SwingUtilities.invokeLater(() -> {
                    String pw = new String(passwordField.getPassword());
                    if (pw.isEmpty()) {
                        strengthLabel.setText("强度: 未输入");
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);
                    } else {
                        String s = PasswordGeneratorUtil.evaluatePasswordStrength(pw);
                        strengthLabel.setText("强度: " + s);
                        if ("强".equals(s)) {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.SUCCESS);
                        } else if ("中".equals(s)) {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.WARNING);
                        } else {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.DANGER);
                        }
                    }
                });
            }
        });

        JTextArea notesArea = new JTextArea(4, 42);
        UIUtils.styleTextArea(notesArea);

        // 自定义字段编辑器
        JPanel customFieldsList = UIUtils.createPanel(null);
        customFieldsList.setLayout(new BoxLayout(customFieldsList, BoxLayout.Y_AXIS));
        List<CustomFieldEditorRow> customFieldRows = new ArrayList<>();

        Runnable refreshCustomFieldsHeight = () -> {
            customFieldsList.revalidate();
            customFieldsList.repaint();
        };

        java.util.function.Consumer<CustomField> addCustomFieldRow = initial -> {
            CustomFieldEditorRow rowEditor = new CustomFieldEditorRow(initial);
            rowEditor.removeButton.addActionListener(ev -> {
                customFieldRows.remove(rowEditor);
                customFieldsList.remove(rowEditor.panel);
                refreshCustomFieldsHeight.run();
            });
            customFieldRows.add(rowEditor);
            customFieldsList.add(rowEditor.panel);
            refreshCustomFieldsHeight.run();
        };

        if (entry != null) {
            siteField.setText(entry.getSite());
            urlField.setText(entry.getUrl());
            UIUtils.showTextStart(urlField);
            usernameField.setText(entry.getUsername());
            passwordField.setText(entry.getPassword());
            notesArea.setText(entry.getNotes());
            for (CustomField cf : entry.getCustomFields()) {
                addCustomFieldRow.accept(cf.copy());
            }
            UIUtils.clearUndoHistory(siteField, urlField, usernameField, passwordField, notesArea);
        }

        int row = 0;
        addLabelAndField(form, gbc, "类型/分类:", metaRow, row++);
        JLabel siteLabel = addLabelAndField(form, gbc, "网站/应用*:", siteField, row++);
        JLabel urlLabel = addLabelAndField(form, gbc, "URL:", urlField, row++);
        JLabel usernameLabel = addLabelAndField(form, gbc, "用户名:", usernameField, row++);

        gbc.gridy = row++;
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel passwordLabel = new JLabel("密码:");
        UIUtils.styleFormLabel(passwordLabel);
        form.add(passwordLabel, gbc);

        JPanel passwordPanel = UIUtils.createPanel(new GridBagLayout());
        GridBagConstraints pg = new GridBagConstraints();
        pg.insets = new Insets(0, 0, 0, 6);
        pg.gridx = 0;
        pg.gridy = 0;
        pg.weightx = 1;
        pg.fill = GridBagConstraints.HORIZONTAL;
        pg.anchor = GridBagConstraints.WEST;
        passwordPanel.add(passwordField, pg);

        pg.gridx = 1;
        pg.weightx = 0;
        pg.fill = GridBagConstraints.NONE;
        JButton showHideButton = UIUtils.createStandardButton("显示");
        showHideButton.setToolTipText("显示/隐藏密码");
        showHideButton.setPreferredSize(new Dimension(64, 32));
        showHideButton.addActionListener(e -> {
            if (passwordField.getEchoChar() == 0) {
                passwordField.setEchoChar('•');
                showHideButton.setText("显示");
            } else {
                passwordField.setEchoChar((char) 0);
                showHideButton.setText("隐藏");
            }
        });
        passwordPanel.add(showHideButton, pg);

        pg.gridx = 2;
        pg.insets = new Insets(0, 0, 0, 0);
        JButton genButton = UIUtils.createStandardButton("生成密码…");
        genButton.setToolTipText("使用与主页相同的密码生成器；确认后才替换当前密码");
        genButton.setPreferredSize(new Dimension(96, 32));
        genButton.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(genButton, FontManager.Role.HINT);
        genButton.addActionListener(e -> showPasswordGenerator(generatedPassword -> {
            passwordField.setText(generatedPassword);
            passwordField.setEchoChar('•');
            showHideButton.setText("显示");
        }));
        passwordPanel.add(genButton, pg);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        form.add(passwordPanel, gbc);

        // 强度与历史密码按钮同行
        JPanel strengthRow = UIUtils.createPanel(new BorderLayout());
        strengthRow.add(strengthLabel, BorderLayout.WEST);
        strengthRow.add(historyButton, BorderLayout.EAST);
        gbc.gridy = row++;
        gbc.gridx = 1;
        gbc.insets = new Insets(-2, 8, 4, 8);
        form.add(strengthRow, gbc);
        gbc.insets = new Insets(4, 8, 4, 8);

        // 动态更新标签文案
        Runnable updateTypeLabels = () -> {
            EntryType selectedType = (EntryType) typeCombo.getSelectedItem();
            if (selectedType == null) {
                selectedType = EntryType.WEBSITE;
            }
            siteLabel.setText(selectedType == EntryType.API_KEY ? "名称/服务*:" : "网站/应用*:");
            urlLabel.setText(selectedType.getUrlLabel() + ":");
            usernameLabel.setText(selectedType.getUsernameLabel() + ":");
            passwordLabel.setText(selectedType.getPasswordLabel() + ":");
        };
        typeCombo.addActionListener(e -> updateTypeLabels.run());
        updateTypeLabels.run();

        // 自定义字段区
        gbc.gridy = row++;
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.NORTHEAST;
        JLabel customLabel = new JLabel("自定义字段:");
        UIUtils.styleFormLabel(customLabel);
        customLabel.setBorder(new EmptyBorder(6, 0, 0, 0));
        form.add(customLabel, gbc);

        JPanel customSection = UIUtils.createPanel(new BorderLayout(0, 6));
        JScrollPane customScroll = new JScrollPane(customFieldsList);
        customScroll.setPreferredSize(new Dimension(420, 92));
        customScroll.setMinimumSize(new Dimension(240, 72));
        customScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        customSection.add(customScroll, BorderLayout.CENTER);

        JPanel addFieldBar = UIUtils.createPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JButton addFieldButton = UIUtils.createStandardButton("＋ 添加字段");
        addFieldButton.setFont(FontManager.hintFont());
        addFieldButton.setBorder(new EmptyBorder(4, 10, 4, 10));
        addFieldButton.addActionListener(e -> addCustomFieldRow.accept(new CustomField("", "", false)));
        addFieldBar.add(addFieldButton);
        customSection.add(addFieldBar, BorderLayout.SOUTH);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.weighty = 0.4;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.anchor = GridBagConstraints.WEST;
        form.add(customSection, gbc);

        // 备注
        gbc.gridy = row++;
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.weighty = 0.6;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.NORTHEAST;
        JLabel notesLabel = new JLabel("备注:");
        UIUtils.styleFormLabel(notesLabel);
        form.add(notesLabel, gbc);

        JScrollPane notesScrollPane = new JScrollPane(notesArea);
        notesScrollPane.setMinimumSize(new Dimension(220, 82));
        notesScrollPane.setPreferredSize(new Dimension(420, 96));

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.weighty = 0.6;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.anchor = GridBagConstraints.WEST;
        form.add(notesScrollPane, gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel buttonPanel = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        JButton saveButton = UIUtils.createPrimaryButton("保存");
        JButton cancelButton = UIUtils.createStandardButton("取消");
        saveButton.setPreferredSize(new Dimension(96, 34));
        cancelButton.setPreferredSize(new Dimension(78, 34));

        saveButton.addActionListener(e -> {
            String site = siteField.getText().trim();
            String url = urlField.getText().trim();
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            String notes = notesArea.getText().trim();
            EntryType entryType = (EntryType) typeCombo.getSelectedItem();
            String category = (String) categoryCombo.getSelectedItem();
            boolean favorite = favoriteBox.isSelected();

            List<CustomField> collectedFields = new ArrayList<>();
            for (CustomFieldEditorRow fieldRow : customFieldRows) {
                CustomField cf = fieldRow.toCustomField();
                if (!cf.getName().isEmpty() || !cf.getValue().isEmpty()) {
                    collectedFields.add(cf);
                }
            }

            if (site.isEmpty()) {
                UIUtils.showMessage(this, "请填写必要字段（名称/网站）", "错误", JOptionPane.ERROR_MESSAGE);
                siteField.requestFocus();
                return;
            }

            boolean matchesLastHistory = false;
            try {
                if (entry == null) {
                    if (vault.existsBySite(site)) {
                        UIUtils.showMessage(this, "记录已存在: " + site, "提示", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    PasswordEntry newEntry = new PasswordEntry(
                            entryType, category, favorite, site, url, username, password, notes, collectedFields);
                    vault.insert(newEntry);
                } else {
                    if (!entry.getSite().equals(site) && vault.existsBySite(site)) {
                        UIUtils.showMessage(this, "记录已存在: " + site, "提示", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    matchesLastHistory = entry.update(
                            entryType, category, favorite, site, url, username, password, notes, collectedFields);
                    vault.update(entry);
                }
                reloadFromVault();
            } catch (SQLException ex) {
                UIUtils.showMessage(this, "保存失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                return;
            }

            updateTable();
            dialog.dispose();
            if (matchesLastHistory) {
                showStatusFeedback("提示：新密码与上次历史密码一致");
                UIUtils.showMessage(this, "提示：新密码与上次历史密码一致，已为您保留本次修改。",
                        "提示", JOptionPane.INFORMATION_MESSAGE);
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);
        root.add(buttonPanel, BorderLayout.SOUTH);

        UIUtils.createWindowShell(dialog, entry == null ? "添加密码" : "编辑密码",
                null, root, dialog::dispose, false);
        dialog.pack();
        int w = Math.max(660, dialog.getWidth());
        int h = Math.max(580, dialog.getHeight());
        dialog.setSize(w, h);
        dialog.setMinimumSize(new Dimension(560, 500));
        dialog.setLocationRelativeTo(this);
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                SwingUtilities.invokeLater(() -> UIUtils.showTextStart(urlField));
            }
        });
        dialog.setVisible(true);
    }

    private static final class CustomFieldEditorRow {
        final JPanel panel;
        final JTextField nameField;
        final JPasswordField valueField;
        final JCheckBox sensitiveBox;
        final JButton removeButton;

        CustomFieldEditorRow(CustomField initial) {
            panel = UIUtils.createPanel(new GridBagLayout());
            panel.setBorder(new EmptyBorder(3, 4, 3, 4));
            panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

            nameField = new JTextField(10);
            UIUtils.styleTextField(nameField);
            nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "字段名");
            nameField.setPreferredSize(new Dimension(110, 30));

            valueField = new JPasswordField(14);
            UIUtils.stylePasswordField(valueField);
            valueField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "字段值");
            valueField.setPreferredSize(new Dimension(160, 30));

            sensitiveBox = new JCheckBox("脱敏");
            sensitiveBox.setFont(FontManager.hintFont());
            sensitiveBox.setOpaque(false);

            boolean isSensitive = initial != null && initial.isSensitive();
            sensitiveBox.setSelected(isSensitive);
            valueField.setEchoChar(isSensitive ? '•' : (char) 0);
            sensitiveBox.addActionListener(e ->
                    valueField.setEchoChar(sensitiveBox.isSelected() ? '•' : (char) 0));

            if (initial != null) {
                nameField.setText(initial.getName());
                valueField.setText(initial.getValue());
                UIUtils.clearUndoHistory(nameField, valueField);
            }

            removeButton = UIUtils.createDangerButton("删除");
            removeButton.setFont(FontManager.hintFont());
            removeButton.setBorder(new EmptyBorder(4, 8, 4, 8));

            GridBagConstraints cg = new GridBagConstraints();
            cg.gridy = 0;
            cg.insets = new Insets(0, 0, 0, 6);
            cg.fill = GridBagConstraints.HORIZONTAL;
            cg.gridx = 0;
            cg.weightx = 0.34;
            panel.add(nameField, cg);
            cg.gridx = 1;
            cg.weightx = 0.66;
            panel.add(valueField, cg);
            cg.gridx = 2;
            cg.weightx = 0;
            cg.fill = GridBagConstraints.NONE;
            panel.add(sensitiveBox, cg);
            cg.gridx = 3;
            cg.insets = new Insets(0, 0, 0, 0);
            panel.add(removeButton, cg);
        }

        CustomField toCustomField() {
            return new CustomField(
                    nameField.getText().trim(),
                    new String(valueField.getPassword()),
                    sensitiveBox.isSelected());
        }
    }

    private JLabel addLabelAndField(JPanel panel, GridBagConstraints gbc, String label, JComponent field, int row) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel lab = new JLabel(label);
        UIUtils.styleFormLabel(lab);
        panel.add(lab, gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(field, gbc);
        return lab;
    }

    private void editSelectedPassword() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length == 0) {
            UIUtils.showMessage(this, "请选择要编辑的密码", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (selectedRows.length > 1) {
            UIUtils.showMessage(this, "请只选择一个密码进行编辑", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        PasswordEntry entry = getSelectedEntry();
        if (entry != null) {
            showPasswordDialog(entry);
        }
    }

    private void deleteSelectedPassword() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length == 0) {
            UIUtils.showMessage(this, "请选择要删除的密码", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        String message = selectedRows.length == 1 
                ? "确定要删除这个密码吗？" 
                : String.format("确定要删除这 %d 个密码吗？", selectedRows.length);

        int result = JOptionPane.showConfirmDialog(this,
                message, "确认删除",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

        if (result == JOptionPane.YES_OPTION) {
            List<PasswordEntry> entries = getSelectedEntries();
            try {
                for (PasswordEntry entry : entries) {
                    vault.delete(entry.getId());
                }
                reloadFromVault();
                updateTable();
            } catch (SQLException ex) {
                UIUtils.showMessage(this, "删除失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void copyUsername() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length == 0) {
            UIUtils.showMessage(this, "请选择一个密码项", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (selectedRows.length > 1) {
            UIUtils.showMessage(this, "请只选择一个密码项进行复制", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        PasswordEntry entry = getSelectedEntry();
        if (entry != null) {
            copyToClipboard(nz(entry.getUsername()));
            showStatusFeedback("用户名已复制到剪贴板");
        }
    }

    private void copyUrl() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length == 0) {
            UIUtils.showMessage(this, "请选择一个密码项", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (selectedRows.length > 1) {
            UIUtils.showMessage(this, "请只选择一个密码项进行复制", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        PasswordEntry entry = getSelectedEntry();
        if (entry != null) {
            copyToClipboard(nz(entry.getUrl()));
            showStatusFeedback("链接已复制到剪贴板");
        }
    }

    private void copyPassword() {
        int[] selectedRows = passwordTable.getSelectedRows();
        if (selectedRows.length == 0) {
            UIUtils.showMessage(this, "请选择一个密码项", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (selectedRows.length > 1) {
            UIUtils.showMessage(this, "请只选择一个密码项进行复制", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        PasswordEntry entry = getSelectedEntry();
        if (entry != null) {
            copyToClipboard(entry.getPassword());
            showStatusFeedback("密码已复制到剪贴板");
        }
    }

    private void copyToClipboard(String text) {
        StringSelection selection = new StringSelection(text);
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(selection, null);
    }

    private void showStatusFeedback(String message) {
        if (statusLabel == null) return;
        updateStatusLabel(passwordTable.getRowCount());
        statusLabel.setText(message);
        Timer timer = new Timer(2200, e -> updateStatusLabel(passwordTable.getRowCount()));
        timer.setRepeats(false);
        timer.start();
    }

    private void showPasswordGenerator() {
        showPasswordGenerator(null);
    }

    private void showPasswordGenerator(java.util.function.Consumer<String> onUsePassword) {
        JDialog dialog = new JDialog(this, "密码生成器", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 12));
        root.setBorder(new EmptyBorder(16, 24, 16, 24));

        JPanel body = UIUtils.createPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);

        JSlider lengthSlider = new JSlider(8, 32, 16);
        lengthSlider.setFont(UIUtils.UNIFIED_FONT);
        lengthSlider.setMajorTickSpacing(8);
        lengthSlider.setMinorTickSpacing(2);
        lengthSlider.setPaintTicks(true);
        lengthSlider.setPaintLabels(true);

        JCheckBox uppercaseBox = new JCheckBox("大写字母", true);
        JCheckBox lowercaseBox = new JCheckBox("小写字母", true);
        JCheckBox numbersBox = new JCheckBox("数字", true);
        JCheckBox symbolsBox = new JCheckBox("符号", true);
        uppercaseBox.setFont(UIUtils.UNIFIED_FONT);
        lowercaseBox.setFont(UIUtils.UNIFIED_FONT);
        numbersBox.setFont(UIUtils.UNIFIED_FONT);
        symbolsBox.setFont(UIUtils.UNIFIED_FONT);

        JTextField resultField = new JTextField();
        UIUtils.styleTextField(resultField);
        resultField.setEditable(false);
        UIUtils.applyFont(resultField, FontManager.Role.MONO);

        JLabel lengthLabel = new JLabel("密码长度  ·  " + lengthSlider.getValue());
        UIUtils.styleFormLabel(lengthLabel);
        lengthSlider.addChangeListener(e -> lengthLabel.setText("密码长度  ·  " + lengthSlider.getValue()));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        body.add(lengthLabel, gbc);

        gbc.gridy = 1;
        body.add(lengthSlider, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.weightx = 0.5;
        body.add(uppercaseBox, gbc);
        gbc.gridx = 1;
        body.add(lowercaseBox, gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        body.add(numbersBox, gbc);
        gbc.gridx = 1;
        body.add(symbolsBox, gbc);

        JLabel resultCaption = new JLabel("生成的密码");
        UIUtils.styleFormLabel(resultCaption);
        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        body.add(resultCaption, gbc);

        gbc.gridy = 5;
        gbc.ipady = 2;
        body.add(resultField, gbc);
        gbc.ipady = 0;

        root.add(body, BorderLayout.CENTER);

        JPanel buttonPanel = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));

        JButton generateButton = UIUtils.createStandardButton("重新生成");
        JButton copyButton = UIUtils.createStandardButton("复制");
        JButton closeButton = UIUtils.createStandardButton("取消");
        JButton useButton = onUsePassword == null ? null
                : UIUtils.createPrimaryButton("使用此密码");

        generateButton.setPreferredSize(new Dimension(90, 34));
        copyButton.setPreferredSize(new Dimension(64, 34));
        closeButton.setPreferredSize(new Dimension(64, 34));
        if (useButton != null) useButton.setPreferredSize(new Dimension(108, 34));

        generateButton.addActionListener(e -> {
            int length = lengthSlider.getValue();
            boolean uppercase = uppercaseBox.isSelected();
            boolean lowercase = lowercaseBox.isSelected();
            boolean numbers = numbersBox.isSelected();
            boolean symbols = symbolsBox.isSelected();

            if (!uppercase && !lowercase && !numbers && !symbols) {
                UIUtils.showMessage(dialog, "至少选择一种字符类型", "无法生成密码", JOptionPane.WARNING_MESSAGE);
                return;
            }

            String password = PasswordGeneratorUtil.generatePassword(length, uppercase, lowercase, numbers, symbols);
            resultField.setText(password);
        });

        copyButton.addActionListener(e -> {
            String password = resultField.getText();
            if (!password.isEmpty()) {
                copyToClipboard(password);
                showStatusFeedback("密码已复制到剪贴板");
            }
        });

        closeButton.addActionListener(e -> dialog.dispose());
        if (useButton != null) {
            useButton.addActionListener(e -> {
                if (!resultField.getText().isEmpty()) {
                    onUsePassword.accept(resultField.getText());
                    dialog.dispose();
                }
            });
        }

        buttonPanel.add(generateButton);
        buttonPanel.add(copyButton);
        if (useButton != null) {
            buttonPanel.add(closeButton);
            buttonPanel.add(useButton);
        } else {
            buttonPanel.add(closeButton);
        }
        root.add(buttonPanel, BorderLayout.SOUTH);

        UIUtils.createWindowShell(dialog, "密码生成器",
                onUsePassword == null ? null : "确认后才会替换当前密码",
                root, dialog::dispose, false);
        dialog.pack();
        int w = Math.max(500, dialog.getWidth());
        int h = Math.max(360, dialog.getHeight());
        dialog.setSize(w, h);
        dialog.setMinimumSize(new Dimension(470, 340));
        dialog.setLocationRelativeTo(this);
        generateButton.doClick();
        dialog.setVisible(true);
    }

    private void searchPasswords() {
        String searchText = searchField == null ? "" : searchField.getText().trim().toLowerCase();
        CategorySidebarPanel.FilterSelection filter =
                sidebarPanel == null ? CategorySidebarPanel.FilterSelection.ALL : sidebarPanel.getSelection();
        tableModel.setRowCount(0);
        int displayIndex = 1;
        for (PasswordEntry entry : passwords) {
            if (!filter.matches(entry)) {
                continue;
            }
            if (searchText.isEmpty() ||
                    String.valueOf(entry.getId()).contains(searchText) ||
                    nz(entry.getSite()).toLowerCase().contains(searchText) ||
                    nz(entry.getUrl()).toLowerCase().contains(searchText) ||
                    nz(entry.getUsername()).toLowerCase().contains(searchText) ||
                    nz(entry.getCategory()).toLowerCase().contains(searchText) ||
                    nz(entry.getNotes()).toLowerCase().contains(searchText)) {
                addRowToTable(entry, displayIndex++);
            }
        }
        updateStatusLabel(tableModel.getRowCount());
        updateActionAvailability();
    }

    private void updateTable() {
        searchPasswords();
    }

    private void updateStatusLabel(int count) {
        if (statusLabel != null) {
            int selected = passwordTable == null ? 0 : passwordTable.getSelectedRowCount();
            String base = count == passwords.size()
                    ? passwords.size() + " 条记录"
                    : count + " / " + passwords.size() + " 条记录";
            statusLabel.setText(selected > 0 ? base + "  ·  已选择 " + selected + " 条" : base);
        }
    }

    private void addRowToTable(PasswordEntry entry, int displayIndex) {
        Object[] row = {
                displayIndex,
                entry.isFavorite(),
                entry.getSite(),
                entry.getUrl(),
                showUsername ? entry.getUsername() : "••••••••",
                "••••••••",
                entry.getNotes(),
                entry.getCreatedTime(),
                entry.getModifiedTime(),
                entry.getId()
        };
        tableModel.addRow(row);
    }

    private long parseIdFromModelRow(int modelRow) {
        Object idObj = tableModel.getValueAt(modelRow, COL_ID);
        if (idObj instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(idObj).trim());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /** 按当前表格选中行解析出对应的密码条目（依据隐藏的 ID 列） */
    private PasswordEntry getSelectedEntry() {
        int selectedRow = passwordTable.getSelectedRow();
        if (selectedRow < 0) {
            return null;
        }
        int modelRow = passwordTable.convertRowIndexToModel(selectedRow);
        long id = parseIdFromModelRow(modelRow);
        return id <= 0 ? null : findPasswordEntryById(id);
    }

    /** 获取所有选中的密码条目 */
    private List<PasswordEntry> getSelectedEntries() {
        int[] selectedRows = passwordTable.getSelectedRows();
        List<PasswordEntry> entries = new ArrayList<>();
        for (int selectedRow : selectedRows) {
            int modelRow = passwordTable.convertRowIndexToModel(selectedRow);
            long id = parseIdFromModelRow(modelRow);
            if (id <= 0) {
                continue;
            }
            PasswordEntry entry = findPasswordEntryById(id);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return entries;
    }

    private void exportPasswords() {
        if (passwords.isEmpty()) {
            UIUtils.showMessage(this, "没有密码可导出", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 增加主密码校验
        JPasswordField pf = new JPasswordField();
        UIUtils.stylePasswordField(pf);
        int okCanecl = JOptionPane.showConfirmDialog(this, pf, "敏感操作：请输入主密码以确认导出", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (okCanecl != JOptionPane.OK_OPTION) return;
        
        String input = new String(pf.getPassword());
        if (!verifyMasterPassword(input)) {
            UIUtils.showMessage(this, "密码校验失败，操作已取消", "安全警告", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("导出密码");
        fileChooser.setSelectedFile(new File("passwords_backup.txt"));

        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try {
                exportToFile(file);
                UIUtils.showMessage(this, "密码导出成功", "成功", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                UIUtils.showMessage(this, "导出失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void exportToFile(File file) throws IOException {
        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            writer.println("# 密码管理器导出文件");
            writer.println("# V2");
            writer.println("# 格式: ID|SITE|URL|USERNAME|PASSWORD|NOTES|CREATED|MODIFIED|HISTORY|ENTRY_TYPE|CATEGORY|FAVORITE|CUSTOM_FIELDS_B64");
            writer.println("# 请妥善保管此文件");
            writer.println();

            for (PasswordEntry entry : passwords) {
                writer.println(formatEntryForExport(entry));
            }
        }
    }

    private String formatEntryForExport(PasswordEntry entry) {
        StringBuilder sb = new StringBuilder();
        sb.append(entry.getId()).append("|");
        sb.append(escapeField(entry.getSite())).append("|");
        sb.append(escapeField(entry.getUrl())).append("|");
        sb.append(escapeField(entry.getUsername())).append("|");
        sb.append(escapeField(entry.getPassword())).append("|");
        sb.append(escapeField(entry.getNotes())).append("|");
        sb.append(entry.getCreatedTime()).append("|");
        sb.append(entry.getModifiedTime()).append("|");

        StringBuilder historyStr = new StringBuilder();
        for (PasswordHistory history : entry.getHistory()) {
            if (historyStr.length() > 0) historyStr.append(";");
            historyStr.append(history.getTimestamp()).append(":").append(escapeField(history.getPassword()));
        }
        sb.append(escapeField(historyStr.toString())).append("|");
        sb.append(entry.getEntryType().getPersistedValue()).append("|");
        sb.append(escapeField(entry.getCategory())).append("|");
        sb.append(entry.isFavorite()).append("|");
        sb.append(encodeCustomFields(entry.getCustomFields()));

        return sb.toString();
    }

    private static String encodeCustomFields(List<CustomField> fields) {
        if (fields == null || fields.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append("\n");
            CustomField f = fields.get(i);
            sb.append(Base64.getEncoder().encodeToString(nz(f.getName()).getBytes(StandardCharsets.UTF_8)))
                    .append(":")
                    .append(Base64.getEncoder().encodeToString(nz(f.getValue()).getBytes(StandardCharsets.UTF_8)))
                    .append(":")
                    .append(f.isSensitive());
        }
        return Base64.getEncoder().encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static List<CustomField> decodeCustomFields(String encoded) {
        List<CustomField> result = new ArrayList<>();
        if (encoded == null || encoded.isBlank()) {
            return result;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(encoded.trim()), StandardCharsets.UTF_8);
            for (String line : decoded.split("\n")) {
                if (line.isBlank()) continue;
                String[] segs = line.split(":", 3);
                if (segs.length < 3) continue;
                String name = new String(Base64.getDecoder().decode(segs[0]), StandardCharsets.UTF_8);
                String value = new String(Base64.getDecoder().decode(segs[1]), StandardCharsets.UTF_8);
                boolean sensitive = Boolean.parseBoolean(segs[2]);
                result.add(new CustomField(name, value, sensitive));
            }
        } catch (IllegalArgumentException ignored) {
        }
        return result;
    }

    private String escapeField(String field) {
        if (field == null) return "";
        return field.replace("|", "\\|").replace("\n", "\\n").replace("\r", "\\r");
    }

    private String unescapeField(String field) {
        if (field == null) return "";
        return field.replace("\\|", "|").replace("\\n", "\n").replace("\\r", "\r");
    }

    private void importPasswords() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("导入密码");
        fileChooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("文本文件 (*.txt)", "txt"));

        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try {
                int importedCount = importFromFile(file);
                reloadFromVault();
                updateTable();
                UIUtils.showMessage(this, "成功导入 " + importedCount + " 个密码", "成功", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception e) {
                UIUtils.showMessage(this, "导入失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private int importFromFile(File file) throws Exception {
        int importedCount = 0;
        boolean formatV2 = false;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if ("# V2".equals(line)) {
                    formatV2 = true;
                    continue;
                }
                if (line.startsWith("#")) {
                    continue;
                }

                String[] parts = line.split("\\|", -1);
                if (formatV2 && parts.length >= 8) {
                    long id;
                    try {
                        id = Long.parseLong(parts[0].trim());
                    } catch (NumberFormatException ex) {
                        continue;
                    }
                    if (vault.existsById(id)) {
                        continue;
                    }
                    String site = unescapeField(parts[1]);
                    String url = unescapeField(parts[2]);
                    String username = unescapeField(parts[3]);
                    String password = unescapeField(parts[4]);
                    String notes = unescapeField(parts[5]);
                    String created = parts[6];
                    String modified = parts[7];

                    if (vault.existsBySiteAndUsername(site, username)) {
                        continue;
                    }

                    EntryType entryType = parts.length > 9 ? EntryType.fromPersisted(parts[9]) : EntryType.WEBSITE;
                    String category = parts.length > 10 ? unescapeField(parts[10]) : PasswordEntry.DEFAULT_CATEGORY;
                    boolean favorite = parts.length > 11 && Boolean.parseBoolean(parts[11]);
                    List<CustomField> customFields = parts.length > 12 ? decodeCustomFields(parts[12]) : List.of();

                    PasswordEntry entry = new PasswordEntry(
                            entryType, category, favorite, site, url, username, password, notes, customFields);
                    entry.setId(id);
                    entry.setTimestamps(created, modified);

                    if (parts.length > 8) {
                        String historyStr = unescapeField(parts[8]);
                        if (!historyStr.isEmpty()) {
                            String[] historyParts = historyStr.split(";");
                            for (String historyPart : historyParts) {
                                String[] historyData = historyPart.split(":", 2);
                                if (historyData.length == 2) {
                                    entry.addToHistory(new PasswordHistory(historyData[0], unescapeField(historyData[1])));
                                }
                            }
                        }
                    }

                    vault.insertWithId(entry);
                    importedCount++;
                } else if (!formatV2 && parts.length >= 7) {
                    String site = unescapeField(parts[0]);
                    String url = unescapeField(parts[1]);
                    String username = unescapeField(parts[2]);
                    String password = unescapeField(parts[3]);
                    String notes = unescapeField(parts[4]);
                    String created = parts[5];
                    String modified = parts[6];

                    if (vault.existsBySiteAndUsername(site, username)) {
                        continue;
                    }

                    PasswordEntry entry = new PasswordEntry(site, url, username, password, notes);
                    entry.setTimestamps(created, modified);

                    if (parts.length > 7) {
                        String historyStr = unescapeField(parts[7]);
                        if (!historyStr.isEmpty()) {
                            String[] historyParts = historyStr.split(";");
                            for (String historyPart : historyParts) {
                                String[] historyData = historyPart.split(":", 2);
                                if (historyData.length == 2) {
                                    entry.addToHistory(new PasswordHistory(historyData[0], unescapeField(historyData[1])));
                                }
                            }
                        }
                    }

                    vault.insert(entry);
                    importedCount++;
                }
            }
        }
        return importedCount;
    }

    private void backupDatabase() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("备份数据库");
        String timestamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        fileChooser.setSelectedFile(new File("vault_backup_" + timestamp + ".db"));

        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File dest = fileChooser.getSelectedFile();
            try {
                Files.copy(AppPaths.vaultDatabaseFile(), dest.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                UIUtils.showMessage(this, "数据库备份成功", "成功", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                UIUtils.showMessage(this, "备份失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private PasswordEntry findPasswordEntryById(long id) {
        return passwords.stream()
                .filter(entry -> entry.getId() == id)
                .findFirst()
                .orElse(null);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private void showChangeMasterPasswordDialog() {
        JDialog dialog = new JDialog(this, "修改主密码", true);
        UIUtils.setApplicationIcon(dialog);

        JPanel root = UIUtils.createDialogPanel(new BorderLayout(0, 14));
        root.setBorder(new EmptyBorder(22, 30, 20, 30));

        JPanel panel = UIUtils.createPanel(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(7, 8, 7, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridwidth = 1;
        gbc.gridy = 0;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel oldLabel = new JLabel("当前主密码:");
        UIUtils.styleFormLabel(oldLabel);
        panel.add(oldLabel, gbc);

        JPasswordField oldField = new JPasswordField(25);
        UIUtils.stylePasswordField(oldField);
        gbc.gridx = 1; gbc.weightx = 1;
        panel.add(oldField, gbc);

        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel newLabel = new JLabel("新主密码:");
        UIUtils.styleFormLabel(newLabel);
        panel.add(newLabel, gbc);

        JPasswordField newField = new JPasswordField(25);
        UIUtils.stylePasswordField(newField);
        gbc.gridx = 1; gbc.weightx = 1;
        panel.add(newField, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.weightx = 0;
        JLabel confirmLabel = new JLabel("确认新密码:");
        UIUtils.styleFormLabel(confirmLabel);
        panel.add(confirmLabel, gbc);

        JPasswordField confirmField = new JPasswordField(25);
        UIUtils.stylePasswordField(confirmField);
        gbc.gridx = 1; gbc.weightx = 1;
        panel.add(confirmField, gbc);

        JLabel strengthLabel = new JLabel("新密码强度: 未输入");
        strengthLabel.setFont(UIUtils.HINT_FONT);
        UIUtils.applyFont(strengthLabel, FontManager.Role.HINT);
        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);
        gbc.gridy = 3;
        gbc.gridx = 1;
        gbc.insets = new Insets(-5, 10, 10, 10);
        panel.add(strengthLabel, gbc);
        gbc.insets = new Insets(12, 10, 12, 10);

        newField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
            private void update() {
                SwingUtilities.invokeLater(() -> {
                    String pw = new String(newField.getPassword());
                    if (pw.isEmpty()) {
                        strengthLabel.setText("新密码强度: 未输入");
                        UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.MUTED);
                    } else {
                        String s = PasswordGeneratorUtil.evaluatePasswordStrength(pw);
                        strengthLabel.setText("新密码强度: " + s);
                        if ("强".equals(s)) {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.SUCCESS);
                        } else if ("中".equals(s)) {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.WARNING);
                        } else {
                            UIUtils.applyTextRole(strengthLabel, UIUtils.TextRole.DANGER);
                        }
                    }
                });
            }
        });

        JButton updateButton = UIUtils.createPrimaryButton("修改主密码");
        JButton cancelButton = UIUtils.createStandardButton("取消");
        updateButton.setPreferredSize(new Dimension(116, 35));
        cancelButton.setPreferredSize(new Dimension(78, 35));
        JPanel actions = UIUtils.createPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        actions.add(cancelButton);
        actions.add(updateButton);
        root.add(panel, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);
        cancelButton.addActionListener(e -> dialog.dispose());

        updateButton.addActionListener(e -> {
            String oldPw = new String(oldField.getPassword());
            String newPw = new String(newField.getPassword());
            String confirmPw = new String(confirmField.getPassword());

            if (!verifyMasterPassword(oldPw)) {
                UIUtils.showMessage(this, "当前主密码错误", "校验失败", JOptionPane.ERROR_MESSAGE);
                oldField.requestFocus();
                return;
            }

            if (newPw.length() < 6) {
                UIUtils.showMessage(this, "新密码长度不能少于6位", "提示", JOptionPane.WARNING_MESSAGE);
                newField.requestFocus();
                return;
            }

            if (!newPw.equals(confirmPw)) {
                UIUtils.showMessage(this, "两次输入的新密码不一致", "错误", JOptionPane.ERROR_MESSAGE);
                confirmField.requestFocus();
                return;
            }

            if (oldPw.equals(newPw)) {
                UIUtils.showMessage(this, "新密码不能与原密码相同", "提示", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try {
                // 1. 生成新密钥
                javax.crypto.SecretKey newKey = EncryptionUtil.generateKey(newPw);
                
                // 2. 更新内存中的状态
                masterPassword = newPw;
                encryptionKey = newKey;
                saveConfig();
                
                // 3. 关闭旧仓库并重新打开（使用新密钥）
                closeVaultQuietly();
                vault = PasswordVaultService.open(encryptionKey);
                
                // 4. 将当前内存中已解密的所有数据以新密钥重新保存到数据库
                for (PasswordEntry entry : passwords) {
                    vault.update(entry);
                }
                
                UIUtils.showMessage(this, "主密码修改成功！所有数据已使用新密钥重新加密。", "成功", JOptionPane.INFORMATION_MESSAGE);
                dialog.dispose();
            } catch (Exception ex) {
                UIUtils.showMessage(this, "修改失败: " + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            }
        });

        UIUtils.createWindowShell(dialog, "修改主密码", null, root,
                dialog::dispose, false);
        dialog.setSize(520, 360);
        dialog.setMinimumSize(new Dimension(480, 330));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    // 配置管理
    private void saveConfig() {
        try {
            Properties config = new Properties();
            String passwordHash = EncryptionUtil.generatePasswordHash(masterPassword);
            config.setProperty("password_hash", passwordHash);

            try (OutputStream fos = Files.newOutputStream(AppPaths.configFile())) {
                config.store(fos, "Password Manager Config");
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to save config", e);
        }
    }

    private boolean verifyMasterPassword(String password) {
        try {
            Properties config = new Properties();
            try (InputStream fis = Files.newInputStream(AppPaths.configFile())) {
                config.load(fis);
            }

            String passwordHash = EncryptionUtil.generatePasswordHash(password);
            return passwordHash.equals(config.getProperty("password_hash"));
        } catch (Exception e) {
            return false;
        }
    }

    // 带有内边距的单元格渲染器，用于保持列表美观且不打断选中高亮
    class PaddingCellRenderer extends DefaultTableCellRenderer {
        private boolean win11Selected;
        private boolean win11FirstCol;

        public PaddingCellRenderer() {
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            ThemeType theme = ThemeManager.currentTheme();
            win11Selected = isSelected && theme == ThemeType.WINDOWS_11;
            win11FirstCol = column == COL_INDEX;
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(column == COL_URL || column == COL_CREATED || column == COL_MODIFIED
                    ? FontManager.monoFont() : FontManager.bodyFont());
            Color alternate = UIManager.getColor("Table.alternateRowColor");
            Color background = isSelected
                    ? table.getSelectionBackground()
                    : row % 2 == 0 || alternate == null
                    ? table.getBackground() : alternate;
            setBackground(background);
            setForeground(isSelected
                    ? table.getSelectionForeground() : table.getForeground());
            setBorder(BorderFactory.createEmptyBorder(0, win11FirstCol && win11Selected ? 13 : 10, 0, 10));
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (!win11Selected) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                // Windows 11 crisp selection boundary
                g.setColor(new Color(126, 180, 226));
                g.drawLine(0, 0, w, 0);
                g.drawLine(0, h - 1, w, h - 1);
                // Windows 11 iconic left accent pill indicator on column 0
                if (win11FirstCol) {
                    g.setColor(ThemeManager.palette().accent());
                    int pillHeight = Math.max(14, h - 16);
                    int pillY = (h - pillHeight) / 2;
                    g.fillRoundRect(3, pillY, 4, pillHeight, 4, 4);
                }
            } finally {
                g.dispose();
            }
        }
    }

    // 密码单元格渲染器
    class PasswordCellRenderer extends PaddingCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setFont(FontManager.monoFont());
            setText("••••••••");
            return this;
        }
    }

    // 收藏星标单元格渲染器
    class FavoriteCellRenderer extends PaddingCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            boolean fav = Boolean.TRUE.equals(value);
            setHorizontalAlignment(SwingConstants.CENTER);
            setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
            setFont(FontManager.bodyFont().deriveFont(Font.PLAIN, 15f));
            setText(fav ? "★" : "☆");
            if (!isSelected) {
                setForeground(fav ? UIUtils.textColor(UIUtils.TextRole.WARNING)
                        : UIUtils.textColor(UIUtils.TextRole.MUTED));
            }
            setToolTipText(fav ? "点击取消收藏" : "点击收藏并置顶");
            return this;
        }
    }
}
