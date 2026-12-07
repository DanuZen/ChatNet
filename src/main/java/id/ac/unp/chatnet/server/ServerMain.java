package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Config;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Entry point server ChatNet.
 */
public class ServerMain {
    public static void main(String[] args) {
        Config config = Config.loadDefault();
        try {
            Database database = new Database(config.getDbPath());
            UserDao userDao = new UserDao(database);
            MessageDao messageDao = new MessageDao(database);
            LogDao logDao = new LogDao(database);
            ActivityLogger logger = new ActivityLogger(config.getLogsDir(), logDao);
            ClientRegistry registry = new ClientRegistry();
            AuthService authService = new AuthService(userDao, registry, logger);
            ChatService chatService = new ChatService(messageDao, userDao, registry, logger);
            ChatServer server = new ChatServer(
                    config.getServerPort(), registry, logDao, logger, authService, chatService);

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                server.stop();
                logger.close();
                database.close();
            }, "chatnet-shutdown"));

            server.start();
        } catch (SQLException | IOException e) {
            System.err.println("Gagal menjalankan server ChatNet: " + e.getMessage());
            System.exit(1);
        }
    }
}
