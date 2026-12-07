package id.ac.unp.chatnet.server.db;

import id.ac.unp.chatnet.common.model.ChatMessage;
import id.ac.unp.chatnet.common.model.FileInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DaoTest {
    private Database db;
    private UserDao userDao;
    private MessageDao messageDao;
    private FileDao fileDao;
    private LogDao logDao;

    @BeforeEach
    void setUp() throws SQLException {
        db = Database.inMemory();
        userDao = new UserDao(db);
        messageDao = new MessageDao(db);
        fileDao = new FileDao(db);
        logDao = new LogDao(db);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void userCrudAndSqlInjectionSafety() throws SQLException {
        long wiraId = userDao.createUser("wira_23", "Wira Fikri", "hash1", "salt1");
        assertTrue(wiraId > 0);

        Optional<UserDao.UserRecord> found = userDao.findByUsername("wira_23");
        assertTrue(found.isPresent());
        assertEquals("Wira Fikri", found.get().displayName());

        // Uji duplicate username ditolak
        assertThrows(SQLException.class, () -> userDao.createUser("wira_23", "Duplikat", "h", "s"));

        // Uji SQL injection tidak mengembalikan data
        assertTrue(userDao.findByUsername("' OR 1=1 --").isEmpty());

        assertTrue(userDao.updateDisplayName(wiraId, "Wira Updated"));
        assertEquals("Wira Updated", userDao.findById(wiraId).orElseThrow().displayName());
    }

    @Test
    void messageCrudAndHistory() throws SQLException {
        long u1 = userDao.createUser("user_satu", "User Satu", "h1", "s1");
        long u2 = userDao.createUser("user_dua", "User Dua", "h2", "s2");

        ChatMessage pub = messageDao.insert(u1, null, ChatMessage.TYPE_TEXT, "Halo umum", null);
        ChatMessage priv = messageDao.insert(u1, u2, ChatMessage.TYPE_TEXT, "Halo pribadi", null);

        List<ChatMessage> publicHistory = messageDao.findPublicHistory(50, null);
        assertEquals(1, publicHistory.size());
        assertEquals(pub.getId(), publicHistory.get(0).getId());

        List<ChatMessage> privateHistory = messageDao.findPrivateHistory(u1, u2, 50, null);
        assertEquals(1, privateHistory.size());
        assertEquals(priv.getId(), privateHistory.get(0).getId());

        // Edit oleh pemilik berhasil, oleh bukan pemilik ditolak
        assertFalse(messageDao.updateContent(pub.getId(), u2, "Dibajak"));
        assertTrue(messageDao.updateContent(pub.getId(), u1, "Halo umum (edited)"));
        ChatMessage edited = messageDao.findById(pub.getId()).orElseThrow();
        assertEquals("Halo umum (edited)", edited.getContent());
        assertNotNull(edited.getEditedAt());

        // Soft delete oleh pemilik
        assertFalse(messageDao.softDelete(pub.getId(), u2));
        assertTrue(messageDao.softDelete(pub.getId(), u1));
        assertTrue(messageDao.findPublicHistory(50, null).isEmpty());
    }

    @Test
    void fileAndLogDao() throws SQLException {
        long u1 = userDao.createUser("uploader1", "Uploader", "h", "s");
        FileInfo file = fileDao.insert(u1, "foto.png", "uuid_foto.png", 2048, "image/png");
        assertTrue(file.getId() > 0);
        assertEquals("foto.png", fileDao.findById(file.getId()).orElseThrow().getOriginalName());
        assertEquals(1, fileDao.countFiles());

        long sessionId = logDao.insertSession(u1, "127.0.0.1", "localhost");
        assertTrue(sessionId > 0);
        logDao.insertActivity(u1, "LOGIN_OK", "Login sukses", "127.0.0.1");
        logDao.closeSession(sessionId);

        assertEquals(1, logDao.findRecentActivities(10).size());
    }
}
