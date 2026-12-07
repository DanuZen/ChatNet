package id.ac.unp.chatnet.server.db;

import id.ac.unp.chatnet.common.model.UserInfo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/**
 * DAO untuk tabel users.
 */
public class UserDao {
    private final Database database;

    public UserDao(Database database) {
        this.database = database;
    }

    public record UserRecord(long id, String username, String displayName,
                             String passwordHash, String salt, String createdAt, String lastLogin) {
        public UserInfo toUserInfo(boolean online) {
            UserInfo info = new UserInfo(id, username, displayName, online);
            info.setCreatedAt(createdAt);
            info.setLastLogin(lastLogin);
            return info;
        }
    }

    public long createUser(String username, String displayName, String passwordHash, String salt) throws SQLException {
        String sql = "INSERT INTO users (username, display_name, password_hash, salt) VALUES (?, ?, ?, ?)";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, displayName);
            ps.setString(3, passwordHash);
            ps.setString(4, salt);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        throw new SQLException("Gagal mendapatkan ID pengguna baru.");
    }

    public Optional<UserRecord> findByUsername(String username) throws SQLException {
        String sql = "SELECT id, username, display_name, password_hash, salt, created_at, last_login " +
                     "FROM users WHERE username = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<UserRecord> findById(long id) throws SQLException {
        String sql = "SELECT id, username, display_name, password_hash, salt, created_at, last_login " +
                     "FROM users WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public void updateLastLogin(long userId) throws SQLException {
        String sql = "UPDATE users SET last_login = datetime('now','localtime') WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    public boolean updateDisplayName(long userId, String displayName) throws SQLException {
        String sql = "UPDATE users SET display_name = ? WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, displayName);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updatePassword(long userId, String passwordHash, String salt) throws SQLException {
        String sql = "UPDATE users SET password_hash = ?, salt = ? WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setString(2, salt);
            ps.setLong(3, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private UserRecord mapRow(ResultSet rs) throws SQLException {
        return new UserRecord(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("display_name"),
                rs.getString("password_hash"),
                rs.getString("salt"),
                rs.getString("created_at"),
                rs.getString("last_login")
        );
    }
}
