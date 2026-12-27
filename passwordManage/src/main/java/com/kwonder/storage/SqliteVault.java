package com.kwonder.storage;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

/**
 * SQLite 连接与表结构初始化（含向后兼容列迁移）。
 */
public final class SqliteVault implements AutoCloseable {

    private final Connection connection;

    private SqliteVault(Connection connection) {
        this.connection = connection;
    }

    public static SqliteVault open(Path databaseFile) throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "未找到 SQLite JDBC 驱动。请确认已引入 org.xerial:sqlite-jdbc 且用 Maven/完整 classpath 运行。", e);
        }
        String absolute = databaseFile.toAbsolutePath().normalize().toString();
        if (absolute.contains("\\")) {
            absolute = absolute.replace('\\', '/');
        }
        String url = "jdbc:sqlite:" + absolute;
        Connection c = DriverManager.getConnection(url);
        c.setAutoCommit(true);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
            s.execute("PRAGMA journal_mode = WAL");
        }
        SqliteVault vault = new SqliteVault(c);
        vault.applySchema();
        return vault;
    }

    private void applySchema() throws SQLException {
        try (Statement s = connection.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS entries ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "site TEXT NOT NULL DEFAULT '',"
                    + "url TEXT NOT NULL DEFAULT '',"
                    + "username TEXT NOT NULL DEFAULT '',"
                    + "password_cipher TEXT NOT NULL,"
                    + "notes TEXT NOT NULL DEFAULT '',"
                    + "created_at TEXT NOT NULL,"
                    + "modified_at TEXT NOT NULL,"
                    + "entry_type TEXT NOT NULL DEFAULT 'WEBSITE',"
                    + "category TEXT NOT NULL DEFAULT '未分类',"
                    + "favorite INTEGER NOT NULL DEFAULT 0"
                    + ")");
            ensureColumn(s, "entries", "entry_type", "TEXT NOT NULL DEFAULT 'WEBSITE'");
            ensureColumn(s, "entries", "category", "TEXT NOT NULL DEFAULT '未分类'");
            ensureColumn(s, "entries", "favorite", "INTEGER NOT NULL DEFAULT 0");

            s.execute("CREATE TABLE IF NOT EXISTS password_history ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "entry_id INTEGER NOT NULL REFERENCES entries(id) ON DELETE CASCADE,"
                    + "changed_at TEXT NOT NULL,"
                    + "password_cipher TEXT NOT NULL"
                    + ")");
            s.execute("CREATE TABLE IF NOT EXISTS custom_fields ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "entry_id INTEGER NOT NULL REFERENCES entries(id) ON DELETE CASCADE,"
                    + "sort_order INTEGER NOT NULL DEFAULT 0,"
                    + "field_name TEXT NOT NULL DEFAULT '',"
                    + "field_value_cipher TEXT NOT NULL DEFAULT '',"
                    + "sensitive INTEGER NOT NULL DEFAULT 0"
                    + ")");
            s.execute("CREATE TABLE IF NOT EXISTS categories ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "name TEXT NOT NULL UNIQUE,"
                    + "sort_order INTEGER NOT NULL DEFAULT 0"
                    + ")");
            s.execute("CREATE INDEX IF NOT EXISTS idx_entries_username ON entries(username)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_entries_category ON entries(category)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_history_entry ON password_history(entry_id)");
            s.execute("CREATE INDEX IF NOT EXISTS idx_custom_fields_entry ON custom_fields(entry_id)");
        }
    }

    private void ensureColumn(Statement s, String table, String column, String definition) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (ResultSet rs = s.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase(java.util.Locale.ROOT));
            }
        }
        if (!columns.contains(column.toLowerCase(java.util.Locale.ROOT))) {
            s.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    public Connection connection() {
        return connection;
    }

    @Override
    public void close() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }
}
