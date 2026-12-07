package id.ac.unp.chatnet.server.ui;

import id.ac.unp.chatnet.server.ChatServer;
import id.ac.unp.chatnet.server.ClientHandler;
import id.ac.unp.chatnet.server.ClientRegistry;
import id.ac.unp.chatnet.server.db.FileDao;
import id.ac.unp.chatnet.server.db.MessageDao;
import id.ac.unp.chatnet.server.log.ActivityLogger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;

/**
 * Dashboard monitoring server berbasis Swing (tabel client, statistik real-time, dan log langsung).
 */
public class DashboardFrame extends JFrame {
    private final ClientRegistry registry;
    private final MessageDao messageDao;
    private final FileDao fileDao;
    private final ChatServer server;

    private final JLabel statusLabel = new JLabel("Server: Berjalan");
    private final JLabel onlineCountLabel = new JLabel("User Online: 0");
    private final JLabel connCountLabel = new JLabel("Koneksi Aktif: 0");
    private final JLabel msgCountLabel = new JLabel("Total Pesan: 0");
    private final JLabel fileCountLabel = new JLabel("Total File: 0");

    private final DefaultTableModel clientTableModel = new DefaultTableModel(
            new Object[]{"IP Address", "Hostname", "Username", "Waktu Konek", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTextArea logArea = new JTextArea();
    private final Timer refreshTimer;

    public DashboardFrame(ClientRegistry registry, MessageDao messageDao, FileDao fileDao,
                          ActivityLogger logger, ChatServer server) {
        this.registry = registry;
        this.messageDao = messageDao;
        this.fileDao = fileDao;
        this.server = server;

        setTitle("ChatNet Server - Dashboard Monitoring");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(920, 600);
        setLocationRelativeTo(null);

        initLayout();
        logger.addListener(this::appendLog);

        this.refreshTimer = new Timer(1000, e -> refreshStatsAndClients());
        this.refreshTimer.start();
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // Header + Stats
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JLabel title = new JLabel("ChatNet Server Monitoring");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        header.add(title, BorderLayout.WEST);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton refreshBtn = new JButton("Segarkan");
        JButton stopBtn = new JButton("Hentikan Server");
        refreshBtn.addActionListener(e -> refreshStatsAndClients());
        stopBtn.addActionListener(e -> {
            server.stop();
            statusLabel.setText("Server: Dihentikan");
            stopBtn.setEnabled(false);
        });
        controls.add(refreshBtn);
        controls.add(stopBtn);
        header.add(controls, BorderLayout.EAST);

        JPanel statsBar = new JPanel(new GridLayout(1, 5, 10, 0));
        statsBar.setBorder(BorderFactory.createTitledBorder("Statistik"));
        statsBar.add(statusLabel);
        statsBar.add(onlineCountLabel);
        statsBar.add(connCountLabel);
        statsBar.add(msgCountLabel);
        statsBar.add(fileCountLabel);

        JPanel north = new JPanel(new BorderLayout(8, 8));
        north.add(header, BorderLayout.NORTH);
        north.add(statsBar, BorderLayout.SOUTH);
        root.add(north, BorderLayout.NORTH);

        // Split Pane: Tabel Client & Log Langsung
        JTable clientTable = new JTable(clientTableModel);
        JScrollPane tableScroll = new JScrollPane(clientTable);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Daftar Client Terhubung"));

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Log Aktivitas Langsung"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        splitPane.setDividerLocation(250);
        root.add(splitPane, BorderLayout.CENTER);

        setContentPane(root);
    }

    public void refreshStatsAndClients() {
        statusLabel.setText("Server: " + (server.isRunning() ? "Listening :" + server.getPort() : "Berhenti"));
        onlineCountLabel.setText("User Online: " + registry.getOnlineCount());
        connCountLabel.setText("Koneksi Aktif: " + registry.getConnectionCount());

        try {
            msgCountLabel.setText("Total Pesan: " + messageDao.countActiveMessages());
            fileCountLabel.setText("Total File: " + fileDao.countFiles());
        } catch (SQLException ignored) {
        }

        clientTableModel.setRowCount(0);
        for (ClientHandler handler : registry.getAllConnections()) {
            String uname = handler.getUsername();
            clientTableModel.addRow(new Object[]{
                    handler.getIpAddress(),
                    handler.getHostname(),
                    uname != null ? uname : "-",
                    handler.getConnectedAt(),
                    uname != null ? "Online" : "Belum Login"
            });
        }
    }

    public void appendLog(String line) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(line + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    @Override
    public void dispose() {
        refreshTimer.stop();
        super.dispose();
    }
}
