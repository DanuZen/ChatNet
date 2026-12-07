package id.ac.unp.chatnet.common;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Konstanta perintah dan helper encode/decode protokol komunikasi TCP ChatNet (docs/07-PROTOCOL.md).
 * Format baris: PERINTAH|base64(field1)|base64(field2)|...
 */
public final class Protocol {
    public static final int MAX_LINE_LENGTH = 65536;
    public static final String DELIMITER = "|";

    // Request Client -> Server
    public static final String CMD_REGISTER = "REGISTER";
    public static final String CMD_LOGIN = "LOGIN";
    public static final String CMD_LOGOUT = "LOGOUT";
    public static final String CMD_MSG_SEND = "MSG_SEND";
    public static final String CMD_MSG_EDIT = "MSG_EDIT";
    public static final String CMD_MSG_DELETE = "MSG_DELETE";
    public static final String CMD_HISTORY = "HISTORY";
    public static final String CMD_SEARCH = "SEARCH";
    public static final String CMD_PROFILE_UPDATE = "PROFILE_UPDATE";
    public static final String CMD_FILE_SEND = "FILE_SEND";
    public static final String CMD_FILE_GET = "FILE_GET";
    public static final String CMD_USERS = "USERS";
    public static final String CMD_PING = "PING";

    // Response Server -> Client
    public static final String CMD_OK = "OK";
    public static final String CMD_ERROR = "ERROR";
    public static final String CMD_READY = "READY";
    public static final String CMD_FILE_DATA = "FILE_DATA";

    // Push Server -> Client
    public static final String CMD_MSG = "MSG";
    public static final String CMD_MSG_EDITED = "MSG_EDITED";
    public static final String CMD_MSG_DELETED = "MSG_DELETED";
    public static final String CMD_USER_ONLINE = "USER_ONLINE";
    public static final String CMD_USER_OFFLINE = "USER_OFFLINE";
    public static final String CMD_FILE_NOTIFY = "FILE_NOTIFY";
    public static final String CMD_SERVER_NOTICE = "SERVER_NOTICE";

    // Kode Error
    public static final String ERR_VALIDATION = "VALIDATION";
    public static final String ERR_USERNAME_TAKEN = "USERNAME_TAKEN";
    public static final String ERR_BAD_CREDENTIALS = "BAD_CREDENTIALS";
    public static final String ERR_ALREADY_LOGGED_IN = "ALREADY_LOGGED_IN";
    public static final String ERR_NOT_AUTHENTICATED = "NOT_AUTHENTICATED";
    public static final String ERR_NOT_OWNER = "NOT_OWNER";
    public static final String ERR_NOT_FOUND = "NOT_FOUND";
    public static final String ERR_FILE_TOO_LARGE = "FILE_TOO_LARGE";
    public static final String ERR_FILE_TYPE = "FILE_TYPE";
    public static final String ERR_INTERNAL = "INTERNAL";

    private Protocol() {
    }

    public static String encode(String command, String... fields) {
        if (command == null || command.isBlank()) {
            throw new IllegalArgumentException("Command tidak boleh kosong.");
        }
        StringBuilder sb = new StringBuilder(command.trim());
        if (fields != null) {
            for (String field : fields) {
                sb.append(DELIMITER);
                String safe = field == null ? "" : field;
                sb.append(Base64.getEncoder().encodeToString(safe.getBytes(StandardCharsets.UTF_8)));
            }
        }
        return sb.toString();
    }

    public static Frame decode(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Baris protokol kosong.");
        }
        if (line.length() > MAX_LINE_LENGTH) {
            throw new IllegalArgumentException("Baris protokol terlalu panjang.");
        }
        String[] rawParts = line.split("\\|", -1);
        String command = rawParts[0].trim();
        if (command.isEmpty()) {
            throw new IllegalArgumentException("Command protokol kosong.");
        }
        String[] fields = new String[rawParts.length - 1];
        for (int i = 1; i < rawParts.length; i++) {
            String part = rawParts[i];
            if (part.isEmpty()) {
                fields[i - 1] = "";
            } else {
                byte[] decoded = Base64.getDecoder().decode(part);
                fields[i - 1] = new String(decoded, StandardCharsets.UTF_8);
            }
        }
        return new Frame(command, fields);
    }

    public record Frame(String command, String[] fields) {
        public String field(int index) {
            if (fields == null || index < 0 || index >= fields.length) {
                return "";
            }
            return fields[index];
        }

        public int fieldCount() {
            return fields == null ? 0 : fields.length;
        }
    }
}
