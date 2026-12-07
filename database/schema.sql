-- ChatNet - skema SQLite. Impor: sqlite3 chatnet.db < database/schema.sql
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
  receiver_id INTEGER REFERENCES users(id) ON DELETE CASCADE,  -- NULL = broadcast (ruang umum)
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
  event_type TEXT NOT NULL,   -- CONNECT, DISCONNECT, REGISTER, LOGIN_OK, LOGIN_FAIL, MSG_SEND, MSG_EDIT, MSG_DELETE, FILE_UPLOAD, FILE_DOWNLOAD, ERROR
  detail     TEXT,
  ip_address TEXT,
  created_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE INDEX IF NOT EXISTS idx_messages_created  ON messages (created_at);
CREATE INDEX IF NOT EXISTS idx_messages_receiver ON messages (receiver_id, sender_id);
CREATE INDEX IF NOT EXISTS idx_logs_created      ON activity_logs (created_at);
CREATE INDEX IF NOT EXISTS idx_logs_event        ON activity_logs (event_type);
