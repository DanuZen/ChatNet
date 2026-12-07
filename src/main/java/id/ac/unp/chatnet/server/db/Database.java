package id.ac.unp.chatnet.server.db;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Pengelola koneksi SQLite (WAL, busy_timeout, foreign_keys) dan inisialisasi skema.
 */
public class Database implements AutoCloseable {
    private static final String FALLBACK_SCHEMA = """
            PRAGMA foreign_keys = ON;
            CREATE TABLE IF NOT EXISTS users (
              id            INTEGER PRIMARY KEY AUTOINCREMENT,
              username      TEXT NOT NULL UNIQUE CHECK (length(username) BETWEEN 4 AND 20),
              display_name  TEXT NOT NULL CHECK (length(display_name) BETWEEN 1 AND 40),
              password_hash TEXT NOT NULL,
              salt          TEXT NOT NULL,
              created_at    TEXT NOT NULL DEFAULT (datetime('now','localtime')),
              last_login    TEXT
            );
            CREATE TABLE IF NOT EXISTS files (
              id            INTEGER PRIMARY KEY AUTOINCREMENT,
              uploader_id   INTEGER REFERENCES users(id) ON DELETE SET NULL,
              original_name TEXT NOT NULL,
              stored_name   TEXT NOT NULL UNIQUE,
              size_bytes    INTEGER NOT NULL CHECK (size_bytes > 0),
              mime_type     TEXT,
              created_at    TEXT NOT NULL DEFAULT (datetime('now','localtime'))
            );
            CREATE TABLE IF NOT EXISTS messages (
              id          INTEGER PRIMARY KEY AUTOINCREMENT,
              sender_id   INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
              receiver_id INTEGER REFERENCES users(id) ON DELETE CASCADE,
              msg_type    TEXT NOT NULL DEFAULT 'TEXT' CHECK (msg_type IN ('TEXT','FILE','IMAGE')),
              content     TEXT,
              file_id     INTEGER REFERENCES files(id) ON DELETE SET NULL,
              created_at  TEXT NOT NULL DEFAULT (datetime('now','localtime')),
              edited_at   TEXT,
              is_deleted  INTEGER NOT NULL DEFAULT 0 CHECK (is_deleted IN (0,1))
            );
            CREATE TABLE IF NOT EXISTS client_sessions (
              id              INTEGER PRIMARY KEY AUTOINCREMENT,
              user_id         INTEGER REFERENCES users(id) ON DELETE SET NULL,
              ip_address      TEXT NOT NULL,
              hostname        TEXT,
              connected_at    TEXT NOT NULL DEFAULT (datetime('now','localtime')),
              disconnected_at TEXT
            );
            CREATE TABLE IF NOT EXISTS activity_logs (
              id         INTEGER PRIMARY KEY AUTOINCREMENT,
              user_id    INTEGER REFERENCES users(id) ON DELETE SET NULL,
              event_type TEXT NOT NULL,
              detail     TEXT,
              ip_address TEXT,
              created_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
            );
            CREATE INDEX IF NOT EXISTS idx_messages_created  ON messages (created_at);
            CREATE INDEX IF NOT EXISTS idx_messages_receiver ON messages (receiver_id, sender_id);
            CREATE INDEX IF NOT EXISTS idx_logs_created      ON activity_logs (created_at);
            CREATE INDEX IF NOT EXISTS idx_logs_event        ON activity_logs (event_type);
            """;

    private final String jdbcUrl;
    private final boolean inMemory;
    private final Connection anchorConnection;

    public Database(String dbPath) throws SQLException {
        this.inMemory = false;
        this.jdbcUrl = "jdbc:sqlite:" + dbPath;
        this.anchorConnection = null;
        ensureParentDir(dbPath);
        initializeSchema();
    }

    private Database(String jdbcUrl, boolean inMemory) throws SQLException {
        this.inMemory = inMemory;
        this.jdbcUrl = jdbcUrl;
        this.anchorConnection = inMemory ? DriverManager.getConnection(jdbcUrl) : null;
        initializeSchema();
    }

    public static Database inMemory() throws SQLException {
        String name = "chatnet_mem_" + UUID.randomUUID().toString().replace("-", "");
        return new Database("jdbc:sqlite:file:" + name + "?mode=memory&cache=shared", true);
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
            if (!inMemory) {
                st.execute("PRAGMA journal_mode = WAL");
            }
        }
        return conn;
    }

    private void initializeSchema() throws SQLException {
        String schemaSql = loadSchemaSql();
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            for (String stmt : schemaSql.split(";")) {
                String trimmed = stmt.trim();
                if (!trimmed.isEmpty()) {
                    st.execute(trimmed);
                }
            }
        }
    }

    private String loadSchemaSql() {
        Path schemaPath = Paths.get("database", "schema.sql");
        if (Files.isRegularFile(schemaPath)) {
            try {
                return Files.readString(schemaPath, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // Gunakan fallback jika gagal membaca file eksternal
            }
        }
        return FALLBACK_SCHEMA;
    }

    private void ensureParentDir(String dbPath) {
        if (dbPath == null || dbPath.isBlank()) {
            return;
        }
        Path parent = Paths.get(dbPath).toAbsolutePath().getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException ignored) {
                // Akan tertangkap saat DriverManager membuka file
            }
        }
    }

    @Override
    public void close() {
        if (anchorConnection != null) {
            try {
                anchorConnection.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
