package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Config;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;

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
            LogDao logDao = new LogDao(database);
            ActivityLogger logger = new ActivityLogger(config.getLogsDir(), logDao);
            ClientRegistry registry = new ClientRegistry();
            ChatServer server = new ChatServer(config.getServerPort(), registry, logDao, logger);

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
