package id.ac.unp.chatnet.server.log;

import id.ac.unp.chatnet.server.db.LogDao;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Pencatat aktivitas server ke logs/server.log dan tabel activity_logs.
 */
public class ActivityLogger implements AutoCloseable {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Logger logger;
    private final LogDao logDao;
    private final FileHandler fileHandler;
    private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();

    public ActivityLogger(String logsDir, LogDao logDao) throws IOException {
        this.logDao = logDao;
        this.logger = Logger.getLogger("ChatNetServer-" + System.nanoTime());
        this.logger.setUseParentHandlers(false);

        Path dir = Paths.get(logsDir);
        Files.createDirectories(dir);
        Path logFile = dir.resolve("server.log");

        this.fileHandler = new FileHandler(logFile.toString(), true);
        this.fileHandler.setEncoding("UTF-8");
        this.fileHandler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                return record.getMessage() + System.lineSeparator();
            }
        });
        this.logger.addHandler(this.fileHandler);
    }

    public void addListener(Consumer<String> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void log(String eventType, String detail, String ipAddress) {
        log(null, eventType, detail, ipAddress);
    }

    public void log(Long userId, String eventType, String detail, String ipAddress) {
        String ts = LocalDateTime.now().format(TS_FORMAT);
        String safeIp = ipAddress == null ? "-" : ipAddress;
        String safeDetail = detail == null ? "" : detail;
        String line = String.format("[%s] [%s] [ip=%s] %s", ts, eventType, safeIp, safeDetail);

        logger.log(Level.INFO, line);
        for (Consumer<String> listener : listeners) {
            try {
                listener.accept(line);
            } catch (Exception ignored) {
            }
        }

        if (logDao != null) {
            try {
                logDao.insertActivity(userId, eventType, safeDetail, ipAddress);
            } catch (SQLException e) {
                logger.log(Level.WARNING, "[" + ts + "] [LOG_DB_ERROR] " + e.getMessage());
            }
        }
    }

    @Override
    public void close() {
        if (fileHandler != null) {
            fileHandler.close();
        }
    }
}
