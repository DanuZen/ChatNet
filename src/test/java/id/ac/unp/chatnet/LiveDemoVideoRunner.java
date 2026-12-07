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
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runner demo Swing real-time yang merender frame JFrame aktif ke PNG 1280x720 untuk diencode ffmpeg ke MP4.
 */
public class LiveDemoVideoRunner {
    private static final int CANVAS_W = 1280;
    private static final int CANVAS_H = 720;

    public static void main(String[] args) throws Exception {
        Path tempRoot = Paths.get("target", "video-demo");
        Path framesDir = tempRoot.resolve("frames");
        Files.createDirectories(framesDir);
        try (var stream = Files.list(framesDir)) {
            stream.forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
        }
        Path dbPath = tempRoot.resolve("chatnet-video.db");
        Files.deleteIfExists(dbPath);

        SwingUtilities.invokeAndWait(() -> {
            try {
                FlatLightLaf.setup();
            } catch (Exception ignored) {
            }
        });

        int halfW = CANVAS_W / 2;
        int halfH = CANVAS_H / 2;
        List<JFrame> visibleFrames = new CopyOnWriteArrayList<>();
        AtomicBoolean recording = new AtomicBoolean(true);
        AtomicInteger frameCounter = new AtomicInteger(0);

        Thread recorderThread = new Thread(() -> {
            while (recording.get()) {
                try {
                    BufferedImage canvas = new BufferedImage(CANVAS_W, CANVAS_H, BufferedImage.TYPE_INT_RGB);
                    SwingUtilities.invokeAndWait(() -> {
                        Graphics2D g2 = canvas.createGraphics();
                        g2.setColor(new Color(235, 238, 242));
                        g2.fillRect(0, 0, CANVAS_W, CANVAS_H);
                        for (JFrame f : visibleFrames) {
                            if (f != null && f.isVisible()) {
                                Graphics2D fg = (Graphics2D) g2.create(f.getX(), f.getY(), f.getWidth(), f.getHeight());
                                f.paint(fg);
                                fg.dispose();
                            }
                        }
                        g2.dispose();
                    });
                    int idx = frameCounter.incrementAndGet();
                    ImageIO.write(canvas, "png", framesDir.resolve(String.format("frame_%05d.png", idx)).toFile());
                    Thread.sleep(100);
                } catch (Exception ignored) {
                }
            }
        }, "video-frame-capturer");
        recorderThread.setDaemon(true);
        recorderThread.start();

        try (Database db = new Database(dbPath.toString());
             ActivityLogger logger = new ActivityLogger(tempRoot.resolve("logs").toString(), new LogDao(db))) {

            UserDao userDao = new UserDao(db);
            MessageDao messageDao = new MessageDao(db);
            FileDao fileDao = new FileDao(db);
            LogDao logDao = new LogDao(db);
            ClientRegistry registry = new ClientRegistry();
            AuthService authService = new AuthService(userDao, registry, logger);
            ChatService chatService = new ChatService(messageDao, userDao, registry, logger);
            FileService fileService = new FileService(
                    tempRoot.resolve("storage").toString(), Validator.MAX_FILE_SIZE_BYTES,
                    fileDao, messageDao, userDao, registry, logger);

            ChatServer server = new ChatServer(0, registry, logDao, logger, authService, chatService, fileService);
            Thread serverThread = new Thread(() -> {
                try {
                    server.start();
                } catch (Exception ignored) {
                }
            }, "video-demo-server");
            serverThread.setDaemon(true);
            serverThread.start();

            long deadline = System.currentTimeMillis() + 5000;
            while (!server.isRunning() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            int port = server.getPort();
            String lanIp = InetAddress.getLocalHost().getHostAddress();

            // 1. DashboardFrame di kiri atas
            AtomicReference<DashboardFrame> dashRef = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                DashboardFrame dash = new DashboardFrame(registry, messageDao, fileDao, logger, server);
                dash.setBounds(0, 0, halfW, halfH);
                dash.setVisible(true);
                dashRef.set(dash);
                visibleFrames.add(dash);
            });
            Thread.sleep(1500);

            // 2. RegisterFrame & LoginFrame di kanan atas
            AtomicReference<RegisterFrame> regRef = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                RegisterFrame reg = new RegisterFrame(lanIp, port);
                reg.setLocation(halfW + 80, 20);
                reg.setVisible(true);
                regRef.set(reg);
                visibleFrames.add(reg);
            });
            Thread.sleep(1800);
            SwingUtilities.invokeAndWait(() -> {
                visibleFrames.remove(regRef.get());
                regRef.get().dispose();
            });

            AtomicReference<LoginFrame> loginRef = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                LoginFrame login = new LoginFrame(lanIp, port, "wira_23");
                login.setLocation(halfW + 80, 30);
                login.setVisible(true);
                loginRef.set(login);
                visibleFrames.add(login);
            });
            Thread.sleep(1800);
            SwingUtilities.invokeAndWait(() -> {
                visibleFrames.remove(loginRef.get());
                loginRef.get().dispose();
            });

            // 3. Login 3 client nyata dalam grid 2x2
            ClientSession c1 = loginClient(lanIp, port, "wira_23", "Wira Fikri", "pass123", halfW, 0, halfW, halfH, visibleFrames);
            Thread.sleep(800);
            ClientSession c2 = loginClient("127.0.0.1", port, "budi_01", "Budi Santoso", "pass123", 0, halfH, halfW, halfH, visibleFrames);
            Thread.sleep(800);
            ClientSession c3 = loginClient("127.0.0.1", port, "citra_2", "Citra Lestari", "pass123", halfW, halfH, halfW, halfH, visibleFrames);
            Thread.sleep(1200);

            UserInfo wiraUser = userDao.findByUsername("wira_23").orElseThrow().toUserInfo(true);
            UserInfo budiUser = userDao.findByUsername("budi_01").orElseThrow().toUserInfo(true);
            UserInfo citraUser = userDao.findByUsername("citra_2").orElseThrow().toUserInfo(true);

            // 4. Kirim pesan real-time dari 3 client
            var m1 = chatService.sendMessage(wiraUser, "", "Halo semua! Server aktif di " + lanIp, lanIp);
            Thread.sleep(1200);
            chatService.sendMessage(budiUser, "", "Halo Wira! Client 2 terhubung lancar.", "127.0.0.1");
            Thread.sleep(1200);
            var m3 = chatService.sendMessage(citraUser, "", "Client 3 juga aktif real-time!", "127.0.0.1");
            Thread.sleep(1400);

            // 5. Edit & hapus pesan
            chatService.editMessage(wiraUser, m1.data().getId(),
                    "Halo semua! Server aktif di LAN " + lanIp + " (terverifikasi)", lanIp);
            Thread.sleep(1500);
            chatService.deleteMessage(citraUser, m3.data().getId(), "127.0.0.1");
            Thread.sleep(1400);

            // 6. Kirim gambar PNG
            BufferedImage img = new BufferedImage(220, 110, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = img.createGraphics();
            g2.setColor(new Color(25, 95, 185));
            g2.fillRect(0, 0, 220, 110);
            g2.setColor(Color.WHITE);
            g2.drawString("ChatNet LAN Demo", 45, 58);
            g2.dispose();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(img, "png", baos);
            fileService.saveUploadedFile(budiUser, "", "demo-gambar.png", baos.toByteArray(), "127.0.0.1");
            SwingUtilities.invokeAndWait(() -> dashRef.get().refreshStatsAndClients());
            Thread.sleep(1800);

            // 7. Putuskan 1 client & segarkan Dashboard
            c3.conn().closeQuietly();
            SwingUtilities.invokeAndWait(() -> {
                visibleFrames.remove(c3.frame());
                c3.frame().dispose();
            });
            Thread.sleep(400);
            SwingUtilities.invokeAndWait(() -> dashRef.get().refreshStatsAndClients());
            Thread.sleep(1800);

            recording.set(false);
            recorderThread.join(2000);

            SwingUtilities.invokeAndWait(() -> {
                visibleFrames.clear();
                c1.frame().dispose();
                c2.frame().dispose();
                dashRef.get().dispose();
            });
            server.stop();
        }
        System.out.println("VIDEO_FRAMES_CAPTURED=" + frameCounter.get());
        System.exit(0);
    }

    private record ClientSession(MainFrame frame, ServerConnection conn) {
    }

    private static ClientSession loginClient(String host, int port, String username, String displayName,
                                             String password, int x, int y, int w, int h,
                                             List<JFrame> visibleFrames) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<MainFrame> frameRef = new AtomicReference<>();
        AtomicReference<ServerConnection> connRef = new AtomicReference<>();

        ServerConnection conn = ServerConnection.connect(host, port, new ServerConnection.ServerListener() {
            @Override
            public void onFrame(Protocol.Frame frame) {
                if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_REGISTER.equals(frame.field(0))) {
                    connRef.get().sendLine(Protocol.encode(Protocol.CMD_LOGIN, username, password));
                } else if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_LOGIN.equals(frame.field(0))) {
                    long uid = Long.parseLong(frame.field(1));
                    UserInfo info = new UserInfo(uid, frame.field(2), frame.field(3), true);
                    MainFrame mf = new MainFrame(connRef.get(), info, host, port);
                    mf.setBounds(x, y, w, h);
                    connRef.get().setListener(mf);
                    mf.setVisible(true);
                    visibleFrames.add(mf);
                    frameRef.set(mf);
                    latch.countDown();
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
        return new ClientSession(frameRef.get(), conn);
    }
}
