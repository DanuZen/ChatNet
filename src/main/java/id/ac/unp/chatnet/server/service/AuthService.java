package id.ac.unp.chatnet.server.service;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.ClientHandler;
import id.ac.unp.chatnet.server.ClientRegistry;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Optional;

/**
 * Layanan autentikasi (register, login, PBKDF2 + salt, tolak login ganda) dan profil pengguna.
 */
public class AuthService {
    private static final int SALT_BYTES = 16;
    private static final int PBKDF2_ITERATIONS = 65536;
    private static final int KEY_LENGTH_BITS = 256;

    private final UserDao userDao;
    private final ClientRegistry registry;
    private final ActivityLogger logger;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserDao userDao, ClientRegistry registry, ActivityLogger logger) {
        this.userDao = userDao;
        this.registry = registry;
        this.logger = logger;
    }

    public AuthResult register(String username, String displayName, String password, String ipAddress) {
        String err = Validator.validateUsername(username);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }
        err = Validator.validateDisplayName(displayName);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }
        err = Validator.validatePassword(password);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }

        String trimmedDisplay = displayName.trim();
        try {
            if (userDao.findByUsername(username).isPresent()) {
                return AuthResult.error(Protocol.ERR_USERNAME_TAKEN, "Username sudah digunakan.");
            }
            String salt = generateSalt();
            String hash = hashPassword(password, salt);
            long userId = userDao.createUser(username, trimmedDisplay, hash, salt);
            logger.log(userId, "REGISTER", "Akun baru terdaftar: " + username, ipAddress);
            UserInfo info = new UserInfo(userId, username, trimmedDisplay, false);
            return AuthResult.ok(info);
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("unique")) {
                return AuthResult.error(Protocol.ERR_USERNAME_TAKEN, "Username sudah digunakan.");
            }
            logger.log("ERROR", "Gagal register " + username + ": " + e.getMessage(), ipAddress);
            return AuthResult.error(Protocol.ERR_INTERNAL, "Terjadi kesalahan server saat mendaftar.");
        }
    }

    public AuthResult login(String username, String password, ClientHandler handler, String ipAddress) {
        String err = Validator.validateUsername(username);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }
        err = Validator.validatePassword(password);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }

        try {
            Optional<UserDao.UserRecord> opt = userDao.findByUsername(username);
            if (opt.isEmpty()) {
                logger.log("LOGIN_FAIL", "Username tidak ditemukan: " + username, ipAddress);
                return AuthResult.error(Protocol.ERR_BAD_CREDENTIALS, "Username atau password salah.");
            }
            UserDao.UserRecord record = opt.get();
            if (!verifyPassword(password, record.salt(), record.passwordHash())) {
                logger.log(record.id(), "LOGIN_FAIL", "Password salah untuk: " + username, ipAddress);
                return AuthResult.error(Protocol.ERR_BAD_CREDENTIALS, "Username atau password salah.");
            }
            if (!registry.tryAuthenticate(record.username(), handler)) {
                logger.log(record.id(), "LOGIN_FAIL", "Login ganda ditolak: " + record.username(), ipAddress);
                return AuthResult.error(Protocol.ERR_ALREADY_LOGGED_IN,
                        "Akun ini sedang aktif di perangkat/jendela lain.");
            }

            userDao.updateLastLogin(record.id());
            UserInfo info = record.toUserInfo(true);
            logger.log(record.id(), "LOGIN_OK", "Login berhasil: " + record.username(), ipAddress);
            return AuthResult.ok(info);
        } catch (SQLException e) {
            logger.log("ERROR", "Gagal login " + username + ": " + e.getMessage(), ipAddress);
            return AuthResult.error(Protocol.ERR_INTERNAL, "Terjadi kesalahan server saat login.");
        }
    }

    public AuthResult updateProfile(long userId, String newDisplayName, String oldPassword,
                                    String newPassword, String ipAddress) {
        String err = Validator.validateDisplayName(newDisplayName);
        if (err != null) {
            return AuthResult.error(Protocol.ERR_VALIDATION, err);
        }
        boolean changePassword = newPassword != null && !newPassword.isEmpty();
        if (changePassword) {
            err = Validator.validatePassword(newPassword);
            if (err != null) {
                return AuthResult.error(Protocol.ERR_VALIDATION, err);
            }
        }

        try {
            Optional<UserDao.UserRecord> opt = userDao.findById(userId);
            if (opt.isEmpty()) {
                return AuthResult.error(Protocol.ERR_NOT_FOUND, "Pengguna tidak ditemukan.");
            }
            UserDao.UserRecord record = opt.get();
            String trimmedDisplay = newDisplayName.trim();

            if (changePassword) {
                if (oldPassword == null || !verifyPassword(oldPassword, record.salt(), record.passwordHash())) {
                    return AuthResult.error(Protocol.ERR_BAD_CREDENTIALS, "Password lama tidak sesuai.");
                }
                String newSalt = generateSalt();
                String newHash = hashPassword(newPassword, newSalt);
                userDao.updatePassword(userId, newHash, newSalt);
            }
            userDao.updateDisplayName(userId, trimmedDisplay);

            UserInfo updated = new UserInfo(record.id(), record.username(), trimmedDisplay, true);
            logger.log(userId, "PROFILE_UPDATE", "Profil diperbarui: " + record.username(), ipAddress);
            return AuthResult.ok(updated);
        } catch (SQLException e) {
            logger.log(userId, "ERROR", "Gagal update profil: " + e.getMessage(), ipAddress);
            return AuthResult.error(Protocol.ERR_INTERNAL, "Gagal memperbarui profil.");
        }
    }

    private String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        secureRandom.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    private String hashPassword(String password, String saltBase64) {
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 tidak tersedia.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private boolean verifyPassword(String password, String saltBase64, String expectedHashBase64) {
        String actualHash = hashPassword(password, saltBase64);
        byte[] a = Base64.getDecoder().decode(actualHash);
        byte[] b = Base64.getDecoder().decode(expectedHashBase64);
        return MessageDigest.isEqual(a, b);
    }

    public record AuthResult(boolean success, UserInfo userInfo, String errorCode, String errorMessage) {
        public static AuthResult ok(UserInfo userInfo) {
            return new AuthResult(true, userInfo, null, null);
        }

        public static AuthResult error(String errorCode, String errorMessage) {
            return new AuthResult(false, null, errorCode, errorMessage);
        }
    }
}
