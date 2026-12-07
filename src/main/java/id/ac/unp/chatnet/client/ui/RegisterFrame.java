package id.ac.unp.chatnet.client.ui;

import id.ac.unp.chatnet.client.net.ServerConnection;
import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;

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
 * Jendela registrasi akun baru client ChatNet dengan validasi client-side.
 */
public class RegisterFrame extends JFrame implements ServerConnection.ServerListener {
    private final JTextField hostField = new JTextField(18);
    private final JTextField portField = new JTextField(6);
    private final JTextField usernameField = new JTextField(18);
    private final JTextField displayNameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JPasswordField confirmField = new JPasswordField(18);
    private final JButton registerButton = new JButton("Daftar");
    private final JButton backButton = new JButton("Kembali ke Login");
    private final JLabel statusLabel = new JLabel(" ");

    private ServerConnection activeConnection;

    public RegisterFrame(String host, int port) {
        setTitle("ChatNet - Daftar Akun");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        hostField.setText(host == null || host.isEmpty() ? "127.0.0.1" : host);
        portField.setText(String.valueOf(port));

        initLayout();
        initActions();
        pack();
        setLocationRelativeTo(null);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JLabel title = new JLabel("Buat Akun ChatNet");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gbc, 0, "Server IP/Host", hostField);
        addRow(form, gbc, 1, "Port", portField);
        addRow(form, gbc, 2, "Username (4-20)", usernameField);
        addRow(form, gbc, 3, "Nama Tampilan", displayNameField);
        addRow(form, gbc, 4, "Password (6-64)", passwordField);
        addRow(form, gbc, 5, "Konfirmasi Password", confirmField);

        root.add(form, BorderLayout.CENTER);

        statusLabel.setForeground(new Color(180, 40, 40));

        JPanel buttons = new JPanel(new GridBagLayout());
        GridBagConstraints bgbc = new GridBagConstraints();
        bgbc.insets = new Insets(4, 4, 4, 4);
        bgbc.fill = GridBagConstraints.HORIZONTAL;
        bgbc.weightx = 1.0;
        buttons.add(registerButton, bgbc);
        bgbc.gridx = 1;
        buttons.add(backButton, bgbc);

        JPanel footer = new JPanel(new BorderLayout(4, 6));
        footer.add(statusLabel, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(registerButton);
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
        registerButton.addActionListener(e -> attemptRegister());
        backButton.addActionListener(e -> returnToLogin(""));
    }

    private void attemptRegister() {
        String host = hostField.getText().trim();
        int port = parsePort(portField.getText().trim());
        String username = usernameField.getText().trim();
        String displayName = displayNameField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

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
        err = Validator.validateDisplayName(displayName);
        if (err != null) {
            setStatus(err);
            return;
        }
        err = Validator.validatePassword(password);
        if (err != null) {
            setStatus(err);
            return;
        }
        if (!password.equals(confirm)) {
            setStatus("Konfirmasi password tidak cocok.");
            return;
        }

        setBusy(true, "Mendaftarkan akun...");
        Thread worker = new Thread(() -> {
            try {
                ServerConnection conn = ServerConnection.connect(host, port, this);
                this.activeConnection = conn;
                conn.sendLine(Protocol.encode(Protocol.CMD_REGISTER, username, displayName, password));
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(false, "Gagal terhubung ke server: " + ex.getMessage());
                });
            }
        }, "chatnet-register-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @Override
    public void onFrame(Protocol.Frame frame) {
        if (Protocol.CMD_OK.equals(frame.command()) && Protocol.CMD_REGISTER.equals(frame.field(0))) {
            String username = frame.field(1);
            closeConnection();
            JOptionPane.showMessageDialog(this,
                    "Akun '" + username + "' berhasil dibuat. Silakan login.",
                    "Registrasi Berhasil", JOptionPane.INFORMATION_MESSAGE);
            returnToLogin(username);
            return;
        }
        if (Protocol.CMD_ERROR.equals(frame.command()) && Protocol.CMD_REGISTER.equals(frame.field(0))) {
            String message = frame.field(2);
            closeConnection();
            setBusy(false, message);
        }
    }

    @Override
    public void onDisconnected(String reason) {
        if (isDisplayable()) {
            setBusy(false, reason);
        }
    }

    private void returnToLogin(String prefillUsername) {
        closeConnection();
        int port = parsePort(portField.getText().trim());
        new LoginFrame(hostField.getText().trim(), port > 0 ? port : 5000, prefillUsername).setVisible(true);
        dispose();
    }

    private void closeConnection() {
        if (activeConnection != null) {
            activeConnection.setListener(null);
            activeConnection.closeQuietly();
            activeConnection = null;
        }
    }

    private void setBusy(boolean busy, String status) {
        registerButton.setEnabled(!busy);
        backButton.setEnabled(!busy);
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
