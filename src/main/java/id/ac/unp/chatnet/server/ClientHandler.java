package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.model.ChatMessage;
import id.ac.unp.chatnet.common.model.FileInfo;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;
import id.ac.unp.chatnet.server.service.FileService;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Handler satu thread per client yang terhubung ke server melalui socket TCP.
 */
public class ClientHandler implements Runnable {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Socket socket;
    private final ClientRegistry registry;
    private final LogDao logDao;
    private final ActivityLogger activityLogger;
    private final AuthService authService;
    private final ChatService chatService;
    private final FileService fileService;
    private final String ipAddress;
    private final String hostname;
    private final String connectedAt;
    private final Object writeLock = new Object();

    private BufferedInputStream in;
    private BufferedOutputStream out;
    private Long sessionId;
    private volatile UserInfo userInfo;
    private volatile boolean closed;

    public ClientHandler(Socket socket, ClientRegistry registry, LogDao logDao,
                         ActivityLogger activityLogger, AuthService authService) {
        this(socket, registry, logDao, activityLogger, authService, null, null);
    }

    public ClientHandler(Socket socket, ClientRegistry registry, LogDao logDao,
                         ActivityLogger activityLogger, AuthService authService, ChatService chatService) {
        this(socket, registry, logDao, activityLogger, authService, chatService, null);
    }

    public ClientHandler(Socket socket, ClientRegistry registry, LogDao logDao,
                         ActivityLogger activityLogger, AuthService authService,
                         ChatService chatService, FileService fileService) {
        this.socket = socket;
        this.registry = registry;
        this.logDao = logDao;
        this.activityLogger = activityLogger;
        this.authService = authService;
        this.chatService = chatService;
        this.fileService = fileService;
        InetAddress addr = socket.getInetAddress();
        this.ipAddress = addr != null ? addr.getHostAddress() : "unknown";
        this.hostname = addr != null ? addr.getHostName() : "unknown";
        this.connectedAt = LocalDateTime.now().format(TS_FMT);
    }

    @Override
    public void run() {
        try {
            this.in = new BufferedInputStream(socket.getInputStream());
            this.out = new BufferedOutputStream(socket.getOutputStream());
            registry.addConnection(this);

            if (logDao != null) {
                try {
                    this.sessionId = logDao.insertSession(null, ipAddress, hostname);
                } catch (SQLException e) {
                    activityLogger.log("ERROR", "Gagal mencatat sesi client: " + e.getMessage(), ipAddress);
                }
            }
            activityLogger.log("CONNECT", "Client terhubung (" + hostname + ")", ipAddress);

            String line;
            while (!closed && (line = readLine(in, Protocol.MAX_LINE_LENGTH)) != null) {
                if (line.isBlank()) {
                    continue;
                }
                handleLine(line);
            }
        } catch (LineTooLongException e) {
            sendError("PROTOCOL", Protocol.ERR_VALIDATION, "Baris perintah melebihi batas panjang.");
            activityLogger.log(getUserId(), "ERROR", "Baris terlalu panjang dari client", ipAddress);
        } catch (IOException e) {
            if (!closed) {
                activityLogger.log(getUserId(), "DISCONNECT",
                        "Koneksi client terputus: " + e.getMessage(), ipAddress);
            }
        } finally {
            cleanup();
        }
    }

    protected void handleLine(String line) {
        Protocol.Frame frame;
        try {
            frame = Protocol.decode(line);
        } catch (IllegalArgumentException e) {
            sendError("PROTOCOL", Protocol.ERR_VALIDATION, "Format protokol tidak valid.");
            return;
        }

        switch (frame.command()) {
            case Protocol.CMD_PING -> sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_PING, "PONG"));
            case Protocol.CMD_REGISTER -> handleRegister(frame);
            case Protocol.CMD_LOGIN -> handleLogin(frame);
            case Protocol.CMD_LOGOUT -> {
                if (userInfo != null) {
                    String username = userInfo.getUsername();
                    String display = userInfo.getDisplayName();
                    registry.logout(username, this);
                    activityLogger.log(userInfo.getId(), "DISCONNECT", "Logout: " + username, ipAddress);
                    registry.broadcastLine(Protocol.encode(Protocol.CMD_USER_OFFLINE, username, display));
                    this.userInfo = null;
                }
                sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_LOGOUT));
            }
            case Protocol.CMD_USERS -> {
                if (!requireAuth(Protocol.CMD_USERS)) {
                    return;
                }
                sendOnlineUsers();
            }
            case Protocol.CMD_MSG_SEND -> handleMsgSend(frame);
            case Protocol.CMD_MSG_EDIT -> handleMsgEdit(frame);
            case Protocol.CMD_MSG_DELETE -> handleMsgDelete(frame);
            case Protocol.CMD_HISTORY -> handleHistory(frame);
            case Protocol.CMD_SEARCH -> handleSearch(frame);
            case Protocol.CMD_PROFILE_UPDATE -> handleProfileUpdate(frame);
            case Protocol.CMD_FILE_SEND -> handleFileSend(frame);
            case Protocol.CMD_FILE_GET -> handleFileGet(frame);
            default -> {
                if (userInfo == null) {
                    sendError(frame.command(), Protocol.ERR_NOT_AUTHENTICATED, "Silakan login terlebih dahulu.");
                } else {
                    sendError(frame.command(), Protocol.ERR_VALIDATION, "Perintah belum didukung.");
                }
            }
        }
    }

    private boolean requireAuth(String cmd) {
        if (userInfo == null) {
            sendError(cmd, Protocol.ERR_NOT_AUTHENTICATED, "Silakan login terlebih dahulu.");
            return false;
        }
        return true;
    }

    private void handleMsgSend(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_MSG_SEND) || chatService == null) {
            return;
        }
        String toUsername = frame.field(0);
        String text = frame.field(1);
        ChatService.ServiceResult<ChatMessage> res = chatService.sendMessage(userInfo, toUsername, text, ipAddress);
        if (res.success()) {
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_MSG_SEND, String.valueOf(res.data().getId())));
        } else {
            sendError(Protocol.CMD_MSG_SEND, res.errorCode(), res.errorMessage());
        }
    }

    private void handleMsgEdit(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_MSG_EDIT) || chatService == null) {
            return;
        }
        long messageId = parseLong(frame.field(0), -1);
        if (messageId <= 0) {
            sendError(Protocol.CMD_MSG_EDIT, Protocol.ERR_VALIDATION, "ID pesan tidak valid.");
            return;
        }
        String newText = frame.field(1);
        ChatService.ServiceResult<ChatMessage> res = chatService.editMessage(userInfo, messageId, newText, ipAddress);
        if (res.success()) {
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_MSG_EDIT, String.valueOf(messageId)));
        } else {
            sendError(Protocol.CMD_MSG_EDIT, res.errorCode(), res.errorMessage());
        }
    }

    private void handleMsgDelete(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_MSG_DELETE) || chatService == null) {
            return;
        }
        long messageId = parseLong(frame.field(0), -1);
        if (messageId <= 0) {
            sendError(Protocol.CMD_MSG_DELETE, Protocol.ERR_VALIDATION, "ID pesan tidak valid.");
            return;
        }
        ChatService.ServiceResult<ChatMessage> res = chatService.deleteMessage(userInfo, messageId, ipAddress);
        if (res.success()) {
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_MSG_DELETE, String.valueOf(messageId)));
        } else {
            sendError(Protocol.CMD_MSG_DELETE, res.errorCode(), res.errorMessage());
        }
    }

    private void handleHistory(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_HISTORY) || chatService == null) {
            return;
        }
        String withUsername = frame.field(0);
        int limit = (int) parseLong(frame.field(1), 50);
        long beforeRaw = parseLong(frame.field(2), -1);
        Long beforeId = beforeRaw > 0 ? beforeRaw : null;

        ChatService.ServiceResult<List<ChatMessage>> res =
                chatService.getHistory(userInfo, withUsername, limit, beforeId);
        if (res.success()) {
            for (ChatMessage msg : res.data()) {
                sendLine(ChatService.encodeMessagePush(msg));
            }
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_HISTORY, String.valueOf(res.data().size())));
        } else {
            sendError(Protocol.CMD_HISTORY, res.errorCode(), res.errorMessage());
        }
    }

    private void handleSearch(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_SEARCH) || chatService == null) {
            return;
        }
        String keyword = frame.field(0);
        ChatService.ServiceResult<List<ChatMessage>> res = chatService.searchMessages(userInfo, keyword);
        if (res.success()) {
            sendLine(ChatService.encodeSearchOk(res.data()));
        } else {
            sendError(Protocol.CMD_SEARCH, res.errorCode(), res.errorMessage());
        }
    }

    private void handleProfileUpdate(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_PROFILE_UPDATE) || authService == null) {
            return;
        }
        String displayName = frame.field(0);
        String oldPass = frame.field(1);
        String newPass = frame.field(2);
        AuthService.AuthResult res = authService.updateProfile(
                userInfo.getId(), displayName, oldPass, newPass, ipAddress);
        if (res.success()) {
            UserInfo updated = res.userInfo();
            setUserInfo(updated);
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_PROFILE_UPDATE, updated.getDisplayName()));
            registry.broadcastLine(Protocol.encode(
                    Protocol.CMD_USER_ONLINE, updated.getUsername(), updated.getDisplayName()));
        } else {
            sendError(Protocol.CMD_PROFILE_UPDATE, res.errorCode(), res.errorMessage());
        }
    }

    private void handleFileSend(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_FILE_SEND) || fileService == null) {
            return;
        }
        String toUsername = frame.field(0);
        String fileName = frame.field(1);
        long size = parseLong(frame.field(2), -1);

        FileService.ValidationError err = fileService.validateUpload(fileName, size);
        if (err != null) {
            sendError(Protocol.CMD_FILE_SEND, err.code(), err.message());
            return;
        }

        sendLine(Protocol.encode(Protocol.CMD_READY));
        try {
            byte[] data = in.readNBytes((int) size);
            if (data.length != size) {
                sendError(Protocol.CMD_FILE_SEND, Protocol.ERR_VALIDATION, "Data file tidak lengkap.");
                return;
            }
            ChatService.ServiceResult<FileInfo> res =
                    fileService.saveUploadedFile(userInfo, toUsername, fileName, data, ipAddress);
            if (res.success()) {
                sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_FILE_SEND,
                        String.valueOf(res.data().getId())));
            } else {
                sendError(Protocol.CMD_FILE_SEND, res.errorCode(), res.errorMessage());
            }
        } catch (IOException e) {
            sendError(Protocol.CMD_FILE_SEND, Protocol.ERR_INTERNAL, "Gagal membaca stream file.");
        }
    }

    private void handleFileGet(Protocol.Frame frame) {
        if (!requireAuth(Protocol.CMD_FILE_GET) || fileService == null) {
            return;
        }
        long fileId = parseLong(frame.field(0), -1);
        if (fileId <= 0) {
            sendError(Protocol.CMD_FILE_GET, Protocol.ERR_VALIDATION, "ID file tidak valid.");
            return;
        }
        ChatService.ServiceResult<FileService.FileDownload> res =
                fileService.loadFileForDownload(userInfo, fileId, ipAddress);
        if (!res.success()) {
            sendError(Protocol.CMD_FILE_GET, res.errorCode(), res.errorMessage());
            return;
        }
        FileService.FileDownload dl = res.data();
        sendFileData(dl.fileInfo(), dl.data());
    }

    private void sendFileData(FileInfo info, byte[] data) {
        if (closed || out == null) {
            return;
        }
        String header = Protocol.encode(
                Protocol.CMD_FILE_DATA,
                String.valueOf(info.getId()),
                info.getOriginalName(),
                String.valueOf(data.length)
        );
        synchronized (writeLock) {
            try {
                out.write((header + "\n").getBytes(StandardCharsets.UTF_8));
                out.write(data);
                out.flush();
            } catch (IOException e) {
                closeQuietly();
            }
        }
    }

    private static long parseLong(String s, long fallback) {
        if (s == null || s.isBlank()) {
            return fallback;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void handleRegister(Protocol.Frame frame) {
        if (authService == null) {
            sendError(Protocol.CMD_REGISTER, Protocol.ERR_INTERNAL, "Layanan autentikasi belum siap.");
            return;
        }
        String username = frame.field(0);
        String displayName = frame.field(1);
        String password = frame.field(2);
        AuthService.AuthResult result = authService.register(username, displayName, password, ipAddress);
        if (result.success()) {
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_REGISTER, result.userInfo().getUsername()));
        } else {
            sendError(Protocol.CMD_REGISTER, result.errorCode(), result.errorMessage());
        }
    }

    private void handleLogin(Protocol.Frame frame) {
        if (authService == null) {
            sendError(Protocol.CMD_LOGIN, Protocol.ERR_INTERNAL, "Layanan autentikasi belum siap.");
            return;
        }
        if (userInfo != null) {
            sendError(Protocol.CMD_LOGIN, Protocol.ERR_ALREADY_LOGGED_IN, "Anda sudah login.");
            return;
        }
        String username = frame.field(0);
        String password = frame.field(1);
        AuthService.AuthResult result = authService.login(username, password, this, ipAddress);
        if (result.success()) {
            UserInfo info = result.userInfo();
            setUserInfo(info);
            sendLine(Protocol.encode(Protocol.CMD_OK, Protocol.CMD_LOGIN,
                    String.valueOf(info.getId()), info.getUsername(), info.getDisplayName()));
            sendOnlineUsers();
            String onlinePush = Protocol.encode(Protocol.CMD_USER_ONLINE, info.getUsername(), info.getDisplayName());
            for (ClientHandler other : registry.getAllConnections()) {
                if (other != this && other.getUserInfo() != null) {
                    other.sendLine(onlinePush);
                }
            }
        } else {
            sendError(Protocol.CMD_LOGIN, result.errorCode(), result.errorMessage());
        }
    }

    private void sendOnlineUsers() {
        List<UserInfo> online = registry.getOnlineUserInfos();
        List<String> fields = new ArrayList<>(1 + online.size() * 2);
        fields.add(Protocol.CMD_USERS);
        for (UserInfo u : online) {
            fields.add(u.getUsername());
            fields.add(u.getDisplayName());
        }
        sendLine(Protocol.encode(Protocol.CMD_OK, fields.toArray(new String[0])));
    }

    public void sendLine(String line) {
        if (closed || line == null || out == null) {
            return;
        }
        synchronized (writeLock) {
            try {
                byte[] bytes = (line + "\n").getBytes(StandardCharsets.UTF_8);
                out.write(bytes);
                out.flush();
            } catch (IOException e) {
                closeQuietly();
            }
        }
    }

    public void sendError(String requestName, String code, String message) {
        sendLine(Protocol.encode(Protocol.CMD_ERROR, requestName, code, message));
    }

    public void closeQuietly() {
        closed = true;
        try {
            if (!socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    private void cleanup() {
        closed = true;
        UserInfo currentUser = this.userInfo;
        registry.removeConnection(this);
        if (currentUser != null) {
            registry.broadcastLine(Protocol.encode(
                    Protocol.CMD_USER_OFFLINE, currentUser.getUsername(), currentUser.getDisplayName()));
            activityLogger.log(currentUser.getId(), "DISCONNECT",
                    "User offline: " + currentUser.getUsername(), ipAddress);
        } else {
            activityLogger.log("DISCONNECT", "Client memutus koneksi", ipAddress);
        }
        if (sessionId != null && logDao != null) {
            try {
                logDao.closeSession(sessionId);
            } catch (SQLException ignored) {
            }
        }
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (!socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    private static String readLine(InputStream in, int maxLength) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                buffer.write(b);
                if (buffer.size() > maxLength) {
                    throw new LineTooLongException();
                }
            }
        }
        if (b == -1 && buffer.size() == 0) {
            return null;
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static class LineTooLongException extends IOException {
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getHostname() {
        return hostname;
    }

    public String getConnectedAt() {
        return connectedAt;
    }

    public UserInfo getUserInfo() {
        return userInfo;
    }

    public String getUsername() {
        return userInfo != null ? userInfo.getUsername() : null;
    }

    public Long getUserId() {
        return userInfo != null ? userInfo.getId() : null;
    }

    protected void setUserInfo(UserInfo userInfo) {
        this.userInfo = userInfo;
        if (userInfo != null && sessionId != null && logDao != null) {
            try {
                logDao.updateSessionUser(sessionId, userInfo.getId());
            } catch (SQLException ignored) {
            }
        }
    }
}
