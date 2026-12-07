package id.ac.unp.chatnet.server.service;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.ChatMessage;
import id.ac.unp.chatnet.common.model.FileInfo;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.ClientRegistry;
import id.ac.unp.chatnet.server.db.FileDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/**
 * Layanan unggah dan unduh file/gambar dengan penyimpanan di folder storage/ dan metadata di SQLite.
 */
public class FileService {
    private final Path storageDir;
    private final long maxFileSizeBytes;
    private final FileDao fileDao;
    private final MessageDao messageDao;
    private final UserDao userDao;
    private final ClientRegistry registry;
    private final ActivityLogger logger;

    public FileService(String storageDir, long maxFileSizeBytes, FileDao fileDao,
                       MessageDao messageDao, UserDao userDao, ClientRegistry registry,
                       ActivityLogger logger) throws IOException {
        this.storageDir = Paths.get(storageDir);
        Files.createDirectories(this.storageDir);
        this.maxFileSizeBytes = maxFileSizeBytes;
        this.fileDao = fileDao;
        this.messageDao = messageDao;
        this.userDao = userDao;
        this.registry = registry;
        this.logger = logger;
    }

    public ValidationError validateUpload(String fileName, long sizeBytes) {
        String cleanName = Validator.sanitizeFileName(fileName);
        if (cleanName.isEmpty()) {
            return new ValidationError(Protocol.ERR_VALIDATION, "Nama file tidak valid.");
        }
        if (sizeBytes <= 0) {
            return new ValidationError(Protocol.ERR_VALIDATION, "Ukuran file harus lebih dari 0 byte.");
        }
        if (sizeBytes > maxFileSizeBytes) {
            return new ValidationError(Protocol.ERR_FILE_TOO_LARGE, "Ukuran file melebihi batas maksimal 5 MB.");
        }
        String ext = Validator.getExtension(cleanName);
        if (!Validator.ALLOWED_EXTENSIONS.contains(ext)) {
            return new ValidationError(Protocol.ERR_FILE_TYPE,
                    "Ekstensi file tidak diizinkan. Gunakan: png, jpg, jpeg, gif, pdf, txt, docx, zip.");
        }
        return null;
    }

    public ChatService.ServiceResult<FileInfo> saveUploadedFile(UserInfo sender, String toUsername,
                                                                String rawFileName, byte[] data,
                                                                String ipAddress) {
        String cleanName = Validator.sanitizeFileName(rawFileName);
        ValidationError valErr = validateUpload(cleanName, data.length);
        if (valErr != null) {
            return ChatService.ServiceResult.error(valErr.code(), valErr.message());
        }

        try {
            Long receiverId = null;
            String normalizedTo = toUsername == null ? "" : toUsername.trim();
            if (!normalizedTo.isEmpty()) {
                Optional<UserDao.UserRecord> recvOpt = userDao.findByUsername(normalizedTo);
                if (recvOpt.isEmpty()) {
                    return ChatService.ServiceResult.error(Protocol.ERR_NOT_FOUND, "Pengguna tujuan tidak ditemukan.");
                }
                receiverId = recvOpt.get().id();
            }

            String storedName = UUID.randomUUID() + "_" + cleanName;
            Path targetPath = storageDir.resolve(storedName);
            Files.write(targetPath, data);

            String mime = detectMime(cleanName);
            FileInfo fileInfo = fileDao.insert(sender.getId(), cleanName, storedName, data.length, mime);
            String msgType = Validator.isImageFile(cleanName) ? ChatMessage.TYPE_IMAGE : ChatMessage.TYPE_FILE;
            ChatMessage msg = messageDao.insert(sender.getId(), receiverId, msgType, cleanName, fileInfo.getId());

            logger.log(sender.getId(), "FILE_UPLOAD",
                    cleanName + " (" + data.length + " bytes)", ipAddress);

            String msgPush = ChatService.encodeMessagePush(msg);
            String notifyPush = Protocol.encode(
                    Protocol.CMD_FILE_NOTIFY,
                    String.valueOf(fileInfo.getId()),
                    cleanName,
                    String.valueOf(fileInfo.getSizeBytes()),
                    sender.getUsername()
            );

            if (receiverId == null) {
                registry.broadcastLine(msgPush);
                registry.broadcastLine(notifyPush);
            } else {
                registry.sendToUser(sender.getUsername(), msgPush);
                registry.sendToUser(sender.getUsername(), notifyPush);
                if (!sender.getUsername().equalsIgnoreCase(msg.getReceiverUsername())) {
                    registry.sendToUser(msg.getReceiverUsername(), msgPush);
                    registry.sendToUser(msg.getReceiverUsername(), notifyPush);
                }
            }
            return ChatService.ServiceResult.ok(fileInfo);
        } catch (IOException | SQLException e) {
            logger.log(sender.getId(), "ERROR", "Gagal menyimpan file: " + e.getMessage(), ipAddress);
            return ChatService.ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal menyimpan file.");
        }
    }

    public ChatService.ServiceResult<FileDownload> loadFileForDownload(UserInfo requester, long fileId,
                                                                     String ipAddress) {
        try {
            Optional<FileInfo> opt = fileDao.findById(fileId);
            if (opt.isEmpty()) {
                return ChatService.ServiceResult.error(Protocol.ERR_NOT_FOUND, "File tidak ditemukan.");
            }
            FileInfo info = opt.get();
            Path filePath = storageDir.resolve(info.getStoredName());
            if (!Files.isRegularFile(filePath)) {
                return ChatService.ServiceResult.error(Protocol.ERR_NOT_FOUND, "Berkas fisik tidak ditemukan.");
            }
            byte[] data = Files.readAllBytes(filePath);
            logger.log(requester.getId(), "FILE_DOWNLOAD",
                    info.getOriginalName() + " (#" + fileId + ")", ipAddress);
            return ChatService.ServiceResult.ok(new FileDownload(info, data));
        } catch (IOException | SQLException e) {
            logger.log(requester.getId(), "ERROR", "Gagal mengunduh file: " + e.getMessage(), ipAddress);
            return ChatService.ServiceResult.error(Protocol.ERR_INTERNAL, "Gagal mengunduh file.");
        }
    }

    private String detectMime(String fileName) {
        String ext = Validator.getExtension(fileName);
        return switch (ext) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "pdf" -> "application/pdf";
            case "txt" -> "text/plain";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "zip" -> "application/zip";
            default -> "application/octet-stream";
        };
    }

    public record ValidationError(String code, String message) {
    }

    public record FileDownload(FileInfo fileInfo, byte[] data) {
    }
}
