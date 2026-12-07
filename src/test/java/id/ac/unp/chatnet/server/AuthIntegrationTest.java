package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void registerLoginDuplicateLoginAndLogoutFlow() throws Exception {
        try (Database db = Database.inMemory();
             ActivityLogger logger = new ActivityLogger(tempDir.toString(), new LogDao(db))) {

            ClientRegistry registry = new ClientRegistry();
            UserDao userDao = new UserDao(db);
            LogDao logDao = new LogDao(db);
            AuthService authService = new AuthService(userDao, registry, logger);
            ChatServer server = new ChatServer(0, registry, logDao, logger, authService);

            Thread serverThread = new Thread(() -> {
                try {
                    server.start();
                } catch (Exception ignored) {
                }
            }, "auth-test-server");
            serverThread.setDaemon(true);
            serverThread.start();

            long deadline = System.currentTimeMillis() + 5000;
            while (!server.isRunning() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            int port = server.getPort();

            try (Socket c1 = new Socket("127.0.0.1", port);
                 Socket c2 = new Socket("127.0.0.1", port)) {

                PrintWriter out1 = new PrintWriter(c1.getOutputStream(), true, StandardCharsets.UTF_8);
                BufferedReader in1 = new BufferedReader(new InputStreamReader(c1.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out2 = new PrintWriter(c2.getOutputStream(), true, StandardCharsets.UTF_8);
                BufferedReader in2 = new BufferedReader(new InputStreamReader(c2.getInputStream(), StandardCharsets.UTF_8));

                // TC-03: Register invalid username ditolak server
                out1.println(Protocol.encode(Protocol.CMD_REGISTER, "ab", "Nama", "pass123"));
                Protocol.Frame errInvalid = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_ERROR, errInvalid.command());
                assertEquals(Protocol.ERR_VALIDATION, errInvalid.field(1));

                // TC-01: Register valid
                out1.println(Protocol.encode(Protocol.CMD_REGISTER, "wira_23", "Wira Fikri", "rahasia123"));
                Protocol.Frame okReg = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_OK, okReg.command());
                assertEquals(Protocol.CMD_REGISTER, okReg.field(0));

                // TC-02: Register username sama ditolak USERNAME_TAKEN
                out2.println(Protocol.encode(Protocol.CMD_REGISTER, "wira_23", "Wira Lain", "rahasia123"));
                Protocol.Frame errTaken = Protocol.decode(in2.readLine());
                assertEquals(Protocol.CMD_ERROR, errTaken.command());
                assertEquals(Protocol.ERR_USERNAME_TAKEN, errTaken.field(1));

                // TC-05: Login password salah ditolak BAD_CREDENTIALS
                out1.println(Protocol.encode(Protocol.CMD_LOGIN, "wira_23", "salah999"));
                Protocol.Frame errBad = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_ERROR, errBad.command());
                assertEquals(Protocol.ERR_BAD_CREDENTIALS, errBad.field(1));

                // TC-04: Login valid -> OK|LOGIN + OK|USERS
                out1.println(Protocol.encode(Protocol.CMD_LOGIN, "wira_23", "rahasia123"));
                Protocol.Frame okLogin = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_OK, okLogin.command());
                assertEquals(Protocol.CMD_LOGIN, okLogin.field(0));
                assertEquals("wira_23", okLogin.field(2));

                Protocol.Frame okUsers = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_OK, okUsers.command());
                assertEquals(Protocol.CMD_USERS, okUsers.field(0));
                assertEquals("wira_23", okUsers.field(1));

                // TC-06: Login ganda ditolak ALREADY_LOGGED_IN
                out2.println(Protocol.encode(Protocol.CMD_LOGIN, "wira_23", "rahasia123"));
                Protocol.Frame errDup = Protocol.decode(in2.readLine());
                assertEquals(Protocol.CMD_ERROR, errDup.command());
                assertEquals(Protocol.ERR_ALREADY_LOGGED_IN, errDup.field(1));

                // Logout c1 -> c2 bisa login
                out1.println(Protocol.encode(Protocol.CMD_LOGOUT));
                Protocol.Frame okLogout = Protocol.decode(in1.readLine());
                assertEquals(Protocol.CMD_OK, okLogout.command());
                assertEquals(Protocol.CMD_LOGOUT, okLogout.field(0));

                out2.println(Protocol.encode(Protocol.CMD_LOGIN, "wira_23", "rahasia123"));
                Protocol.Frame okLogin2 = Protocol.decode(in2.readLine());
                assertEquals(Protocol.CMD_OK, okLogin2.command());
                assertTrue(registry.isOnline("wira_23"));
            }

            server.stop();
        }
    }
}
