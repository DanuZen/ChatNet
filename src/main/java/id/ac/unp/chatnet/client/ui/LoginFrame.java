package id.ac.unp.chatnet.client.ui;

import id.ac.unp.chatnet.client.net.ServerConnection;
import id.ac.unp.chatnet.common.Config;
import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.UserInfo;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;

/**
 * Jendela login client ChatNet dengan validasi client-side sebelum mengirim ke server.
 */
public class LoginFrame extends JFrame implements ServerConnection.ServerListener {
    private final JTextField hostField = new JTextField(18);
    private final JTextField portField = new JTextField(6);
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JButton loginButton = new JButton("Masuk");
    private final JButton registerButton = new JButton("Daftar Akun");
    private final JLabel statusLabel = new JLabel(" ");

    private ServerConnection activeConnection;

    public LoginFrame() {
        this(Config.loadDefault().getServerHost(), Config.loadDefault().getServerPort(), "");
    }

    public LoginFrame(String host, int port, String prefillUsername) {
        setTitle("ChatNet - Masuk");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        hostField.setText(host);
        portField.setText(String.valueOf(port));
        usernameField.setText(prefillUsername == null ? "" : prefillUsername);

        initLayout();
        initActions();
        pack();
        setLocationRelativeTo(null);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JLabel title = new JLabel("ChatNet");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel subtitle = new JLabel("Sistem Chat Multi-Client (TCP Socket)");
        subtitle.setForeground(new Color(95, 105, 115));

        JPanel header = new JPanel(new BorderLayout(2, 2));
        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gbc, 0, "Server IP/Host", hostField);
        addRow(form, gbc, 1, "Port", portField);
        addRow(form, gbc, 2, "Username", usernameField);
        addRow(form, gbc, 3, "Password", passwordField);

        root.add(form, BorderLayout.CENTER);

        statusLabel.setForeground(new Color(180, 40, 40));

        JPanel buttons = new JPanel(new GridBagLayout());
        GridBagConstraints bgbc = new GridBagConstraints();
        bgbc.insets = new Insets(4, 4, 4, 4);
        bgbc.fill = GridBagConstraints.HORIZONTAL;
        bgbc.weightx = 1.0;
        buttons.add(loginButton, bgbc);
        bgbc.gridx = 1;
        buttons.add(registerButton, bgbc);

        JPanel footer = new JPanel(new BorderLayout(4, 6));
        footer.add(statusLabel, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(loginButton);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(comp, gbc);
    }

    private void initActions() {
        loginButton.addActionListener(e -> attemptLogin());
        registerButton.addActionListener(e -> {
            int port = parsePort(portField.getText().trim());
            new RegisterFrame(hostField.getText().trim(), port > 0 ? port : Config.DEFAULT_PORT).setVisible(true);
            dispose();
        });
    }

    private void attemptLogin() {
        String host = hostField.getText().trim();
        int port = parsePort(portField.getText().trim());
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (host.isEmpty()) {
            setStatus("Host server tidak boleh kosong.");
            return;
        }
        if (port <= 0) {
            setStatus("Port harus angka antara 1-65535.");
            return;
        }
        String err = Validator.validateUsername(username);
        if (err != null) {
            setStatus(err);
            return;
        }
        err = Validator.validatePassword(password);
        if (err != null) {
            setStatus(err);
            return;
        }

        setBusy(true, "Menghubungkan ke server...");
        Thread worker = new Thread(() -> {
            try {
                ServerConnection conn = ServerConnection.connect(host, port, this);
                this.activeConnection = conn;
                conn.sendLine(Protocol.encode(Protocol.CMD_LOGIN, username, password));
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(false, "Gagal terhubung ke server: " + ex.getMessage());
                });
            }
        }, "chatnet-login-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @Override
    public void onFrame(Protocol.Frame frame) {
        if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_LOGIN.equals(frame.field(0))) {
            long userId = Long.parseLong(frame.field(1));
            String username = frame.field(2);
            String displayName = frame.field(3);
            UserInfo user = new UserInfo(userId, username, displayName, true);
            String host = hostField.getText().trim();
            int port = parsePort(portField.getText().trim());

            MainFrame mainFrame = new MainFrame(activeConnection, user, host, port);
            activeConnection.setListener(mainFrame);
            mainFrame.setVisible(true);
            dispose();
            return;
        }

        if (Protocol.CMD_ERROR.equals(frame.command()) && Protocol.CMD_LOGIN.equals(frame.field(0))) {
            String message = frame.field(2);
            closePendingConnection();
            setBusy(false, message);
        }
    }

    @Override
    public void onDisconnected(String reason) {
        if (isDisplayable()) {
            setBusy(false, reason);
            JOptionPane.showMessageDialog(this, reason, "Koneksi Terputus", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void closePendingConnection() {
        if (activeConnection != null) {
            activeConnection.setListener(null);
            activeConnection.closeQuietly();
            activeConnection = null;
        }
    }

    private void setBusy(boolean busy, String status) {
        loginButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        setStatus(status);
    }

    private void setStatus(String text) {
        statusLabel.setText(text == null || text.isEmpty() ? " " : text);
    }

    private int parsePort(String text) {
        try {
            int p = Integer.parseInt(text);
            return (p >= 1 && p <= 65535) ? p : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
