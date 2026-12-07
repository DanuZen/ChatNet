package id.ac.unp.chatnet.server.service;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.ChatMessage;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.ClientHandler;
import id.ac.unp.chatnet.server.ClientRegistry;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Layanan pengiriman pesan umum/pribadi real-time, riwayat, pencarian, edit, dan hapus pesan.
 */
public class ChatService {
    private static final int DEFAULT_HISTORY_LIMIT = 50;

    private final MessageDao messageDao;
    private final UserDao userDao;
    private final ClientRegistry registry;
    private final ActivityLogger logger;

    public ChatService(MessageDao messageDao, UserDao userDao,
                       ClientRegistry registry, ActivityLogger logger) {
        this.messageDao = messageDao;
        this.userDao = userDao;
        this.registry = registry;
        this.logger = logger;
    }

    public ServiceResult<ChatMessage> sendMessage(UserInfo sender, String toUsername,
                                                  String text, String ipAddress) {
        String err = Validator.validateMessage(text);
        if (err != null) {
            return ServiceResult.error(Protocol.ERR_VALIDATION, err);
        }

        try {
            Long receiverId = null;
            String normalizedTo = toUsername == null ? "" : toUsername.trim();
            if (!normalizedTo.isEmpty()) {
                Optional<UserDao.UserRecord> recvOpt = userDao.findByUsername(normalizedTo);
                if (recvOpt.isEmpty()) {
                    return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pengguna tujuan tidak ditemukan.");
                }
                receiverId = recvOpt.get().id();
            }

            ChatMessage saved = messageDao.insert(sender.getId(), receiverId, ChatMessage.TYPE_TEXT, text, null);
            logger.log(sender.getId(), "MSG_SEND",
                    (receiverId == null ? "[UMUM] " : "[PRIBADI -> " + normalizedTo + "] ") + truncate(text, 60),
                    ipAddress);

            String push = encodeMessagePush(saved);
            if (receiverId == null) {
                registry.broadcastLine(push);
            } else {
                registry.sendToUser(sender.getUsername(), push);
                if (!sender.getUsername().equalsIgnoreCase(saved.getReceiverUsername())) {
                    registry.sendToUser(saved.getReceiverUsername(), push);
                }
            }
            return ServiceResult.ok(saved);
        } catch (SQLException e) {
            logger.log(sender.getId(), "ERROR", "Gagal menyimpan pesan: " + e.getMessage(), ipAddress);
            return ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal mengirim pesan.");
        }
    }

    public ServiceResult<ChatMessage> editMessage(UserInfo sender, long messageId,
                                                  String newText, String ipAddress) {
        String err = Validator.validateMessage(newText);
        if (err != null) {
            return ServiceResult.error(Protocol.ERR_VALIDATION, err);
        }

        try {
            Optional<ChatMessage> existingOpt = messageDao.findById(messageId);
            if (existingOpt.isEmpty() || existingOpt.get().isDeleted()) {
                return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pesan tidak ditemukan.");
            }
            ChatMessage existing = existingOpt.get();
            if (existing.getSenderId() != sender.getId()) {
                return ServiceResult.error(Protocol.ERR_NOT_OWNER, "Anda hanya dapat mengubah pesan sendiri.");
            }
            if (!ChatMessage.TYPE_TEXT.equals(existing.getMsgType())) {
                return ServiceResult.error(Protocol.ERR_VALIDATION, "Pesan file tidak dapat diubah.");
            }

            boolean updated = messageDao.updateContent(messageId, sender.getId(), newText);
            if (!updated) {
                return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pesan gagal diperbarui.");
            }
            ChatMessage refreshed = messageDao.findById(messageId).orElse(existing);
            logger.log(sender.getId(), "MSG_EDIT", "Edit pesan #" + messageId, ipAddress);

            String push = Protocol.encode(
                    Protocol.CMD_MSG_EDITED,
                    String.valueOf(messageId),
                    newText,
                    refreshed.getEditedAt() == null ? "" : refreshed.getEditedAt()
            );
            pushToAudience(refreshed, push);
            return ServiceResult.ok(refreshed);
        } catch (SQLException e) {
            logger.log(sender.getId(), "ERROR", "Gagal edit pesan: " + e.getMessage(), ipAddress);
            return ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal mengubah pesan.");
        }
    }

    public ServiceResult<ChatMessage> deleteMessage(UserInfo sender, long messageId, String ipAddress) {
        try {
            Optional<ChatMessage> existingOpt = messageDao.findById(messageId);
            if (existingOpt.isEmpty() || existingOpt.get().isDeleted()) {
                return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pesan tidak ditemukan.");
            }
            ChatMessage existing = existingOpt.get();
            if (existing.getSenderId() != sender.getId()) {
                return ServiceResult.error(Protocol.ERR_NOT_OWNER, "Anda hanya dapat menghapus pesan sendiri.");
            }

            boolean deleted = messageDao.softDelete(messageId, sender.getId());
            if (!deleted) {
                return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pesan gagal dihapus.");
            }
            logger.log(sender.getId(), "MSG_DELETE", "Hapus pesan #" + messageId, ipAddress);

            String push = Protocol.encode(Protocol.CMD_MSG_DELETED, String.valueOf(messageId));
            pushToAudience(existing, push);
            return ServiceResult.ok(existing);
        } catch (SQLException e) {
            logger.log(sender.getId(), "ERROR", "Gagal hapus pesan: " + e.getMessage(), ipAddress);
            return ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal menghapus pesan.");
        }
    }

    public ServiceResult<List<ChatMessage>> getHistory(UserInfo requester, String withUsername,
                                                       int limit, Long beforeId) {
        int safeLimit = (limit <= 0 || limit > 200) ? DEFAULT_HISTORY_LIMIT : limit;
        try {
            String target = withUsername == null ? "" : withUsername.trim();
            List<ChatMessage> list;
            if (target.isEmpty()) {
                list = messageDao.findPublicHistory(safeLimit, beforeId);
            } else {
                Optional<UserDao.UserRecord> otherOpt = userDao.findByUsername(target);
                if (otherOpt.isEmpty()) {
                    return ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pengguna tidak ditemukan.");
                }
                list = messageDao.findPrivateHistory(requester.getId(), otherOpt.get().id(), safeLimit, beforeId);
            }
            return ServiceResult.ok(list);
        } catch (SQLException e) {
            return ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal memuat riwayat pesan.");
        }
    }

    public ServiceResult<List<ChatMessage>> searchMessages(UserInfo requester, String keyword) {
        String safeKeyword = keyword == null ? "" : keyword.trim();
        if (safeKeyword.isEmpty()) {
            return ServiceResult.error(Protocol.ERR_VALIDATION, "Kata kunci pencarian tidak boleh kosong.");
        }
        try {
            List<ChatMessage> results = messageDao.search(requester.getId(), safeKeyword, 50);
            return ServiceResult.ok(results);
        } catch (SQLException e) {
            return ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal mencari pesan.");
        }
    }

    public static String encodeMessagePush(ChatMessage msg) {
        return Protocol.encode(
                Protocol.CMD_MSG,
                String.valueOf(msg.getId()),
                msg.getSenderUsername(),
                msg.getReceiverUsername() == null ? "" : msg.getReceiverUsername(),
                msg.getMsgType(),
                msg.getContent() == null ? "" : msg.getContent(),
                msg.getCreatedAt() == null ? "" : msg.getCreatedAt(),
                msg.getFileId() == null ? "" : String.valueOf(msg.getFileId()),
                msg.getEditedAt() == null ? "" : msg.getEditedAt(),
                msg.getFileName() == null ? "" : msg.getFileName(),
                msg.getFileSize() == null ? "" : String.valueOf(msg.getFileSize())
        );
    }

    public static String encodeSearchOk(List<ChatMessage> results) {
        List<String> fields = new ArrayList<>(1 + results.size() * 5);
        fields.add(Protocol.CMD_SEARCH);
        for (ChatMessage m : results) {
            fields.add(String.valueOf(m.getId()));
            fields.add(m.getSenderUsername());
            fields.add(m.getReceiverUsername() == null ? "" : m.getReceiverUsername());
            fields.add(m.getContent() == null ? "" : m.getContent());
            fields.add(m.getCreatedAt() == null ? "" : m.getCreatedAt());
        }
        return Protocol.encode(Protocol.CMD_OK, fields.toArray(new String[0]));
    }

    private void pushToAudience(ChatMessage msg, String pushLine) {
        if (msg.getReceiverId() == null) {
            registry.broadcastLine(pushLine);
        } else {
            registry.sendToUser(msg.getSenderUsername(), pushLine);
            if (msg.getReceiverUsername() != null
                    && !msg.getSenderUsername().equalsIgnoreCase(msg.getReceiverUsername())) {
                registry.sendToUser(msg.getReceiverUsername(), pushLine);
            }
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    public record ServiceResult<T>(boolean success, T data, String errorCode, String errorMessage) {
        public static <T> ServiceResult<T> ok(T data) {
            return new ServiceResult<>(true, data, null, null);
        }

        public static <T> ServiceResult<T> error(String errorCode, String errorMessage) {
            return new ServiceResult<>(false, null, errorCode, errorMessage);
        }
    }
}
