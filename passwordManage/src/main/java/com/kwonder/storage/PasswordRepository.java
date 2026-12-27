package com.kwonder.storage;

import com.kwonder.model.CustomField;
import com.kwonder.model.EntryType;
import com.kwonder.model.PasswordEntry;
import com.kwonder.model.PasswordHistory;
import com.kwonder.util.EncryptionUtil;

import javax.crypto.SecretKey;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 密码条目的 SQLite 持久化：明文元数据 + 字段级 AES-256-GCM 加密后的密码、历史密码与自定义字段值。
 */
public final class PasswordRepository {

    private final Connection connection;
    private final SecretKey secretKey;

    public PasswordRepository(Connection connection, SecretKey secretKey) {
        this.connection = connection;
        this.secretKey = secretKey;
    }

    public long countEntries() throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM entries")) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    public boolean existsById(long id) throws SQLException {
        String sql = "SELECT 1 FROM entries WHERE id = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsBySiteAndUsername(String site, String username) throws SQLException {
        String sql = "SELECT 1 FROM entries WHERE site = ? AND username = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nz(site));
            ps.setString(2, nz(username));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsBySite(String site) throws SQLException {
        String sql = "SELECT 1 FROM entries WHERE site = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nz(site));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<PasswordEntry> findAll() throws SQLException {
        Map<Long, PasswordEntry> byId = new LinkedHashMap<>();
        String sql = "SELECT id, entry_type, category, favorite, site, url, username, password_cipher, "
                + "notes, created_at, modified_at FROM entries ORDER BY favorite DESC, created_at DESC, id DESC";
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                long id = rs.getLong("id");
                EntryType entryType = EntryType.fromPersisted(rs.getString("entry_type"));
                String category = PasswordEntry.normalizeCategory(rs.getString("category"));
                boolean favorite = rs.getInt("favorite") != 0;
                String site = rs.getString("site");
                String url = rs.getString("url");
                String username = rs.getString("username");
                String passCipher = rs.getString("password_cipher");
                String plain = EncryptionUtil.decryptSecretField(passCipher, secretKey);
                String notes = rs.getString("notes");
                String created = rs.getString("created_at");
                String modified = rs.getString("modified_at");
                List<CustomField> customFields = loadCustomFields(id);
                List<PasswordHistory> histories = loadHistories(id);
                PasswordEntry entry = PasswordEntry.restore(
                        id, entryType, category, favorite,
                        site, url, username, plain, notes, created, modified,
                        customFields, histories);
                byId.put(id, entry);
            }
        }
        return new ArrayList<>(byId.values());
    }

    private List<PasswordHistory> loadHistories(long entryId) throws SQLException {
        List<PasswordHistory> list = new ArrayList<>();
        // id DESC 确保最新替换掉的旧密码位于 index 0（同时兼容旧版尾插记录）
        String sql = "SELECT changed_at, password_cipher FROM password_history WHERE entry_id = ? ORDER BY id DESC";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, entryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String ts = rs.getString("changed_at");
                    String cipher = rs.getString("password_cipher");
                    String plain = EncryptionUtil.decryptSecretField(cipher, secretKey);
                    list.add(new PasswordHistory(ts, plain));
                }
            }
        }
        return list;
    }

    private List<CustomField> loadCustomFields(long entryId) throws SQLException {
        List<CustomField> list = new ArrayList<>();
        String sql = "SELECT field_name, field_value_cipher, sensitive FROM custom_fields "
                + "WHERE entry_id = ? ORDER BY sort_order ASC, id ASC";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, entryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString("field_name");
                    String cipher = rs.getString("field_value_cipher");
                    String value = EncryptionUtil.decryptSecretField(cipher, secretKey);
                    boolean sensitive = rs.getInt("sensitive") != 0;
                    list.add(new CustomField(name, value, sensitive));
                }
            }
        }
        return list;
    }

    public void insertAutoId(PasswordEntry entry) throws SQLException {
        String sql = "INSERT INTO entries (entry_type, category, favorite, site, url, username, "
                + "password_cipher, notes, created_at, modified_at) VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entry.getEntryType().getPersistedValue());
            ps.setString(2, PasswordEntry.normalizeCategory(entry.getCategory()));
            ps.setInt(3, entry.isFavorite() ? 1 : 0);
            ps.setString(4, nz(entry.getSite()));
            ps.setString(5, nz(entry.getUrl()));
            ps.setString(6, nz(entry.getUsername()));
            ps.setString(7, EncryptionUtil.encryptSecretField(entry.getPassword(), secretKey));
            ps.setString(8, nz(entry.getNotes()));
            ps.setString(9, nz(entry.getCreatedTime()));
            ps.setString(10, nz(entry.getModifiedTime()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    entry.setId(keys.getLong(1));
                }
            }
        }
        replaceCustomFields(entry.getId(), entry.getCustomFields());
        replaceHistories(entry.getId(), entry.getHistory());
        ensureCategoryExists(entry.getCategory());
    }

    public void insertWithExplicitId(PasswordEntry entry) throws SQLException {
        String sql = "INSERT INTO entries (id, entry_type, category, favorite, site, url, username, "
                + "password_cipher, notes, created_at, modified_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, entry.getId());
            ps.setString(2, entry.getEntryType().getPersistedValue());
            ps.setString(3, PasswordEntry.normalizeCategory(entry.getCategory()));
            ps.setInt(4, entry.isFavorite() ? 1 : 0);
            ps.setString(5, nz(entry.getSite()));
            ps.setString(6, nz(entry.getUrl()));
            ps.setString(7, nz(entry.getUsername()));
            ps.setString(8, EncryptionUtil.encryptSecretField(entry.getPassword(), secretKey));
            ps.setString(9, nz(entry.getNotes()));
            ps.setString(10, nz(entry.getCreatedTime()));
            ps.setString(11, nz(entry.getModifiedTime()));
            ps.executeUpdate();
        }
        replaceCustomFields(entry.getId(), entry.getCustomFields());
        replaceHistories(entry.getId(), entry.getHistory());
        ensureCategoryExists(entry.getCategory());
    }

    public void update(PasswordEntry entry) throws SQLException {
        String sql = "UPDATE entries SET entry_type=?, category=?, favorite=?, site=?, url=?, "
                + "username=?, password_cipher=?, notes=?, modified_at=? WHERE id=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, entry.getEntryType().getPersistedValue());
            ps.setString(2, PasswordEntry.normalizeCategory(entry.getCategory()));
            ps.setInt(3, entry.isFavorite() ? 1 : 0);
            ps.setString(4, nz(entry.getSite()));
            ps.setString(5, nz(entry.getUrl()));
            ps.setString(6, nz(entry.getUsername()));
            ps.setString(7, EncryptionUtil.encryptSecretField(entry.getPassword(), secretKey));
            ps.setString(8, nz(entry.getNotes()));
            ps.setString(9, nz(entry.getModifiedTime()));
            ps.setLong(10, entry.getId());
            ps.executeUpdate();
        }
        replaceCustomFields(entry.getId(), entry.getCustomFields());
        replaceHistories(entry.getId(), entry.getHistory());
        ensureCategoryExists(entry.getCategory());
    }

    public void setFavorite(long id, boolean favorite) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE entries SET favorite=? WHERE id=?")) {
            ps.setInt(1, favorite ? 1 : 0);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private void replaceCustomFields(long entryId, List<CustomField> fields) throws SQLException {
        try (PreparedStatement del = connection.prepareStatement("DELETE FROM custom_fields WHERE entry_id = ?")) {
            del.setLong(1, entryId);
            del.executeUpdate();
        }
        if (fields == null || fields.isEmpty()) {
            return;
        }
        String ins = "INSERT INTO custom_fields (entry_id, sort_order, field_name, field_value_cipher, sensitive) "
                + "VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = connection.prepareStatement(ins)) {
            for (int i = 0; i < fields.size(); i++) {
                CustomField f = fields.get(i);
                ps.setLong(1, entryId);
                ps.setInt(2, i);
                ps.setString(3, nz(f.getName()));
                ps.setString(4, EncryptionUtil.encryptSecretField(f.getValue(), secretKey));
                ps.setInt(5, f.isSensitive() ? 1 : 0);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void replaceHistories(long entryId, List<PasswordHistory> histories) throws SQLException {
        try (PreparedStatement del = connection.prepareStatement("DELETE FROM password_history WHERE entry_id = ?")) {
            del.setLong(1, entryId);
            del.executeUpdate();
        }
        if (histories == null || histories.isEmpty()) {
            return;
        }
        String ins = "INSERT INTO password_history (entry_id, changed_at, password_cipher) VALUES (?,?,?)";
        try (PreparedStatement ps = connection.prepareStatement(ins)) {
            int limit = Math.min(histories.size(), PasswordEntry.MAX_HISTORY_SIZE);
            // 倒序写入，使 index 0（最新）拥有最大自增 id，与 loadHistories ORDER BY id DESC 一致
            for (int i = limit - 1; i >= 0; i--) {
                PasswordHistory h = histories.get(i);
                ps.setLong(1, entryId);
                ps.setString(2, nz(h.getTimestamp()));
                ps.setString(3, EncryptionUtil.encryptSecretField(h.getPassword(), secretKey));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<String> listCategories() throws SQLException {
        Set<String> result = new LinkedHashSet<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM categories ORDER BY sort_order ASC, name ASC")) {
            while (rs.next()) {
                String normalized = PasswordEntry.normalizeCategory(rs.getString("name"));
                if (!PasswordEntry.DEFAULT_CATEGORY.equals(normalized)) {
                    result.add(normalized);
                }
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT category FROM entries ORDER BY category ASC")) {
            while (rs.next()) {
                String normalized = PasswordEntry.normalizeCategory(rs.getString("category"));
                if (!PasswordEntry.DEFAULT_CATEGORY.equals(normalized)) {
                    result.add(normalized);
                }
            }
        }
        return new ArrayList<>(result);
    }

    public void addCategory(String name) throws SQLException {
        String normalized = PasswordEntry.normalizeCategory(name);
        if (PasswordEntry.DEFAULT_CATEGORY.equals(normalized)) {
            return;
        }
        int nextOrder = 0;
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM categories")) {
            if (rs.next()) {
                nextOrder = rs.getInt(1);
            }
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO categories (name, sort_order) VALUES (?, ?)")) {
            ps.setString(1, normalized);
            ps.setInt(2, nextOrder);
            ps.executeUpdate();
        }
    }

    private void ensureCategoryExists(String name) throws SQLException {
        String normalized = PasswordEntry.normalizeCategory(name);
        if (!PasswordEntry.DEFAULT_CATEGORY.equals(normalized)) {
            addCategory(normalized);
        }
    }

    public void renameCategory(String oldName, String newName) throws SQLException {
        String from = PasswordEntry.normalizeCategory(oldName);
        String to = PasswordEntry.normalizeCategory(newName);
        if (PasswordEntry.DEFAULT_CATEGORY.equals(from)
                || PasswordEntry.DEFAULT_CATEGORY.equals(to)
                || from.equals(to)) {
            return;
        }
        boolean prevAuto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE entries SET category=? WHERE category=?")) {
                ps.setString(1, to);
                ps.setString(2, from);
                ps.executeUpdate();
            }
            addCategory(to);
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM categories WHERE name=?")) {
                ps.setString(1, from);
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(prevAuto);
        }
    }

    public void deleteCategory(String name) throws SQLException {
        String normalized = PasswordEntry.normalizeCategory(name);
        if (PasswordEntry.DEFAULT_CATEGORY.equals(normalized)) {
            return;
        }
        boolean prevAuto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE entries SET category=? WHERE category=?")) {
                ps.setString(1, PasswordEntry.DEFAULT_CATEGORY);
                ps.setString(2, normalized);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM categories WHERE name=?")) {
                ps.setString(1, normalized);
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(prevAuto);
        }
    }

    public void deleteById(long id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM entries WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
