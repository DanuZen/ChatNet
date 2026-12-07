package id.ac.unp.chatnet.common;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validator tunggal yang digunakan oleh client dan server sesuai docs/07-PROTOCOL.md.
 * Semua method validasi mengembalikan null jika valid, atau pesan error jika tidak valid.
 */
public final class Validator {
    public static final int USERNAME_MIN = 4;
    public static final int USERNAME_MAX = 20;
    public static final int DISPLAY_NAME_MIN = 1;
    public static final int DISPLAY_NAME_MAX = 40;
    public static final int PASSWORD_MIN = 6;
    public static final int PASSWORD_MAX = 64;
    public static final int MESSAGE_MAX = 1000;
    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L;

    public static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "pdf", "txt", "docx", "zip"
    );
    public static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif"
    );

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{4,20}$");

    private Validator() {
    }

    public static String validateUsername(String username) {
        if (username == null || username.isEmpty()) {
            return "Username tidak boleh kosong.";
        }
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            return "Username harus 4-20 karakter dan hanya boleh huruf, angka, atau underscore.";
        }
        return null;
    }

    public static String validateDisplayName(String displayName) {
        if (displayName == null) {
            return "Nama tampilan tidak boleh kosong.";
        }
        String trimmed = displayName.trim();
        if (trimmed.length() < DISPLAY_NAME_MIN || trimmed.length() > DISPLAY_NAME_MAX) {
            return "Nama tampilan harus 1-40 karakter.";
        }
        if (containsControlChar(trimmed)) {
            return "Nama tampilan mengandung karakter kontrol yang tidak valid.";
        }
        return null;
    }

    public static String validatePassword(String password) {
        if (password == null || password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            return "Password harus 6-64 karakter.";
        }
        return null;
    }

    public static String validateMessage(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Pesan tidak boleh kosong.";
        }
        if (text.length() > MESSAGE_MAX) {
            return "Pesan maksimal " + MESSAGE_MAX + " karakter.";
        }
        return null;
    }

    public static String validateFile(String fileName, long sizeBytes) {
        return validateFile(fileName, sizeBytes, MAX_FILE_SIZE_BYTES);
    }

    public static String validateFile(String fileName, long sizeBytes, long maxSizeBytes) {
        String cleanName = sanitizeFileName(fileName);
        if (cleanName.isEmpty()) {
            return "Nama file tidak valid.";
        }
        if (sizeBytes <= 0) {
            return "Ukuran file harus lebih dari 0 byte.";
        }
        if (sizeBytes > maxSizeBytes) {
            return "Ukuran file melebihi batas maksimal 5 MB.";
        }
        String ext = getExtension(cleanName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            return "Ekstensi file tidak diizinkan. Gunakan: png, jpg, jpeg, gif, pdf, txt, docx, zip.";
        }
        return null;
    }

    public static String sanitizeFileName(String rawName) {
        if (rawName == null) {
            return "";
        }
        String normalized = rawName.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        String baseName = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
        baseName = baseName.replace("..", "").trim();
        StringBuilder sb = new StringBuilder(baseName.length());
        for (int i = 0; i < baseName.length(); i++) {
            char c = baseName.charAt(i);
            if (!Character.isISOControl(c) && c != '/' && c != '\\') {
                sb.append(c);
            }
        }
        String result = sb.toString().trim();
        if (result.length() > 150) {
            result = result.substring(0, 150);
        }
        return result;
    }

    public static String getExtension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean isImageFile(String fileName) {
        return IMAGE_EXTENSIONS.contains(getExtension(fileName));
    }

    private static boolean containsControlChar(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isISOControl(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
