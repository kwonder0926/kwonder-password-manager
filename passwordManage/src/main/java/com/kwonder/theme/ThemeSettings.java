package com.kwonder.theme;

import com.kwonder.storage.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Properties;

public final class ThemeSettings {
    private static final String THEME_KEY = "theme";

    private ThemeSettings() {
    }

    public static ThemeType load() {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(AppPaths.dataDirectory()
                .resolve("theme.properties"))) {
            properties.load(input);
        } catch (IOException ignored) {
            return ThemeType.WINDOWS_11;
        }
        return ThemeType.fromPersistedName(properties.getProperty(THEME_KEY));
    }

    public static void save(ThemeType themeType) {
        Properties properties = new Properties();
        properties.setProperty(THEME_KEY, themeType.getPersistedName());
        try (OutputStream output = Files.newOutputStream(AppPaths.dataDirectory()
                .resolve("theme.properties"))) {
            properties.store(output, "Kwonder Password Manager Theme");
        } catch (IOException e) {
            throw new IllegalStateException("无法保存主题设置", e);
        }
    }
}
