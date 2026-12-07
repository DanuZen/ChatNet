package id.ac.unp.chatnet;

import com.formdev.flatlaf.FlatLightLaf;
import id.ac.unp.chatnet.client.net.ServerConnection;
import id.ac.unp.chatnet.client.ui.LoginFrame;
import id.ac.unp.chatnet.client.ui.MainFrame;
import id.ac.unp.chatnet.client.ui.RegisterFrame;
import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.UserInfo;
import id.ac.unp.chatnet.server.ChatServer;
import id.ac.unp.chatnet.server.ClientRegistry;
import id.ac.unp.chatnet.server.db.Database;
import id.ac.unp.chatnet.server.db.FileDao;
import id.ac.unp.chatnet.server.db.LogDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.db.UserDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;
import id.ac.unp.chatnet.server.service.AuthService;
import id.ac.unp.chatnet.server.service.ChatService;
import id.ac.unp.chatnet.server.service.FileService;
import id.ac.unp.chatnet.server.ui.DashboardFrame;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runner otomatis untuk verifikasi GUI (TC-17, TC-18) dan pengambilan screenshot nyata Swing.
 */
public class GuiVerificationRunner {
    public static void main(String[] args) throws Exception {
        Path outDir = Paths.get("report", "screenshots");
        Files.createDirectories(outDir);

        Path tempRoot = Paths.get("target", "gui-demo");
        Files.createDirectories(tempRoot);
        Path dbPath = tempRoot.resolve("chatnet-demo.db");
        Files.deleteIfExists(dbPath);
        Path logsDir = tempRoot.resolve("logs");
        Path storageDir = tempRoot.resolve("storage");

        SwingUtilities.invokeAndWait(() -> {
            try {
                FlatLightLaf.setup();
            } catch (Exception ignored) {
            }
        });

        try (Database db = new Database(dbPath.toString());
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
            }, "gui-demo-server");
            serverThread.setDaemon(true);
            serverThread.start();

            long deadline = System.currentTimeMillis() + 5000;
            while (!server.isRunning() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            int port = server.getPort();
            String lanIp = InetAddress.getLocalHost().getHostAddress();

            // 1. Capture RegisterFrame & LoginFrame
            AtomicReference<RegisterFrame> regRef = new AtomicReference<>();
            AtomicReference<LoginFrame> loginRef = new AtomicReference<>();
            AtomicReference<DashboardFrame> dashRef = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                DashboardFrame dash = new DashboardFrame(registry, messageDao, fileDao, logger, server);
                dash.setVisible(true);
                dashRef.set(dash);

                RegisterFrame reg = new RegisterFrame(lanIp, port);
                reg.setVisible(true);
                regRef.set(reg);

                LoginFrame login = new LoginFrame(lanIp, port, "wira_23");
                login.setVisible(true);
                loginRef.set(login);
            });
            Thread.sleep(300);
            captureFrame(regRef.get(), outDir.resolve("01-register.png").toFile());
            captureFrame(loginRef.get(), outDir.resolve("02-login.png").toFile());
            SwingUtilities.invokeAndWait(() -> {
                regRef.get().dispose();
                loginRef.get().dispose();
            });

            // 2. Register & Login 3 clients (1 via LAN IP, 2 via 127.0.0.1)
            MainFrame aliceFrame = loginAsMainFrame(lanIp, port, "wira_23", "Wira Fikri", "pass123");
            MainFrame bobFrame = loginAsMainFrame("127.0.0.1", port, "budi_01", "Budi Santoso", "pass123");
            MainFrame charlieFrame = loginAsMainFrame("127.0.0.1", port, "citra_2", "Citra Lestari", "pass123");

            // Kirim beberapa pesan & edit 1 pesan & upload gambar sample.png
            // Gunakan koneksi langsung dari aliceFrame lewat refleksi/helper atau kirim protokol
            // Kita kirim pesan lewat ServerConnection baru untuk simulasi cepat, atau langsung di EDT:
            Thread.sleep(300);

            // Kirim pesan melalui service agar tampil real-time di 3 MainFrame
            UserInfo wiraUser = userDao.findByUsername("wira_23").orElseThrow().toUserInfo(true);
            UserInfo budiUser = userDao.findByUsername("budi_01").orElseThrow().toUserInfo(true);
            UserInfo citraUser = userDao.findByUsername("citra_2").orElseThrow().toUserInfo(true);

            var m1 = chatService.sendMessage(wiraUser, "", "Halo semua, server ChatNet sudah berjalan di LAN!", lanIp);
            chatService.sendMessage(budiUser, "", "Halo Wira! Koneksi dari client 2 lancar.", "127.0.0.1");
            chatService.sendMessage(citraUser, "", "Client 3 juga sudah terhubung real-time.", "127.0.0.1");
            chatService.editMessage(wiraUser, m1.data().getId(),
                    "Halo semua, server ChatNet sudah berjalan di LAN " + lanIp + "!", lanIp);

            // Buat gambar PNG kecil dan kirim lewat FileService
            BufferedImage sampleImg = new BufferedImage(180, 90, BufferedImage.TYPE_INT_RGB);
            Graphics2D ig = sampleImg.createGraphics();
            ig.setColor(new Color(30, 110, 200));
            ig.fillRect(0, 0, 180, 90);
            ig.setColor(Color.WHITE);
            ig.drawString("ChatNet Demo Image", 28, 50);
            ig.dispose();
            ByteArrayOutputStream imgBytes = new ByteArrayOutputStream();
            ImageIO.write(sampleImg, "png", imgBytes);
            fileService.saveUploadedFile(budiUser, "", "topologi-lan.png", imgBytes.toByteArray(), "127.0.0.1");

            Thread.sleep(500);
            SwingUtilities.invokeAndWait(() -> dashRef.get().refreshStatsAndClients());
            Thread.sleep(300);

            captureFrame(aliceFrame, outDir.resolve("03-chat-3-client.png").toFile());
            captureFrame(dashRef.get(), outDir.resolve("04-dashboard-server.png").toFile());

            // Simpan ringkasan server.log dan isi database untuk bahan laporan
            String logText = Files.readString(logsDir.resolve("server.log"));
            Files.writeString(outDir.resolve("05-server-log.txt"), logText);

            StringBuilder dbDump = new StringBuilder();
            try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
                dbDump.append("=== USERS ===\n");
                try (ResultSet rs = st.executeQuery("SELECT id, username, display_name, last_login FROM users")) {
                    while (rs.next()) {
                        dbDump.append(String.format("%d | %s | %s | %s%n",
                                rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)));
                    }
                }
                dbDump.append("\n=== MESSAGES ===\n");
                try (ResultSet rs = st.executeQuery("SELECT id, sender_id, msg_type, content, edited_at FROM messages")) {
                    while (rs.next()) {
                        dbDump.append(String.format("%d | sender=%d | %s | %s | edited=%s%n",
                                rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5)));
                    }
                }
                dbDump.append("\n=== FILES ===\n");
                try (ResultSet rs = st.executeQuery("SELECT id, original_name, size_bytes, mime_type FROM files")) {
                    while (rs.next()) {
                        dbDump.append(String.format("%d | %s | %d B | %s%n",
                                rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4)));
                    }
                }
            }
            Files.writeString(outDir.resolve("06-db-summary.txt"), dbDump.toString());

            // 3. Verifikasi TC-17: matikan server saat client aktif -> tidak membeku
            CountDownLatch disconnectedLatch = new CountDownLatch(1);
            AtomicBoolean cleanDisconnect = new AtomicBoolean(false);
            ServerConnection probeConn = ServerConnection.connect("127.0.0.1", port, new ServerConnection.ServerListener() {
                @Override
                public void onFrame(Protocol.Frame frame) {
                }

                @Override
                public void onDisconnected(String reason) {
                    cleanDisconnect.set(true);
                    disconnectedLatch.countDown();
                }
            });

            SwingUtilities.invokeAndWait(() -> {
                aliceFrame.dispose();
                bobFrame.dispose();
                charlieFrame.dispose();
                dashRef.get().dispose();
            });
            server.stop();

            boolean tc17Ok = disconnectedLatch.await(3, TimeUnit.SECONDS) && cleanDisconnect.get();
            probeConn.closeQuietly();
            System.out.println("GUI_DEMO_OK lanIp=" + lanIp + " port=" + port
                    + " online=" + registry.getOnlineCount() + " tc17Disconnect=" + tc17Ok);
            System.exit(0);
        }
    }

    private static MainFrame loginAsMainFrame(String host, int port, String username,
                                            String displayName, String password) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<MainFrame> frameRef = new AtomicReference<>();
        AtomicReference<ServerConnection> connRef = new AtomicReference<>();

        ServerConnection conn = ServerConnection.connect(host, port, new ServerConnection.ServerListener() {
            private boolean registered;

            @Override
            public void onFrame(Protocol.Frame frame) {
                if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_REGISTER.equals(frame.field(0))) {
                    registered = true;
                    connRef.get().sendLine(Protocol.encode(Protocol.CMD_LOGIN, username, password));
                } else if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_LOGIN.equals(frame.field(0))) {
                    long uid = Long.parseLong(frame.field(1));
                    UserInfo info = new UserInfo(uid, frame.field(2), frame.field(3), true);
                    MainFrame mf = new MainFrame(connRef.get(), info, host, port);
                    connRef.get().setListener(mf);
                    mf.setVisible(true);
                    frameRef.set(mf);
                    latch.countDown();
                } else if (Protocol.CMD_ERROR.equals(frame.command()) && !registered) {
                    connRef.get().sendLine(Protocol.encode(Protocol.CMD_LOGIN, username, password));
                }
            }

            @Override
            public void onDisconnected(String reason) {
                latch.countDown();
            }
        });
        connRef.set(conn);
        conn.sendLine(Protocol.encode(Protocol.CMD_REGISTER, username, displayName, password));
        latch.await(5, TimeUnit.SECONDS);
        return frameRef.get();
    }

    private static void captureFrame(JFrame frame, File outFile) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                BufferedImage img = new BufferedImage(
                        Math.max(1, frame.getWidth()),
                        Math.max(1, frame.getHeight()),
                        BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                frame.paint(g2);
                g2.dispose();
                ImageIO.write(img, "png", outFile);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }
}
