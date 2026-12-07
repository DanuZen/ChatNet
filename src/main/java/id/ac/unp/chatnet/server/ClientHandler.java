package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;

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
        this.socket = socket;
        this.registry = registry;
        this.logDao = logDao;
        this.activityLogger = activityLogger;
        this.authService = authService;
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
                if (userInfo == null) {
                    sendError(Protocol.CMD_USERS, Protocol.ERR_NOT_AUTHENTICATED, "Silakan login terlebih dahulu.");
                    return;
                }
                sendOnlineUsers();
            }
            default -> {
                if (userInfo == null) {
                    sendError(frame.command(), Protocol.ERR_NOT_AUTHENTICATED, "Silakan login terlebih dahulu.");
                } else {
                    sendError(frame.command(), Protocol.ERR_VALIDATION, "Perintah belum didukung.");
                }
            }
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
