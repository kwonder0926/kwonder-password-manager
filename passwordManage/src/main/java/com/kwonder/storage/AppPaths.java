package com.kwonder.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 用户数据文件路径；程序目录保持只读，避免 Program Files 权限问题。
 */
public final class AppPaths {
    private static final String APP_DIR_NAME = "KwonderPasswordManager";
    private static final Path DATA_DIR = resolveDataDirectory();
    /** 旧版整库加密 JSON 文件（迁移成功后重命名为 .bak） */
    /** 界面与单实例、快捷键等非敏感选项 */

    private AppPaths() {
    }

    public static synchronized void initialize() throws IOException {
        Files.createDirectories(DATA_DIR);
        migratePortableFilesIfNeeded();
    }

    public static Path dataDirectory() {
        return DATA_DIR;
    }

    public static Path configFile() {
        return DATA_DIR.resolve("config.dat");
    }

    public static Path vaultDatabaseFile() {
        return DATA_DIR.resolve("vault.db");
    }

    public static Path legacyEncryptedDat() {
        return DATA_DIR.resolve("passwords.dat");
    }

    public static Path guiSettingsFile() {
        return DATA_DIR.resolve("gui.properties");
    }

    private static Path resolveDataDirectory() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.trim().isEmpty()) {
            return Paths.get(appData, APP_DIR_NAME).toAbsolutePath().normalize();
        }
        return Paths.get(System.getProperty("user.home", "."), "." + APP_DIR_NAME)
                .toAbsolutePath().normalize();
    }

    private static void migratePortableFilesIfNeeded() throws IOException {
        for (Path root : candidateLegacyRoots()) {
            copyIfAbsent(root.resolve("config.dat"), configFile());
            copyIfAbsent(root.resolve("vault.db"), vaultDatabaseFile());
            copyIfAbsent(root.resolve("vault.db-wal"), DATA_DIR.resolve("vault.db-wal"));
            copyIfAbsent(root.resolve("vault.db-shm"), DATA_DIR.resolve("vault.db-shm"));
            copyIfAbsent(root.resolve("passwords.dat"), legacyEncryptedDat());
            copyIfAbsent(root.resolve("gui.properties"), guiSettingsFile());
        }
    }

    private static void copyIfAbsent(Path source, Path target) throws IOException {
        if (!Files.isRegularFile(source) || Files.exists(target)) {
            return;
        }
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static List<Path> candidateLegacyRoots() {
        Set<Path> roots = new LinkedHashSet<>();
        addIfExists(roots, Paths.get(System.getProperty("user.dir", ".")));

        Optional<String> command = ProcessHandle.current().info().command();
        if (command.isPresent()) {
            Path parent = Paths.get(command.get()).getParent();
            for (int i = 0; i < 4 && parent != null; i++) {
                addIfExists(roots, parent);
                parent = parent.getParent();
            }
        }
        return new ArrayList<>(roots);
    }

    private static void addIfExists(Set<Path> roots, Path path) {
        if (path != null && Files.isDirectory(path)) {
            roots.add(path.toAbsolutePath().normalize());
        }
    }
}
