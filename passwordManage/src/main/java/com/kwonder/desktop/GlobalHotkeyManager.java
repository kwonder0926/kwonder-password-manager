package com.kwonder.desktop;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import com.kwonder.storage.AppPaths;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class GlobalHotkeyManager {

    private static final long PRESSED_STUCK_TIMEOUT_MS = 1500L;
    private static final GlobalHotkeyManager INSTANCE = new GlobalHotkeyManager();

    private NativeKeyListener listener;
    private Window target;
    private Runnable toggleAction;
    private int requiredMask;
    private int requiredKeyCode;
    private volatile boolean hookRegistered;
    private volatile String lastError;
    private volatile boolean isHotkeyPressed = false;
    private volatile long lastPressedAtMs = 0L;

    private static final Map<String, String> SYSTEM_SHORTCUTS = new HashMap<>();
    static {
        // 必须在任何代码触发 GlobalScreen 类加载之前设置可写目录，
        // 否则 jnativehook 在 Program Files 只读目录下解压 DLL 会直接抛 UnsatisfiedLinkError。
        configureNativeLibraryPath();

        // 关闭 jnativehook 的日志输出
        Logger logger = Logger.getLogger("com.github.kwhat.jnativehook");
        logger.setLevel(Level.OFF);
        logger.setUseParentHandlers(false);

        // 常用系统快捷键
        SYSTEM_SHORTCUTS.put("CTRL+C", "复制");
        SYSTEM_SHORTCUTS.put("CTRL+V", "粘贴");
        SYSTEM_SHORTCUTS.put("CTRL+X", "剪切");
        SYSTEM_SHORTCUTS.put("CTRL+Z", "撤销");
        SYSTEM_SHORTCUTS.put("CTRL+Y", "重做");
        SYSTEM_SHORTCUTS.put("CTRL+A", "全选");
        SYSTEM_SHORTCUTS.put("CTRL+S", "保存");
        SYSTEM_SHORTCUTS.put("CTRL+F", "查找");
        SYSTEM_SHORTCUTS.put("CTRL+P", "打印");
        SYSTEM_SHORTCUTS.put("CTRL+W", "关闭当前窗口/标签");
        SYSTEM_SHORTCUTS.put("CTRL+T", "新建标签");
        SYSTEM_SHORTCUTS.put("CTRL+N", "新建窗口/文件");
        SYSTEM_SHORTCUTS.put("CTRL+O", "打开文件");
        SYSTEM_SHORTCUTS.put("CTRL+ALT+DELETE", "系统安全选项/任务管理器");
        SYSTEM_SHORTCUTS.put("CTRL+SHIFT+ESC", "任务管理器");
        SYSTEM_SHORTCUTS.put("ALT+F4", "关闭应用程序");
        SYSTEM_SHORTCUTS.put("ALT+TAB", "切换窗口");
        SYSTEM_SHORTCUTS.put("ALT+SPACE", "系统菜单");
        SYSTEM_SHORTCUTS.put("WIN+D", "显示桌面");
        SYSTEM_SHORTCUTS.put("WIN+R", "运行对话框");
        SYSTEM_SHORTCUTS.put("WIN+E", "文件资源管理器");
        SYSTEM_SHORTCUTS.put("WIN+L", "锁定电脑");
        SYSTEM_SHORTCUTS.put("WIN+S", "搜索");
        SYSTEM_SHORTCUTS.put("WIN+I", "设置");
        SYSTEM_SHORTCUTS.put("WIN+X", "快捷链接菜单");
        SYSTEM_SHORTCUTS.put("WIN+PAUSE", "系统属性");
    }

    private GlobalHotkeyManager() {
    }

    public static GlobalHotkeyManager get() {
        return INSTANCE;
    }

    /**
     * 将 JNativeHook 的本地库解压目录指向可写的用户目录，避免安装在
     * Program Files 等只读目录时因权限不足导致全局快捷键静默失效。
     */
    public static void configureNativeLibraryPath() {
        String existing = System.getProperty("jnativehook.lib.path");
        if (existing != null && !existing.isBlank()) {
            return;
        }
        Path candidate = resolveWritableNativeDir();
        if (candidate != null) {
            System.setProperty("jnativehook.lib.path", candidate.toString());
        }
    }

    private static Path resolveWritableNativeDir() {
        Path primary = AppPaths.dataDirectory().resolve("native");
        if (ensureWritableDirectory(primary)) {
            return primary;
        }
        String tmpDir = System.getProperty("java.io.tmpdir");
        if (tmpDir != null && !tmpDir.isBlank()) {
            Path fallback = Paths.get(tmpDir, "KwonderPasswordManager", "native")
                    .toAbsolutePath().normalize();
            if (ensureWritableDirectory(fallback)) {
                return fallback;
            }
        }
        return null;
    }

    private static boolean ensureWritableDirectory(Path dir) {
        try {
            Files.createDirectories(dir);
            return Files.isDirectory(dir) && Files.isWritable(dir);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static synchronized void ensureNativeHookRegistered() throws Throwable {
        configureNativeLibraryPath();
        if (!GlobalScreen.isNativeHookRegistered()) {
            GlobalScreen.registerNativeHook();
        }
    }

    public boolean isHookRegistered() {
        return hookRegistered;
    }

    public String getLastError() {
        return lastError;
    }

    public enum HotkeyPreset {
        NONE("禁用", 0, -1),
        CTRL_SHIFT_P("Ctrl + Shift + P",
                NativeKeyEvent.CTRL_MASK | NativeKeyEvent.SHIFT_MASK,
                NativeKeyEvent.VC_P),
        CTRL_ALT_P("Ctrl + Alt + P",
                NativeKeyEvent.CTRL_MASK | NativeKeyEvent.ALT_MASK,
                NativeKeyEvent.VC_P),
        ALT_F12("Alt + F12",
                NativeKeyEvent.ALT_MASK,
                NativeKeyEvent.VC_F12),
        CTRL_SHIFT_A("Ctrl + Shift + A",
                NativeKeyEvent.CTRL_MASK | NativeKeyEvent.SHIFT_MASK,
                NativeKeyEvent.VC_A),
        CTRL_ALT_S("Ctrl + Alt + S",
                NativeKeyEvent.CTRL_MASK | NativeKeyEvent.ALT_MASK,
                NativeKeyEvent.VC_S),
        ALT_F1("Alt + F1",
                NativeKeyEvent.ALT_MASK,
                NativeKeyEvent.VC_F1);

        private final String label;
        private final int mask;
        private final int keyCode;

        HotkeyPreset(String label, int mask, int keyCode) {
            this.label = label;
            this.mask = mask;
            this.keyCode = keyCode;
        }

        public String getLabel() {
            return label;
        }

        public int getMask() {
            return mask;
        }

        public int getKeyCode() {
            return keyCode;
        }

        public static HotkeyPreset fromId(String id) {
            if (id == null) {
                return NONE;
            }
            for (HotkeyPreset p : values()) {
                if (p.name().equals(id)) {
                    return p;
                }
            }
            return NONE;
        }
    }

    public static String formatHotkey(int mask, int keyCode) {
        if (keyCode < 0) return "未设置";
        StringBuilder sb = new StringBuilder();
        if ((mask & NativeKeyEvent.CTRL_MASK) != 0) sb.append("Ctrl + ");
        if ((mask & NativeKeyEvent.ALT_MASK) != 0) sb.append("Alt + ");
        if ((mask & NativeKeyEvent.SHIFT_MASK) != 0) sb.append("Shift + ");
        if ((mask & NativeKeyEvent.META_MASK) != 0) sb.append("Win + ");
        sb.append(nativeKeyText(keyCode));
        return sb.toString();
    }

    private static String nativeKeyText(int keyCode) {
        switch (keyCode) {
            case NativeKeyEvent.VC_SPACE: return "Space";
            case NativeKeyEvent.VC_ENTER: return "Enter";
            case NativeKeyEvent.VC_BACKSPACE: return "Backspace";
            case NativeKeyEvent.VC_TAB: return "Tab";
            case NativeKeyEvent.VC_ESCAPE: return "Esc";
            case NativeKeyEvent.VC_DELETE: return "Delete";
            case NativeKeyEvent.VC_INSERT: return "Insert";
            case NativeKeyEvent.VC_HOME: return "Home";
            case NativeKeyEvent.VC_END: return "End";
            case NativeKeyEvent.VC_PAGE_UP: return "PageUp";
            case NativeKeyEvent.VC_PAGE_DOWN: return "PageDown";
            case NativeKeyEvent.VC_UP: return "Up";
            case NativeKeyEvent.VC_DOWN: return "Down";
            case NativeKeyEvent.VC_LEFT: return "Left";
            case NativeKeyEvent.VC_RIGHT: return "Right";
            case NativeKeyEvent.VC_F1: return "F1";
            case NativeKeyEvent.VC_F2: return "F2";
            case NativeKeyEvent.VC_F3: return "F3";
            case NativeKeyEvent.VC_F4: return "F4";
            case NativeKeyEvent.VC_F5: return "F5";
            case NativeKeyEvent.VC_F6: return "F6";
            case NativeKeyEvent.VC_F7: return "F7";
            case NativeKeyEvent.VC_F8: return "F8";
            case NativeKeyEvent.VC_F9: return "F9";
            case NativeKeyEvent.VC_F10: return "F10";
            case NativeKeyEvent.VC_F11: return "F11";
            case NativeKeyEvent.VC_F12: return "F12";
            case NativeKeyEvent.VC_0: return "0";
            case NativeKeyEvent.VC_1: return "1";
            case NativeKeyEvent.VC_2: return "2";
            case NativeKeyEvent.VC_3: return "3";
            case NativeKeyEvent.VC_4: return "4";
            case NativeKeyEvent.VC_5: return "5";
            case NativeKeyEvent.VC_6: return "6";
            case NativeKeyEvent.VC_7: return "7";
            case NativeKeyEvent.VC_8: return "8";
            case NativeKeyEvent.VC_9: return "9";
        }
        
        String text = NativeKeyEvent.getKeyText(keyCode);
        if (text == null || text.isEmpty() || text.equalsIgnoreCase("Unknown")) {
            return "Key_" + keyCode;
        }
        if (text.length() == 1) return text.toUpperCase();
        return text;
    }

    public static String detectConflict(int mask, int keyCode) {
        String keyStr = formatHotkeyForCheck(mask, keyCode);
        return SYSTEM_SHORTCUTS.get(keyStr);
    }

    private static String formatHotkeyForCheck(int mask, int keyCode) {
        StringBuilder sb = new StringBuilder();
        if ((mask & NativeKeyEvent.CTRL_MASK) != 0) sb.append("CTRL+");
        if ((mask & NativeKeyEvent.ALT_MASK) != 0) sb.append("ALT+");
        if ((mask & NativeKeyEvent.SHIFT_MASK) != 0) sb.append("SHIFT+");
        if ((mask & NativeKeyEvent.META_MASK) != 0) sb.append("WIN+");
        sb.append(nativeKeyText(keyCode).toUpperCase());
        return sb.toString();
    }

    public synchronized void apply(Window frame, GuiSettings settings) {
        apply(frame, settings, this.toggleAction);
    }

    public synchronized void apply(Window frame, GuiSettings settings, Runnable customToggleAction) {
        stop();
        if (customToggleAction != null) {
            this.toggleAction = customToggleAction;
        }
        this.lastError = null;
        if (frame == null || settings == null || !settings.isGlobalHotkeyEnabled()) {
            return;
        }

        int mask;
        int keyCode;

        if (settings.isUseCustomHotkey() && settings.getHotkeyKeyCode() >= 0) {
            mask = settings.getHotkeyMask();
            keyCode = settings.getHotkeyKeyCode();
        } else {
            HotkeyPreset preset = HotkeyPreset.fromId(settings.getHotkeyPresetId());
            if (preset == HotkeyPreset.NONE || preset.getKeyCode() < 0) {
                return;
            }
            mask = preset.getMask();
            keyCode = preset.getKeyCode();
        }

        if (keyCode < 0) return;

        // 规范化 mask，只保留我们要关心的位
        int normalizedMask = normalizeModifiers(mask);

        this.target = frame;
        this.requiredMask = normalizedMask;
        this.requiredKeyCode = keyCode;

        NativeKeyListener newListener = new NativeKeyListener() {
            @Override
            public void nativeKeyPressed(NativeKeyEvent e) {
                if (e.getKeyCode() != requiredKeyCode) {
                    return;
                }

                if (normalizeModifiers(e.getModifiers()) != requiredMask) {
                    return;
                }

                long now = System.currentTimeMillis();
                if (!isHotkeyPressed || (now - lastPressedAtMs) > PRESSED_STUCK_TIMEOUT_MS) {
                    isHotkeyPressed = true;
                    lastPressedAtMs = now;
                    Runnable action = toggleAction;
                    Window currentTarget = target;
                    SwingUtilities.invokeLater(() -> {
                        if (action != null) {
                            action.run();
                        } else {
                            toggleWindow(currentTarget);
                        }
                    });
                }
            }

            @Override
            public void nativeKeyReleased(NativeKeyEvent e) {
                if (e.getKeyCode() == requiredKeyCode) {
                    isHotkeyPressed = false;
                }
            }
        };

        try {
            ensureNativeHookRegistered();
            GlobalScreen.addNativeKeyListener(newListener);
            listener = newListener;
            hookRegistered = true;
        } catch (Throwable ex) {
            // 权限受限或安全软件拦截时，注册失败不应影响主界面可用性
            lastError = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            System.err.println("[Hotkey] 全局快捷键注册失败（已忽略，不影响主界面）: " + ex);
            listener = null;
            hookRegistered = false;
        }
    }

    private static int normalizeModifiers(int modifiers) {
        int normalized = 0;
        if ((modifiers & NativeKeyEvent.CTRL_MASK) != 0) normalized |= NativeKeyEvent.CTRL_MASK;
        if ((modifiers & NativeKeyEvent.SHIFT_MASK) != 0) normalized |= NativeKeyEvent.SHIFT_MASK;
        if ((modifiers & NativeKeyEvent.ALT_MASK) != 0) normalized |= NativeKeyEvent.ALT_MASK;
        if ((modifiers & NativeKeyEvent.META_MASK) != 0) normalized |= NativeKeyEvent.META_MASK;
        return normalized;
    }

    private static void toggleWindow(Window w) {
        if (w == null) return;

        if (w instanceof JFrame f) {
            boolean isVisible = f.isVisible();
            boolean isMinimized = (f.getExtendedState() & JFrame.ICONIFIED) != 0;
            boolean isActive = f.isActive();

            // 如果窗口不可见、被最小化，或者不是当前活动窗口，则唤至最前
            if (!isVisible || isMinimized || !isActive) {
                f.setExtendedState(f.getExtendedState() & ~JFrame.ICONIFIED);
                f.setVisible(true);
                f.toFront();
                f.requestFocus();
                f.setAlwaysOnTop(true);
                f.setAlwaysOnTop(false);
                f.repaint();
            } else {
                // 如果窗口已经在最前且是活动状态，则最小化
                f.setExtendedState(f.getExtendedState() | JFrame.ICONIFIED);
            }
        } else {
            if (!w.isVisible() || !w.isActive()) {
                w.setVisible(true);
                w.toFront();
                w.requestFocus();
                w.setAlwaysOnTop(true);
                w.setAlwaysOnTop(false);
            } else {
                w.setVisible(false);
            }
        }
    }

    public synchronized void stop() {
        if (listener != null) {
            try {
                GlobalScreen.removeNativeKeyListener(listener);
            } catch (Exception ignored) {
            }
            listener = null;
        }
        target = null;
        isHotkeyPressed = false;
        lastPressedAtMs = 0L;
    }

    /**
     * 程序彻底退出时调用，释放所有资源。
     */
    public synchronized void shutdown() {
        stop();
        try {
            if (GlobalScreen.isNativeHookRegistered()) {
                GlobalScreen.unregisterNativeHook();
            }
        } catch (Throwable ignored) {
            // 注销失败或钩子未注册时，不影响进程退出
        } finally {
            hookRegistered = false;
        }
    }
}
