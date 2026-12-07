package id.ac.unp.chatnet.client.ui;

import id.ac.unp.chatnet.client.net.ServerConnection;
import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.model.UserInfo;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Jendela utama chat client (akan dilengkapi fitur chat, CRUD, dan transfer file pada Fase 3 & 4).
 */
public class MainFrame extends JFrame implements ServerConnection.ServerListener {
    private final ServerConnection connection;
    private final UserInfo currentUser;
    private final String host;
    private final int port;

    private final DefaultListModel<String> onlineListModel = new DefaultListModel<>();
    private final JList<String> onlineList = new JList<>(onlineListModel);
    private final JLabel userLabel = new JLabel();

    public MainFrame(ServerConnection connection, UserInfo currentUser, String host, int port) {
        this.connection = connection;
        this.currentUser = currentUser;
        this.host = host;
        this.port = port;

        setTitle("ChatNet - " + currentUser.getDisplayName() + " (@" + currentUser.getUsername() + ")");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(760, 500));

        initLayout();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                logoutAndExit();
            }
        });
        setLocationRelativeTo(null);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topBar = new JPanel(new BorderLayout());
        userLabel.setText("Masuk sebagai: " + currentUser.getDisplayName() + " (@" + currentUser.getUsername() + ")");
        JButton logoutBtn = new JButton("Keluar");
        logoutBtn.addActionListener(e -> logoutAndExit());
        topBar.add(userLabel, BorderLayout.WEST);
        topBar.add(logoutBtn, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        JPanel leftPanel = new JPanel(new BorderLayout(4, 4));
        leftPanel.setPreferredSize(new Dimension(200, 0));
        leftPanel.add(new JLabel("Pengguna Online"), BorderLayout.NORTH);
        leftPanel.add(new JScrollPane(onlineList), BorderLayout.CENTER);
        root.add(leftPanel, BorderLayout.WEST);

        JLabel centerPlaceholder = new JLabel("Area chat & transfer file (akan diaktifkan di Fase 3 & 4)", JLabel.CENTER);
        root.add(centerPlaceholder, BorderLayout.CENTER);

        setContentPane(root);
    }

    @Override
    public void onFrame(Protocol.Frame frame) {
        switch (frame.command()) {
            case Protocol.CMD_OK -> {
                if (Protocol.CMD_USERS.equals(frame.field(0))) {
                    onlineListModel.clear();
                    for (int i = 1; i + 1 < frame.fieldCount(); i += 2) {
                        String uname = frame.field(i);
                        String dname = frame.field(i + 1);
                        onlineListModel.addElement(dname + " (@" + uname + ")");
                    }
                }
            }
            case Protocol.CMD_USER_ONLINE -> {
                String entry = frame.field(1) + " (@" + frame.field(0) + ")";
                if (!onlineListModel.contains(entry)) {
                    onlineListModel.addElement(entry);
                }
            }
            case Protocol.CMD_USER_OFFLINE -> {
                String suffix = "(@" + frame.field(0) + ")";
                for (int i = onlineListModel.size() - 1; i >= 0; i--) {
                    if (onlineListModel.get(i).endsWith(suffix)) {
                        onlineListModel.remove(i);
                    }
                }
            }
            case Protocol.CMD_SERVER_NOTICE -> {
                JOptionPane.showMessageDialog(this, frame.field(0), "Pemberitahuan Server", JOptionPane.INFORMATION_MESSAGE);
            }
            default -> {
            }
        }
    }

    @Override
    public void onDisconnected(String reason) {
        if (!isDisplayable()) {
            return;
        }
        int choice = JOptionPane.showOptionDialog(
                this,
                reason + "\nApakah Anda ingin kembali ke layar login untuk sambung ulang?",
                "Koneksi Terputus",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                new Object[]{"Sambung Ulang", "Tutup"},
                "Sambung Ulang"
        );
        dispose();
        if (choice == JOptionPane.YES_OPTION) {
            new LoginFrame(host, port, currentUser.getUsername()).setVisible(true);
        } else {
            System.exit(0);
        }
    }

    private void logoutAndExit() {
        connection.sendLine(Protocol.encode(Protocol.CMD_LOGOUT));
        connection.setListener(null);
        connection.closeQuietly();
        dispose();
        new LoginFrame(host, port, currentUser.getUsername()).setVisible(true);
    }
}
