package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatServerTest {

    @TempDir
    Path tempDir;

    @Test
    void serverAcceptsMultipleClientsAndHandlesDisconnect() throws Exception {
        try (Database db = Database.inMemory();
             ActivityLogger logger = new ActivityLogger(tempDir.toString(), new LogDao(db))) {

            ClientRegistry registry = new ClientRegistry();
            ChatServer server = new ChatServer(0, registry, new LogDao(db), logger);

            Thread serverThread = new Thread(() -> {
                try {
                    server.start();
                } catch (Exception ignored) {
                }
            }, "test-server");
            serverThread.setDaemon(true);
            serverThread.start();

            long deadline = System.currentTimeMillis() + 5000;
            while (!server.isRunning() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            assertTrue(server.isRunning());
            int port = server.getPort();

            List<Socket> sockets = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                Socket s = new Socket("127.0.0.1", port);
                sockets.add(s);
                PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                out.println(Protocol.encode(Protocol.CMD_PING));
                String resp = in.readLine();
                Protocol.Frame frame = Protocol.decode(resp);
                assertEquals(Protocol.CMD_OK, frame.command());
                assertEquals(Protocol.CMD_PING, frame.field(0));
            }

            // Tutup paksa semua client; server harus tetap berjalan
            for (Socket s : sockets) {
                s.close();
            }
            Thread.sleep(150);
            assertTrue(server.isRunning());
            server.stop();
        }
    }
}
