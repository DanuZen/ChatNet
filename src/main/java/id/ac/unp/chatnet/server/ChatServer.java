package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;
import id.ac.unp.chatnet.server.service.FileService;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TCP ServerSocket dan thread pool untuk menangani koneksi multi-client secara bersamaan.
 */
public class ChatServer {
    private final int port;
    private final ClientRegistry registry;
    private final LogDao logDao;
    private final ActivityLogger activityLogger;
    private final AuthService authService;
    private final ChatService chatService;
    private final FileService fileService;
    private final ExecutorService executor;

    private volatile ServerSocket serverSocket;
    private volatile boolean running;

    public ChatServer(int port, ClientRegistry registry, LogDao logDao, ActivityLogger activityLogger) {
        this(port, registry, logDao, activityLogger, null, null, null);
    }

    public ChatServer(int port, ClientRegistry registry, LogDao logDao,
                      ActivityLogger activityLogger, AuthService authService) {
        this(port, registry, logDao, activityLogger, authService, null, null);
    }

    public ChatServer(int port, ClientRegistry registry, LogDao logDao,
                      ActivityLogger activityLogger, AuthService authService, ChatService chatService) {
        this(port, registry, logDao, activityLogger, authService, chatService, null);
    }

    public ChatServer(int port, ClientRegistry registry, LogDao logDao,
                      ActivityLogger activityLogger, AuthService authService,
                      ChatService chatService, FileService fileService) {
        this.port = port;
        this.registry = registry;
        this.logDao = logDao;
        this.activityLogger = activityLogger;
        this.authService = authService;
        this.chatService = chatService;
        this.fileService = fileService;
        AtomicInteger threadNum = new AtomicInteger(1);
        this.executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "chatnet-client-" + threadNum.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
    }

    public void start() throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.running = true;
        int boundPort = this.serverSocket.getLocalPort();
        activityLogger.log("SERVER_START", "Server listening on port " + boundPort, "127.0.0.1");

        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = createHandler(clientSocket);
                executor.submit(handler);
            } catch (IOException e) {
                if (running) {
                    activityLogger.log("ERROR", "Error saat accept client: " + e.getMessage(), "127.0.0.1");
                }
            }
        }
    }

    protected ClientHandler createHandler(Socket clientSocket) {
        return new ClientHandler(clientSocket, registry, logDao, activityLogger, authService, chatService, fileService);
    }

    public int getPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public boolean isRunning() {
        return running;
    }

    public void stop() {
        running = false;
        registry.broadcastAllConnections(
                Protocol.encode(Protocol.CMD_SERVER_NOTICE, "Server dimatikan oleh administrator."));
        for (ClientHandler handler : registry.getAllConnections()) {
            handler.closeQuietly();
        }
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        executor.shutdownNow();
        activityLogger.log("SERVER_STOP", "Server dihentikan.", "127.0.0.1");
    }
}
