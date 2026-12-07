package id.ac.unp.chatnet.server;

import com.formdev.flatlaf.FlatLightLaf;
import id.ac.unp.chatnet.common.Config;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.FileDao;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;
import id.ac.unp.chatnet.server.service.FileService;
import id.ac.unp.chatnet.server.ui.DashboardFrame;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.sql.SQLException;

/**
 * Entry point server ChatNet (Socket TCP + Dashboard Monitoring Swing).
 */
public class ServerMain {
    public static void main(String[] args) {
        boolean headless = args != null && args.length > 0 && "--nogui".equalsIgnoreCase(args[0]);
        Config config = Config.loadDefault();
        try {
            Database database = new Database(config.getDbPath());
            UserDao userDao = new UserDao(database);
            MessageDao messageDao = new MessageDao(database);
            FileDao fileDao = new FileDao(database);
            LogDao logDao = new LogDao(database);
            ActivityLogger logger = new ActivityLogger(config.getLogsDir(), logDao);
            ClientRegistry registry = new ClientRegistry();

            AuthService authService = new AuthService(userDao, registry, logger);
            ChatService chatService = new ChatService(messageDao, userDao, registry, logger);
            FileService fileService = new FileService(
                    config.getStorageDir(), config.getMaxFileSizeBytes(),
                    fileDao, messageDao, userDao, registry, logger);

            ChatServer server = new ChatServer(
                    config.getServerPort(), registry, logDao, logger,
                    authService, chatService, fileService);

            if (!headless) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        FlatLightLaf.setup();
                    } catch (Exception ignored) {
                    }
                    DashboardFrame dashboard = new DashboardFrame(registry, messageDao, fileDao, logger, server);
                    dashboard.setVisible(true);
                });
            }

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
