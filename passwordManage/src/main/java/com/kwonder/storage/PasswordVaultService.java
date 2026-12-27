package com.kwonder.storage;

import com.kwonder.model.PasswordEntry;

import javax.crypto.SecretKey;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

/**
 * 应用层入口：打开 SQLite 保险库、执行旧数据迁移、提供条目与分类 CRUD。
 */
public final class PasswordVaultService implements AutoCloseable {

    private final SqliteVault sqliteVault;
    private final PasswordRepository repository;

    private PasswordVaultService(SqliteVault sqliteVault, PasswordRepository repository) {
        this.sqliteVault = sqliteVault;
        this.repository = repository;
    }

    public static PasswordVaultService open(SecretKey masterDerivedKey) throws Exception {
        SqliteVault vault = SqliteVault.open(AppPaths.vaultDatabaseFile());
        PasswordRepository repo = new PasswordRepository(vault.connection(), masterDerivedKey);
        return new PasswordVaultService(vault, repo);
    }

    public void migrateFromLegacyDatIfNeeded(SecretKey masterDerivedKey) throws Exception {
        Path legacy = AppPaths.legacyEncryptedDat();
        LegacyDatMigrator.migrateIfNeeded(legacy, sqliteVault, repository, masterDerivedKey);
    }

    public List<PasswordEntry> loadAll() throws SQLException {
        return repository.findAll();
    }

    public void insert(PasswordEntry entry) throws SQLException {
        repository.insertAutoId(entry);
    }

    public void insertWithId(PasswordEntry entry) throws SQLException {
        repository.insertWithExplicitId(entry);
    }

    public void update(PasswordEntry entry) throws SQLException {
        repository.update(entry);
    }

    public void setFavorite(long id, boolean favorite) throws SQLException {
        repository.setFavorite(id, favorite);
    }

    public void delete(long id) throws SQLException {
        repository.deleteById(id);
    }

    public boolean existsById(long id) throws SQLException {
        return repository.existsById(id);
    }

    public boolean existsBySiteAndUsername(String site, String username) throws SQLException {
        return repository.existsBySiteAndUsername(site, username);
    }

    public boolean existsBySite(String site) throws SQLException {
        return repository.existsBySite(site);
    }

    public List<String> listCategories() throws SQLException {
        return repository.listCategories();
    }

    public void addCategory(String name) throws SQLException {
        repository.addCategory(name);
    }

    public void renameCategory(String oldName, String newName) throws SQLException {
        repository.renameCategory(oldName, newName);
    }

    public void deleteCategory(String name) throws SQLException {
        repository.deleteCategory(name);
    }

    @Override
    public void close() throws Exception {
        sqliteVault.close();
    }
}
