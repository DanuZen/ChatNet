package id.ac.unp.chatnet.server.db;

import id.ac.unp.chatnet.common.model.FileInfo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/**
 * DAO untuk tabel files.
 */
public class FileDao {
    private final Database database;

    public FileDao(Database database) {
        this.database = database;
    }

    public FileInfo insert(long uploaderId, String originalName, String storedName,
                           long sizeBytes, String mimeType) throws SQLException {
        String sql = "INSERT INTO files (uploader_id, original_name, stored_name, size_bytes, mime_type) " +
                     "VALUES (?, ?, ?, ?, ?)";
        long newId;
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, uploaderId);
            ps.setString(2, originalName);
            ps.setString(3, storedName);
            ps.setLong(4, sizeBytes);
            ps.setString(5, mimeType);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new SQLException("Gagal mendapatkan ID file baru.");
                }
                newId = rs.getLong(1);
            }
        }
        return findById(newId).orElseThrow(() -> new SQLException("File baru tidak ditemukan."));
    }

    public Optional<FileInfo> findById(long fileId) throws SQLException {
        String sql = """
                SELECT f.id, f.uploader_id, u.username AS uploader_username,
                       f.original_name, f.stored_name, f.size_bytes, f.mime_type, f.created_at
                FROM files f
                LEFT JOIN users u ON f.uploader_id = u.id
                WHERE f.id = ?
                """;
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, fileId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    FileInfo info = new FileInfo();
                    info.setId(rs.getLong("id"));
                    info.setUploaderId(rs.getLong("uploader_id"));
                    info.setUploaderUsername(rs.getString("uploader_username"));
                    info.setOriginalName(rs.getString("original_name"));
                    info.setStoredName(rs.getString("stored_name"));
                    info.setSizeBytes(rs.getLong("size_bytes"));
                    info.setMimeType(rs.getString("mime_type"));
                    info.setCreatedAt(rs.getString("created_at"));
                    return Optional.of(info);
                }
            }
        }
        return Optional.empty();
    }

    public long countFiles() throws SQLException {
        String sql = "SELECT COUNT(*) FROM files";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }
}
