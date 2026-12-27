package com.kwonder.desktop;

import com.kwonder.theme.ThemeManager;
import com.kwonder.ui.AppIconFactory;
import com.kwonder.ui.FontManager;

import java.awt.AWTException;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BooleanSupplier;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * 管理系统通知区域图标。窗口隐藏、最小化或仅剩登录框时，
 * 用户仍可通过托盘图标确认程序正在运行并重新打开窗口。
 */
public final class TrayManager {
    private static final long POPUP_DEBOUNCE_MILLIS = 250L;

    private final Runnable openAction;
    private final Runnable lockAction;
    private final Runnable exitAction;
    private final BooleanSupplier unlockedCheck;

    private SystemTray systemTray;
    private TrayIcon trayIcon;
    private JPopupMenu trayMenu;
    private JMenuItem lockItem;
    private JWindow menuAnchor;
    private long lastPopupRequest;
    private boolean installed;

    public TrayManager(Runnable openAction, Runnable lockAction, Runnable exitAction,
                       BooleanSupplier unlockedCheck) {
        this.openAction = openAction;
        this.lockAction = lockAction;
        this.exitAction = exitAction;
        this.unlockedCheck = unlockedCheck;
    }

    public void install() {
        if (installed || !SystemTray.isSupported()) {
            return;
        }

        createTrayMenu();
        trayIcon = new TrayIcon(AppIconFactory.trayIconImage(),
                "可豌豆的密码管理工具");
        trayIcon.setImageAutoSize(true);
        trayIcon.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleTrayMouse(e);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                handleTrayMouse(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                handleTrayMouse(e);
            }
        });

        systemTray = SystemTray.getSystemTray();
        try {
            systemTray.add(trayIcon);
            installed = true;
            refreshMenuState();
        } catch (AWTException ex) {
            System.err.println("无法添加系统托盘图标: " + ex.getMessage());
            trayIcon = null;
            systemTray = null;
        }
    }

    private void createTrayMenu() {
        trayMenu = new JPopupMenu();
        trayMenu.setLightWeightPopupEnabled(false);
        trayMenu.setFocusable(true);
        ThemeManager.registerThemeAwarePopup(trayMenu);

        JMenuItem openItem = createMenuItem("打开密码库", openAction);
        lockItem = createMenuItem("锁定密码库", lockAction);
        JMenuItem exitItem = createMenuItem("退出", exitAction);
        trayMenu.add(openItem);
        trayMenu.add(lockItem);
        trayMenu.addSeparator();
        trayMenu.add(exitItem);
        trayMenu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                hideMenuAnchor();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                hideMenuAnchor();
            }
        });
    }

    private JMenuItem createMenuItem(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        FontManager.applyFont(item, FontManager.Role.MENU);
        item.addActionListener(e -> {
            hideTrayMenu();
            SwingUtilities.invokeLater(action);
        });
        return item;
    }

    private void handleTrayMouse(MouseEvent event) {
        if (!installed) {
            return;
        }
        if (event.getButton() == MouseEvent.BUTTON1) {
            if (event.getID() == MouseEvent.MOUSE_CLICKED) {
                hideTrayMenu();
                openAction.run();
            }
            return;
        }
        if (event.getButton() != MouseEvent.BUTTON3 && !event.isPopupTrigger()) {
            return;
        }
        if (event.getID() == MouseEvent.MOUSE_CLICKED
                && trayMenu != null && trayMenu.isShowing()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastPopupRequest < POPUP_DEBOUNCE_MILLIS) {
            return;
        }
        lastPopupRequest = now;
        Point location = MouseInfo.getPointerInfo() == null
                ? new Point(event.getXOnScreen(), event.getYOnScreen())
                : MouseInfo.getPointerInfo().getLocation();
        SwingUtilities.invokeLater(() -> showTrayMenuAt(location));
    }

    void showTrayMenuAt(Point screenPoint) {
        if (!installed || trayMenu == null || screenPoint == null) {
            return;
        }
        if (trayMenu.isShowing()) {
            hideTrayMenu();
            return;
        }

        refreshMenuState();
        Dimension preferred = trayMenu.getPreferredSize();
        Rectangle available = availableBounds(screenPoint);
        int gap = 8;
        int x = screenPoint.x - preferred.width + 12;
        int y = screenPoint.y - preferred.height - gap;
        if (y < available.y) {
            y = screenPoint.y + gap;
        }
        x = Math.max(available.x, Math.min(x, available.x + available.width - preferred.width));
        y = Math.max(available.y, Math.min(y, available.y + available.height - preferred.height));

        ensureMenuAnchor();
        menuAnchor.setLocation(x, y);
        if (!menuAnchor.isShowing()) {
            menuAnchor.setVisible(true);
        }
        trayMenu.show(menuAnchor, 0, 0);
        trayMenu.requestFocusInWindow();
    }

    private void ensureMenuAnchor() {
        if (menuAnchor != null) {
            return;
        }
        menuAnchor = new JWindow();
        menuAnchor.setType(java.awt.Window.Type.POPUP);
        menuAnchor.setFocusableWindowState(false);
        menuAnchor.setAlwaysOnTop(true);
        menuAnchor.setSize(1, 1);
    }

    private void hideTrayMenu() {
        if (trayMenu != null && trayMenu.isShowing()) {
            trayMenu.setVisible(false);
        }
        hideMenuAnchor();
    }

    private void hideMenuAnchor() {
        if (menuAnchor != null && menuAnchor.isShowing()) {
            menuAnchor.setVisible(false);
        }
    }

    private static Rectangle availableBounds(Point point) {
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        GraphicsConfiguration configuration = null;
        for (GraphicsDevice device : environment.getScreenDevices()) {
            GraphicsConfiguration candidate = device.getDefaultConfiguration();
            if (candidate.getBounds().contains(point)) {
                configuration = candidate;
                break;
            }
        }
        if (configuration == null) {
            configuration = environment.getDefaultScreenDevice().getDefaultConfiguration();
        }

        Rectangle bounds = configuration.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
        return new Rectangle(
                bounds.x + insets.left,
                bounds.y + insets.top,
                Math.max(1, bounds.width - insets.left - insets.right),
                Math.max(1, bounds.height - insets.top - insets.bottom));
    }

    public boolean isInstalled() {
        return installed;
    }

    public void refreshIcon() {
        if (trayIcon != null) {
            trayIcon.setImage(AppIconFactory.trayIconImage());
        }
    }

    public void refreshMenuState() {
        if (lockItem != null) {
            lockItem.setEnabled(unlockedCheck.getAsBoolean());
        }
    }

    public void dispose() {
        hideTrayMenu();
        if (systemTray != null && trayIcon != null) {
            systemTray.remove(trayIcon);
        }
        if (menuAnchor != null) {
            menuAnchor.dispose();
            menuAnchor = null;
        }
        trayIcon = null;
        systemTray = null;
        trayMenu = null;
        lockItem = null;
        installed = false;
    }
}
