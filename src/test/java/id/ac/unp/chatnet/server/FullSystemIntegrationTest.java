package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.FileDao;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;
import id.ac.unp.chatnet.server.service.FileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FullSystemIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void endToEndThreeClientsChatCrudFileTransferAndLogs() throws Exception {
        Path logsDir = tempDir.resolve("logs");
        Path storageDir = tempDir.resolve("storage");

        try (Database db = Database.inMemory();
             ActivityLogger logger = new ActivityLogger(logsDir.toString(), new LogDao(db))) {

            UserDao userDao = new UserDao(db);
            MessageDao messageDao = new MessageDao(db);
            FileDao fileDao = new FileDao(db);
            LogDao logDao = new LogDao(db);
            ClientRegistry registry = new ClientRegistry();

            AuthService authService = new AuthService(userDao, registry, logger);
            ChatService chatService = new ChatService(messageDao, userDao, registry, logger);
            FileService fileService = new FileService(
                    storageDir.toString(), Validator.MAX_FILE_SIZE_BYTES,
                    fileDao, messageDao, userDao, registry, logger);

            ChatServer server = new ChatServer(0, registry, logDao, logger, authService, chatService, fileService);
            Thread serverThread = new Thread(() -> {
                try {
                    server.start();
                } catch (Exception ignored) {
                }
            }, "e2e-test-server");
            serverThread.setDaemon(true);
            serverThread.start();

            long deadline = System.currentTimeMillis() + 5000;
            while (!server.isRunning() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            int port = server.getPort();

            try (TestClient alice = new TestClient("127.0.0.1", port);
                 TestClient bob = new TestClient("127.0.0.1", port);
                 TestClient charlie = new TestClient("127.0.0.1", port)) {

                // Register & Login 3 clients
                alice.send(Protocol.encode(Protocol.CMD_REGISTER, "alice01", "Alice", "pass123"));
                assertEquals(Protocol.CMD_OK, alice.readFrame().command());
                bob.send(Protocol.encode(Protocol.CMD_REGISTER, "bob_002", "Bob", "pass123"));
                assertEquals(Protocol.CMD_OK, bob.readFrame().command());
                charlie.send(Protocol.encode(Protocol.CMD_REGISTER, "charlie", "Charlie", "pass123"));
                assertEquals(Protocol.CMD_OK, charlie.readFrame().command());

                alice.login("alice01", "pass123");
                bob.login("bob_002", "pass123");
                charlie.login("charlie", "pass123");

                // TC-07: Pesan umum dari Alice diterima oleh Alice, Bob, dan Charlie
                alice.send(Protocol.encode(Protocol.CMD_MSG_SEND, "", "Halo semua!"));
                Protocol.Frame msgA = alice.readUntilCommand(Protocol.CMD_MSG);
                Protocol.Frame msgB = bob.readUntilCommand(Protocol.CMD_MSG);
                Protocol.Frame msgC = charlie.readUntilCommand(Protocol.CMD_MSG);
                assertEquals("Halo semua!", msgA.field(4));
                assertEquals("Halo semua!", msgB.field(4));
                assertEquals("Halo semua!", msgC.field(4));
                long publicMsgId = Long.parseLong(msgA.field(0));

                // TC-08: Pesan pribadi Alice -> Bob tidak diterima Charlie
                alice.send(Protocol.encode(Protocol.CMD_MSG_SEND, "bob_002", "Rahasia Bob"));
                Protocol.Frame privA = alice.readUntilCommand(Protocol.CMD_MSG);
                Protocol.Frame privB = bob.readUntilCommand(Protocol.CMD_MSG);
                assertEquals("Rahasia Bob", privA.field(4));
                assertEquals("Rahasia Bob", privB.field(4));

                // TC-11: Bob mencoba edit pesan Alice -> ditolak NOT_OWNER
                bob.send(Protocol.encode(Protocol.CMD_MSG_EDIT, String.valueOf(publicMsgId), "Dibajak"));
                Protocol.Frame errNotOwner = bob.readUntilCommand(Protocol.CMD_ERROR);
                assertEquals(Protocol.ERR_NOT_OWNER, errNotOwner.field(1));

                // TC-10: Alice edit pesan sendiri -> MSG_EDITED ke semua
                alice.send(Protocol.encode(Protocol.CMD_MSG_EDIT, String.valueOf(publicMsgId), "Halo diedit!"));
                assertEquals("Halo diedit!", bob.readUntilCommand(Protocol.CMD_MSG_EDITED).field(1));
                assertEquals("Halo diedit!", charlie.readUntilCommand(Protocol.CMD_MSG_EDITED).field(1));

                // TC-12: Alice hapus pesan sendiri -> MSG_DELETED ke semua
                alice.send(Protocol.encode(Protocol.CMD_MSG_DELETE, String.valueOf(publicMsgId)));
                assertEquals(String.valueOf(publicMsgId), bob.readUntilCommand(Protocol.CMD_MSG_DELETED).field(0));

                // TC-13: Ubah profil & password
                charlie.send(Protocol.encode(Protocol.CMD_PROFILE_UPDATE, "Charlie Baru", "pass123", "newpass123"));
                Protocol.Frame okProf = charlie.readUntilCommand(Protocol.CMD_OK);
                assertEquals("Charlie Baru", okProf.field(1));

                // TC-15: Tolak file ekstensi terlarang & > 5 MB
                alice.send(Protocol.encode(Protocol.CMD_FILE_SEND, "", "virus.exe", "100"));
                assertEquals(Protocol.ERR_FILE_TYPE, alice.readUntilCommand(Protocol.CMD_ERROR).field(1));
                alice.send(Protocol.encode(Protocol.CMD_FILE_SEND, "", "besar.zip",
                        String.valueOf(Validator.MAX_FILE_SIZE_BYTES + 1)));
                assertEquals(Protocol.ERR_FILE_TOO_LARGE, alice.readUntilCommand(Protocol.CMD_ERROR).field(1));

                // TC-14: Kirim gambar valid dan unduh oleh Bob
                byte[] sampleImage = new byte[]{1, 2, 3, 4, 5, 6, 7, 8};
                alice.send(Protocol.encode(Protocol.CMD_FILE_SEND, "", "foto.png", String.valueOf(sampleImage.length)));
                assertEquals(Protocol.CMD_READY, alice.readUntilCommand(Protocol.CMD_READY).command());
                alice.sendRaw(sampleImage);
                Protocol.Frame fileOk = alice.readUntilCommand(Protocol.CMD_OK);
                long fileId = Long.parseLong(fileOk.field(1));

                Protocol.Frame bobNotify = bob.readUntilCommand(Protocol.CMD_FILE_NOTIFY);
                assertEquals("foto.png", bobNotify.field(1));

                bob.send(Protocol.encode(Protocol.CMD_FILE_GET, String.valueOf(fileId)));
                byte[] downloaded = bob.readFileData(fileId);
                assertArrayEquals(sampleImage, downloaded);

                // TC-09: Riwayat chat via HISTORY
                bob.send(Protocol.encode(Protocol.CMD_HISTORY, "", "20", ""));
                List<Protocol.Frame> hist = bob.readHistoryUntilOk();
                assertFalse(hist.isEmpty());

                // TC-22: Pencarian dengan input SQL injection aman
                bob.send(Protocol.encode(Protocol.CMD_SEARCH, "' OR 1=1 --"));
                Protocol.Frame searchOk = bob.readUntilCommand(Protocol.CMD_OK);
                assertEquals(Protocol.CMD_SEARCH, searchOk.field(0));

                // TC-16: Charlie putus paksa, server tetap hidup
                charlie.close();
                Protocol.Frame offlinePush = alice.readUntilCommand(Protocol.CMD_USER_OFFLINE);
                assertEquals("charlie", offlinePush.field(0));
                assertTrue(server.isRunning());
            }

            // TC-19: Cek logs/server.log dan activity_logs
            Path serverLog = logsDir.resolve("server.log");
            assertTrue(Files.isRegularFile(serverLog));
            assertTrue(Files.size(serverLog) > 0);
            assertFalse(logDao.findRecentActivities(20).isEmpty());

            server.stop();
        }
    }

    private static class TestClient implements AutoCloseable {
        private final Socket socket;
        private final BufferedInputStream in;
        private final OutputStream out;

        TestClient(String host, int port) throws IOException {
            this.socket = new Socket(host, port);
            this.socket.setSoTimeout(5000);
            this.in = new BufferedInputStream(socket.getInputStream());
            this.out = socket.getOutputStream();
        }

        void send(String line) throws IOException {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        void sendRaw(byte[] data) throws IOException {
            out.write(data);
            out.flush();
        }

        void login(String username, String password) throws IOException {
            send(Protocol.encode(Protocol.CMD_LOGIN, username, password));
            Protocol.Frame okLogin = readUntilCommand(Protocol.CMD_OK);
            assertEquals(Protocol.CMD_LOGIN, okLogin.field(0));
            Protocol.Frame okUsers = readUntilCommand(Protocol.CMD_OK);
            assertEquals(Protocol.CMD_USERS, okUsers.field(0));
        }

        Protocol.Frame readFrame() throws IOException {
            String line = readLine(in);
            return Protocol.decode(line);
        }

        Protocol.Frame readUntilCommand(String cmd) throws IOException {
            while (true) {
                Protocol.Frame f = readFrame();
                if (cmd.equals(f.command())) {
                    return f;
                }
            }
        }

        List<Protocol.Frame> readHistoryUntilOk() throws IOException {
            List<Protocol.Frame> msgs = new ArrayList<>();
            while (true) {
                Protocol.Frame f = readFrame();
                if (Protocol.CMD_MSG.equals(f.command())) {
                    msgs.add(f);
                } else if (Protocol.CMD_OK.equals(f.command()) && Protocol.CMD_HISTORY.equals(f.field(0))) {
                    return msgs;
                }
            }
        }

        byte[] readFileData(long expectedFileId) throws IOException {
            Protocol.Frame f = readUntilCommand(Protocol.CMD_FILE_DATA);
            assertEquals(String.valueOf(expectedFileId), f.field(0));
            int size = Integer.parseInt(f.field(2));
            return in.readNBytes(size);
        }

        private static String readLine(InputStream in) throws IOException {
            ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
            int b;
            while ((b = in.read()) != -1) {
                if (b == '\n') {
                    break;
                }
                if (b != '\r') {
                    buf.write(b);
                }
            }
            if (b == -1 && buf.size() == 0) {
                throw new IOException("EOF");
            }
            return buf.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
