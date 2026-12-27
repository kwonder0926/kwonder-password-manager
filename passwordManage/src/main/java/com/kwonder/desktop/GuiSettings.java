package com.kwonder.desktop;

import com.kwonder.storage.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * 非敏感界面选项：单实例唤醒端口、全局快捷键等。
 */
public final class GuiSettings {

    private boolean singleInstanceEnabled = true;
    private int activationPort = 58473;
    private boolean minimizeToTrayOnClose = false;
    private boolean globalHotkeyEnabled;
    /** 预设 id，见 {@link GlobalHotkeyManager.HotkeyPreset} */
    private String hotkeyPresetId = "CTRL_SHIFT_P";
    /** 自定义快捷键修饰键 */
    private int hotkeyMask = -1;
    /** 自定义快捷键键码 */
    private int hotkeyKeyCode = -1;
    /** 是否使用自定义快捷键 */
    private boolean useCustomHotkey = false;
    /** 表格当前排序；-1/NONE 表示默认顺序（收藏置顶 + 创建时间倒序） */
    private int tableSortColumn = -1;
    private String tableSortOrder = "NONE";
    /** 左侧分类栏是否折叠 */
    private boolean sidebarCollapsed = false;

    public boolean isSingleInstanceEnabled() {
        return singleInstanceEnabled;
    }

    public void setSingleInstanceEnabled(boolean singleInstanceEnabled) {
        this.singleInstanceEnabled = singleInstanceEnabled;
    }

    public int getActivationPort() {
        return activationPort;
    }

    public void setActivationPort(int activationPort) {
        this.activationPort = activationPort;
    }

    public boolean isMinimizeToTrayOnClose() {
        return minimizeToTrayOnClose;
    }

    public void setMinimizeToTrayOnClose(boolean minimizeToTrayOnClose) {
        this.minimizeToTrayOnClose = minimizeToTrayOnClose;
    }

    public boolean isGlobalHotkeyEnabled() {
        return globalHotkeyEnabled;
    }

    public void setGlobalHotkeyEnabled(boolean globalHotkeyEnabled) {
        this.globalHotkeyEnabled = globalHotkeyEnabled;
    }

    public String getHotkeyPresetId() {
        return hotkeyPresetId;
    }

    public void setHotkeyPresetId(String hotkeyPresetId) {
        this.hotkeyPresetId = hotkeyPresetId != null ? hotkeyPresetId : "NONE";
    }

    public int getHotkeyMask() {
        return hotkeyMask;
    }

    public void setHotkeyMask(int hotkeyMask) {
        this.hotkeyMask = hotkeyMask;
    }

    public int getHotkeyKeyCode() {
        return hotkeyKeyCode;
    }

    public void setHotkeyKeyCode(int hotkeyKeyCode) {
        this.hotkeyKeyCode = hotkeyKeyCode;
    }

    public boolean isUseCustomHotkey() {
        return useCustomHotkey;
    }

    public void setUseCustomHotkey(boolean useCustomHotkey) {
        this.useCustomHotkey = useCustomHotkey;
    }

    public int getTableSortColumn() {
        return tableSortColumn;
    }

    public void setTableSortColumn(int tableSortColumn) {
        this.tableSortColumn = tableSortColumn;
    }

    public String getTableSortOrder() {
        return tableSortOrder;
    }

    public void setTableSortOrder(String tableSortOrder) {
        this.tableSortOrder = normalizeSortOrder(tableSortOrder);
    }

    public boolean isSidebarCollapsed() {
        return sidebarCollapsed;
    }

    public void setSidebarCollapsed(boolean sidebarCollapsed) {
        this.sidebarCollapsed = sidebarCollapsed;
    }

    private static String normalizeSortOrder(String value) {
        if ("ASCENDING".equalsIgnoreCase(value) || "DESCENDING".equalsIgnoreCase(value)) {
            return value.toUpperCase(java.util.Locale.ROOT);
        }
        return "NONE";
    }

    public static GuiSettings load() {
        GuiSettings g = new GuiSettings();
        Path p = AppPaths.guiSettingsFile();
        if (!Files.isRegularFile(p)) {
            return g;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(p)) {
            props.load(in);
        } catch (IOException ignored) {
            return g;
        }
        g.singleInstanceEnabled = Boolean.parseBoolean(props.getProperty("singleInstance", "true"));
        g.minimizeToTrayOnClose = Boolean.parseBoolean(props.getProperty("close.minimizeToTray", "false"));
        try {
            g.activationPort = Integer.parseInt(props.getProperty("activationPort", "58473"));
            if (g.activationPort < 1024 || g.activationPort > 65535) {
                g.activationPort = 58473;
            }
        } catch (NumberFormatException e) {
            g.activationPort = 58473;
        }
        g.globalHotkeyEnabled = Boolean.parseBoolean(props.getProperty("globalHotkey.enabled", "false"));
        g.hotkeyPresetId = props.getProperty("globalHotkey.preset", "CTRL_SHIFT_P");
        g.useCustomHotkey = Boolean.parseBoolean(props.getProperty("globalHotkey.useCustom", "false"));
        try {
            g.hotkeyMask = Integer.parseInt(props.getProperty("globalHotkey.mask", "-1"));
        } catch (NumberFormatException e) {
            g.hotkeyMask = -1;
        }
        try {
            g.hotkeyKeyCode = Integer.parseInt(props.getProperty("globalHotkey.keyCode", "-1"));
        } catch (NumberFormatException e) {
            g.hotkeyKeyCode = -1;
        }
        try {
            g.tableSortColumn = Integer.parseInt(props.getProperty("table.sort.column", "-1"));
        } catch (NumberFormatException e) {
            g.tableSortColumn = -1;
        }
        int sortSchemaVersion = 1;
        try {
            sortSchemaVersion = Integer.parseInt(props.getProperty("table.sort.version", "1"));
        } catch (NumberFormatException ignored) {
        }
        // v2 在模型第 1 列新增了收藏星标列，旧版排序列索引 >= 1 需自动右移一位
        if (sortSchemaVersion < 2 && g.tableSortColumn >= 1) {
            g.tableSortColumn += 1;
        }
        g.tableSortOrder = normalizeSortOrder(props.getProperty("table.sort.order", "NONE"));
        g.sidebarCollapsed = Boolean.parseBoolean(props.getProperty("sidebar.collapsed", "false"));
        return g;
    }

    public void save() throws IOException {
        Properties props = new Properties();
        props.setProperty("singleInstance", String.valueOf(singleInstanceEnabled));
        props.setProperty("activationPort", String.valueOf(activationPort));
        props.setProperty("close.minimizeToTray", String.valueOf(minimizeToTrayOnClose));
        props.setProperty("globalHotkey.enabled", String.valueOf(globalHotkeyEnabled));
        props.setProperty("globalHotkey.preset", hotkeyPresetId != null ? hotkeyPresetId : "NONE");
        props.setProperty("globalHotkey.useCustom", String.valueOf(useCustomHotkey));
        props.setProperty("globalHotkey.mask", String.valueOf(hotkeyMask));
        props.setProperty("globalHotkey.keyCode", String.valueOf(hotkeyKeyCode));
        props.setProperty("table.sort.column", String.valueOf(tableSortColumn));
        props.setProperty("table.sort.order", tableSortOrder);
        props.setProperty("table.sort.version", "2");
        props.setProperty("sidebar.collapsed", String.valueOf(sidebarCollapsed));
        Path p = AppPaths.guiSettingsFile();
        try (OutputStream out = Files.newOutputStream(p)) {
            props.store(out, "Password Manager GUI");
        }
    }
}
