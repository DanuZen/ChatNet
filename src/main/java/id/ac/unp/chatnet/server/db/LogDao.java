package id.ac.unp.chatnet.server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO untuk tabel activity_logs dan client_sessions.
 */
public class LogDao {
    private final Database database;

    public LogDao(Database database) {
        this.database = database;
    }

    public record ActivityLogEntry(long id, Long userId, String eventType,
                                   String detail, String ipAddress, String createdAt) {
    }

    public void insertActivity(Long userId, String eventType, String detail, String ipAddress) throws SQLException {
        String sql = "INSERT INTO activity_logs (user_id, event_type, detail, ip_address) VALUES (?, ?, ?, ?)";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setLong(1, userId);
            }
            ps.setString(2, eventType);
            ps.setString(3, detail);
            ps.setString(4, ipAddress);
            ps.executeUpdate();
        }
    }

    public List<ActivityLogEntry> findRecentActivities(int limit) throws SQLException {
        String sql = "SELECT id, user_id, event_type, detail, ip_address, created_at " +
                     "FROM activity_logs ORDER BY id DESC LIMIT ?";
        List<ActivityLogEntry> list = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long uid = rs.getLong("user_id");
                    list.add(new ActivityLogEntry(
                            rs.getLong("id"),
                            rs.wasNull() ? null : uid,
                            rs.getString("event_type"),
                            rs.getString("detail"),
                            rs.getString("ip_address"),
                            rs.getString("created_at")
                    ));
                }
            }
        }
        return list;
    }

    public long insertSession(Long userId, String ipAddress, String hostname) throws SQLException {
        String sql = "INSERT INTO client_sessions (user_id, ip_address, hostname) VALUES (?, ?, ?)";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (userId == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setLong(1, userId);
            }
            ps.setString(2, ipAddress);
            ps.setString(3, hostname);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        throw new SQLException("Gagal membuat sesi client.");
    }

    public void updateSessionUser(long sessionId, long userId) throws SQLException {
        String sql = "UPDATE client_sessions SET user_id = ? WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, sessionId);
            ps.executeUpdate();
        }
    }

    public void closeSession(long sessionId) throws SQLException {
        String sql = "UPDATE client_sessions SET disconnected_at = datetime('now','localtime') WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            ps.executeUpdate();
        }
    }
}
