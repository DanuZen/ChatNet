package id.ac.unp.chatnet.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Pembaca konfigurasi aplikasi dari config.properties dengan nilai default aman.
 */
public class Config {
    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 5000;
    public static final String DEFAULT_STORAGE_DIR = "storage";
    public static final String DEFAULT_DB_PATH = "chatnet.db";
    public static final String DEFAULT_LOGS_DIR = "logs";
    public static final long DEFAULT_MAX_FILE_SIZE = 5L * 1024L * 1024L;

    private final String serverHost;
    private final int serverPort;
    private final String storageDir;
    private final String dbPath;
    private final String logsDir;
    private final long maxFileSizeBytes;

    public Config(String serverHost, int serverPort, String storageDir, String dbPath,
                  String logsDir, long maxFileSizeBytes) {
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        this.storageDir = storageDir;
        this.dbPath = dbPath;
        this.logsDir = logsDir;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public static Config loadDefault() {
        return load(Paths.get("config.properties"));
    }

    public static Config load(Path path) {
        Properties props = new Properties();
        if (path != null && Files.isRegularFile(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            } catch (IOException ignored) {
                // Fallback ke nilai default bila file tidak dapat dibaca
            }
        }
        String host = props.getProperty("server.host", DEFAULT_HOST).trim();
        if (host.isEmpty()) {
            host = DEFAULT_HOST;
        }
        int port = parseInt(props.getProperty("server.port"), DEFAULT_PORT);
        String storage = props.getProperty("storage.dir", DEFAULT_STORAGE_DIR).trim();
        String db = props.getProperty("db.path", DEFAULT_DB_PATH).trim();
        String logs = props.getProperty("logs.dir", DEFAULT_LOGS_DIR).trim();
        long maxFile = parseLong(props.getProperty("max.file.size.bytes"), DEFAULT_MAX_FILE_SIZE);
        return new Config(host, port, storage, db, logs, maxFile);
    }

    private static int parseInt(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 && parsed <= 65535 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public String getServerHost() {
        return serverHost;
    }

    public int getServerPort() {
        return serverPort;
    }

    public String getStorageDir() {
        return storageDir;
    }

    public String getDbPath() {
        return dbPath;
    }

    public String getLogsDir() {
        return logsDir;
    }

    public long getMaxFileSizeBytes() {
        return maxFileSizeBytes;
    }
}
