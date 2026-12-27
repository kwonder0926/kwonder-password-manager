package com.kwonder.storage;

import com.kwonder.model.PasswordEntry;
import com.kwonder.util.EncryptionUtil;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.util.List;

/**
 * 从旧版 {@code passwords.dat}（整文件 AES-CBC + Base64 JSON）迁移到 SQLite。
 */
public final class LegacyDatMigrator {

    private LegacyDatMigrator() {
    }

    public static void migrateIfNeeded(Path legacyDat, SqliteVault vault, PasswordRepository repository, SecretKey key) throws Exception {
        if (!Files.isRegularFile(legacyDat)) {
            return;
        }
        if (repository.countEntries() > 0) {
            return;
        }
        byte[] bytes = Files.readAllBytes(legacyDat);
        String encryptedData = new String(bytes, StandardCharsets.UTF_8);
        String json = EncryptionUtil.decrypt(encryptedData, key);
        List<PasswordEntry> entries = LegacyJsonEntriesParser.parse(json);
        if (entries.isEmpty()) {
            return;
        }

        Connection conn = vault.connection();
        boolean prevAuto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            for (PasswordEntry e : entries) {
                if (e.getId() > 0) {
                    repository.insertWithExplicitId(e);
                } else {
                    repository.insertAutoId(e);
                }
            }
            conn.commit();
            backupLegacyFile(legacyDat);
        } catch (Exception e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(prevAuto);
        }
    }

    private static void backupLegacyFile(Path legacyDat) throws java.io.IOException {
        Path bak = legacyDat.resolveSibling(legacyDat.getFileName().toString() + ".bak");
        Files.move(legacyDat, bak, StandardCopyOption.REPLACE_EXISTING);
    }
}
