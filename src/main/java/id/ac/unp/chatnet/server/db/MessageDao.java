package id.ac.unp.chatnet.server.db;

import id.ac.unp.chatnet.common.model.ChatMessage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * DAO untuk tabel messages.
 */
public class MessageDao {
    private static final String BASE_SELECT = """
            SELECT m.id, m.sender_id, s.username AS sender_username, s.display_name AS sender_display_name,
                   m.receiver_id, r.username AS receiver_username, m.msg_type, m.content,
                   m.file_id, f.original_name AS file_name, f.size_bytes AS file_size,
                   m.created_at, m.edited_at, m.is_deleted
            FROM messages m
            JOIN users s ON m.sender_id = s.id
            LEFT JOIN users r ON m.receiver_id = r.id
            LEFT JOIN files f ON m.file_id = f.id
            """;

    private final Database database;

    public MessageDao(Database database) {
        this.database = database;
    }

    public ChatMessage insert(long senderId, Long receiverId, String msgType,
                              String content, Long fileId) throws SQLException {
        String sql = "INSERT INTO messages (sender_id, receiver_id, msg_type, content, file_id) VALUES (?, ?, ?, ?, ?)";
        long newId;
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, senderId);
            if (receiverId == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setLong(2, receiverId);
            }
            ps.setString(3, msgType);
            ps.setString(4, content);
            if (fileId == null) {
                ps.setNull(5, Types.INTEGER);
            } else {
                ps.setLong(5, fileId);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new SQLException("Gagal mendapatkan ID pesan baru.");
                }
                newId = rs.getLong(1);
            }
        }
        return findById(newId).orElseThrow(() -> new SQLException("Pesan baru tidak ditemukan."));
    }

    public Optional<ChatMessage> findById(long messageId) throws SQLException {
        String sql = BASE_SELECT + " WHERE m.id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public List<ChatMessage> findPublicHistory(int limit, Long beforeId) throws SQLException {
        String sql = BASE_SELECT +
                " WHERE m.receiver_id IS NULL AND m.is_deleted = 0 " +
                (beforeId != null ? "AND m.id < ? " : "") +
                "ORDER BY m.id DESC LIMIT ?";
        List<ChatMessage> list = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            if (beforeId != null) {
                ps.setLong(idx++, beforeId);
            }
            ps.setInt(idx, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        Collections.reverse(list);
        return list;
    }

    public List<ChatMessage> findPrivateHistory(long userA, long userB, int limit, Long beforeId) throws SQLException {
        String sql = BASE_SELECT +
                " WHERE ((m.sender_id = ? AND m.receiver_id = ?) OR (m.sender_id = ? AND m.receiver_id = ?)) " +
                "AND m.is_deleted = 0 " +
                (beforeId != null ? "AND m.id < ? " : "") +
                "ORDER BY m.id DESC LIMIT ?";
        List<ChatMessage> list = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            ps.setLong(idx++, userA);
            ps.setLong(idx++, userB);
            ps.setLong(idx++, userB);
            ps.setLong(idx++, userA);
            if (beforeId != null) {
                ps.setLong(idx++, beforeId);
            }
            ps.setInt(idx, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        Collections.reverse(list);
        return list;
    }

    public List<ChatMessage> search(long userId, String keyword, int limit) throws SQLException {
        String sql = BASE_SELECT +
                " WHERE m.is_deleted = 0 AND m.content LIKE ? " +
                "AND (m.receiver_id IS NULL OR m.sender_id = ? OR m.receiver_id = ?) " +
                "ORDER BY m.id DESC LIMIT ?";
        List<ChatMessage> list = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + keyword + "%");
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            ps.setInt(4, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        Collections.reverse(list);
        return list;
    }

    public boolean updateContent(long messageId, long senderId, String newContent) throws SQLException {
        String sql = "UPDATE messages SET content = ?, edited_at = datetime('now','localtime') " +
                     "WHERE id = ? AND sender_id = ? AND is_deleted = 0";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newContent);
            ps.setLong(2, messageId);
            ps.setLong(3, senderId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean softDelete(long messageId, long senderId) throws SQLException {
        String sql = "UPDATE messages SET is_deleted = 1 " +
                     "WHERE id = ? AND sender_id = ? AND is_deleted = 0";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            ps.setLong(2, senderId);
            return ps.executeUpdate() > 0;
        }
    }

    public long countActiveMessages() throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages WHERE is_deleted = 0";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private ChatMessage mapRow(ResultSet rs) throws SQLException {
        ChatMessage msg = new ChatMessage();
        msg.setId(rs.getLong("id"));
        msg.setSenderId(rs.getLong("sender_id"));
        msg.setSenderUsername(rs.getString("sender_username"));
        msg.setSenderDisplayName(rs.getString("sender_display_name"));
        long recvId = rs.getLong("receiver_id");
        msg.setReceiverId(rs.wasNull() ? null : recvId);
        msg.setReceiverUsername(rs.getString("receiver_username"));
        msg.setMsgType(rs.getString("msg_type"));
        msg.setContent(rs.getString("content"));
        long fId = rs.getLong("file_id");
        msg.setFileId(rs.wasNull() ? null : fId);
        msg.setFileName(rs.getString("file_name"));
        long fSize = rs.getLong("file_size");
        msg.setFileSize(rs.wasNull() ? null : fSize);
        msg.setCreatedAt(rs.getString("created_at"));
        msg.setEditedAt(rs.getString("edited_at"));
        msg.setDeleted(rs.getInt("is_deleted") == 1);
        return msg;
    }
}
