package id.ac.unp.chatnet.client.ui;

import id.ac.unp.chatnet.client.net.ServerConnection;
import id.ac.unp.chatnet.common.Protocol;
import id.ac.unp.chatnet.common.Validator;
import id.ac.unp.chatnet.common.model.ChatMessage;
import id.ac.unp.chatnet.common.model.UserInfo;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Jendela utama chat client: ruang umum, chat pribadi, riwayat, pencarian, edit/hapus pesan, dan ubah profil.
 */
public class MainFrame extends JFrame implements ServerConnection.ServerListener {
    private static final String PUBLIC_ROOM_LABEL = "# Ruang Umum";

    protected final ServerConnection connection;
    protected final UserInfo currentUser;
    private final String host;
    private final int port;

    private final DefaultListModel<String> roomListModel = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(roomListModel);
    private final Map<String, String> onlineDisplayNames = new LinkedHashMap<>();

    private final DefaultListModel<ChatMessage> messageListModel = new DefaultListModel<>();
    private final JList<ChatMessage> messageList = new JList<>(messageListModel);

    private final JLabel userLabel = new JLabel();
    private final JLabel roomHeaderLabel = new JLabel(PUBLIC_ROOM_LABEL);
    private final JTextField searchField = new JTextField(14);
    private final JTextField messageInput = new JTextField();
    private final JButton sendButton = new JButton("Kirim");
    protected final JButton fileButton = new JButton("Kirim File");
    private final JButton editButton = new JButton("Ubah");
    private final JButton deleteButton = new JButton("Hapus");
    protected final JButton downloadButton = new JButton("Unduh/Pratinjau");

    private String activeChatPartner = ""; // "" = Ruang Umum
    private volatile byte[] pendingUploadBytes;
    private volatile String pendingUploadName;

    public MainFrame(ServerConnection connection, UserInfo currentUser, String host, int port) {
        this.connection = connection;
        this.currentUser = currentUser;
        this.host = host;
        this.port = port;

        updateWindowTitle();
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(880, 560));

        initLayout();
        initActions();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                logoutAndExit();
            }
        });
        setLocationRelativeTo(null);

        // Muat riwayat ruang umum saat masuk
        requestHistory("");
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top Bar
        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        userLabel.setFont(userLabel.getFont().deriveFont(Font.BOLD, 13f));
        updateUserLabel();

        JPanel topActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton searchBtn = new JButton("Cari");
        JButton profileBtn = new JButton("Profil");
        JButton logoutBtn = new JButton("Keluar");

        searchBtn.addActionListener(e -> performSearch());
        searchField.addActionListener(e -> performSearch());
        profileBtn.addActionListener(e -> openProfileDialog());
        logoutBtn.addActionListener(e -> logoutAndExit());

        topActions.add(new JLabel("Cari:"));
        topActions.add(searchField);
        topActions.add(searchBtn);
        topActions.add(profileBtn);
        topActions.add(logoutBtn);

        topBar.add(userLabel, BorderLayout.WEST);
        topBar.add(topActions, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        // Left Sidebar: Ruang Umum + Pengguna Online
        roomListModel.addElement(PUBLIC_ROOM_LABEL);
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setSelectedIndex(0);

        JPanel leftPanel = new JPanel(new BorderLayout(4, 4));
        leftPanel.setPreferredSize(new Dimension(220, 0));
        leftPanel.add(new JLabel("Ruang & Pengguna Online"), BorderLayout.NORTH);
        leftPanel.add(new JScrollPane(roomList), BorderLayout.CENTER);
        root.add(leftPanel, BorderLayout.WEST);

        // Center Panel: Header + Daftar Pesan + Toolbar CRUD + Input
        JPanel centerPanel = new JPanel(new BorderLayout(6, 6));

        JPanel chatHeader = new JPanel(new BorderLayout());
        roomHeaderLabel.setFont(roomHeaderLabel.getFont().deriveFont(Font.BOLD, 14f));
        JPanel crudButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        editButton.setEnabled(false);
        deleteButton.setEnabled(false);
        downloadButton.setEnabled(false);
        crudButtons.add(editButton);
        crudButtons.add(deleteButton);
        crudButtons.add(downloadButton);
        chatHeader.add(roomHeaderLabel, BorderLayout.WEST);
        chatHeader.add(crudButtons, BorderLayout.EAST);
        centerPanel.add(chatHeader, BorderLayout.NORTH);

        messageList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        messageList.setCellRenderer(new MessageCellRenderer());
        centerPanel.add(new JScrollPane(messageList), BorderLayout.CENTER);

        JPanel inputBar = new JPanel(new BorderLayout(6, 0));
        JPanel inputButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        inputButtons.add(fileButton);
        inputButtons.add(sendButton);
        inputBar.add(messageInput, BorderLayout.CENTER);
        inputBar.add(inputButtons, BorderLayout.EAST);
        centerPanel.add(inputBar, BorderLayout.SOUTH);

        root.add(centerPanel, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void initActions() {
        roomList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            String selected = roomList.getSelectedValue();
            if (selected == null) {
                return;
            }
            String target = selected.equals(PUBLIC_ROOM_LABEL) ? "" : extractUsername(selected);
            if (!target.equals(activeChatPartner)) {
                activeChatPartner = target;
                roomHeaderLabel.setText(target.isEmpty() ? PUBLIC_ROOM_LABEL : "Chat Pribadi: @" + target);
                messageListModel.clear();
                requestHistory(target);
            }
        });

        messageList.addListSelectionListener(e -> updateSelectionButtons());

        JPopupMenu popup = new JPopupMenu();
        JMenuItem editItem = new JMenuItem("Ubah Pesan");
        JMenuItem deleteItem = new JMenuItem("Hapus Pesan");
        editItem.addActionListener(e -> editSelectedMessage());
        deleteItem.addActionListener(e -> deleteSelectedMessage());
        popup.add(editItem);
        popup.add(deleteItem);
        messageList.setComponentPopupMenu(popup);

        sendButton.addActionListener(e -> sendMessage());
        messageInput.addActionListener(e -> sendMessage());
        editButton.addActionListener(e -> editSelectedMessage());
        deleteButton.addActionListener(e -> deleteSelectedMessage());
        fileButton.addActionListener(e -> onSendFileAction());
        downloadButton.addActionListener(e -> onDownloadFileAction(messageList.getSelectedValue()));
    }

    protected void onSendFileAction() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Pilih File atau Gambar (Maks 5 MB)");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        String err = Validator.validateFile(file.getName(), file.length());
        if (err != null) {
            JOptionPane.showMessageDialog(this, err, "Validasi File", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            this.pendingUploadBytes = bytes;
            this.pendingUploadName = Validator.sanitizeFileName(file.getName());
            fileButton.setEnabled(false);
            connection.sendLine(Protocol.encode(
                    Protocol.CMD_FILE_SEND,
                    activeChatPartner,
                    this.pendingUploadName,
                    String.valueOf(bytes.length)
            ));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Gagal membaca file: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    protected void onDownloadFileAction(ChatMessage selected) {
        if (selected == null || selected.getFileId() == null) {
            return;
        }
        connection.sendLine(Protocol.encode(Protocol.CMD_FILE_GET, String.valueOf(selected.getFileId())));
    }

    private void updateSelectionButtons() {
        ChatMessage selected = messageList.getSelectedValue();
        boolean isOwnText = selected != null
                && currentUser.getUsername().equalsIgnoreCase(selected.getSenderUsername())
                && ChatMessage.TYPE_TEXT.equals(selected.getMsgType());
        boolean hasFile = selected != null && selected.getFileId() != null;
        editButton.setEnabled(isOwnText);
        deleteButton.setEnabled(selected != null
                && currentUser.getUsername().equalsIgnoreCase(selected.getSenderUsername()));
        downloadButton.setEnabled(hasFile);
    }

    private void sendMessage() {
        String text = messageInput.getText();
        String err = Validator.validateMessage(text);
        if (err != null) {
            JOptionPane.showMessageDialog(this, err, "Validasi Pesan", JOptionPane.WARNING_MESSAGE);
            return;
        }
        connection.sendLine(Protocol.encode(Protocol.CMD_MSG_SEND, activeChatPartner, text));
        messageInput.setText("");
        messageInput.requestFocusInWindow();
    }

    private void editSelectedMessage() {
        ChatMessage selected = messageList.getSelectedValue();
        if (selected == null || !currentUser.getUsername().equalsIgnoreCase(selected.getSenderUsername())) {
            return;
        }
        String newText = JOptionPane.showInputDialog(this, "Ubah isi pesan:", selected.getContent());
        if (newText == null) {
            return;
        }
        String err = Validator.validateMessage(newText);
        if (err != null) {
            JOptionPane.showMessageDialog(this, err, "Validasi Pesan", JOptionPane.WARNING_MESSAGE);
            return;
        }
        connection.sendLine(Protocol.encode(Protocol.CMD_MSG_EDIT, String.valueOf(selected.getId()), newText));
    }

    private void deleteSelectedMessage() {
        ChatMessage selected = messageList.getSelectedValue();
        if (selected == null || !currentUser.getUsername().equalsIgnoreCase(selected.getSenderUsername())) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Hapus pesan ini untuk semua pengguna?",
                "Konfirmasi Hapus",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm == JOptionPane.YES_OPTION) {
            connection.sendLine(Protocol.encode(Protocol.CMD_MSG_DELETE, String.valueOf(selected.getId())));
        }
    }

    private void requestHistory(String withUsername) {
        connection.sendLine(Protocol.encode(Protocol.CMD_HISTORY, withUsername, "50", ""));
    }

    private void performSearch() {
        String keyword = searchField.getText().trim();
        if (keyword.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Masukkan kata kunci pencarian.", "Pencarian", JOptionPane.WARNING_MESSAGE);
            return;
        }
        connection.sendLine(Protocol.encode(Protocol.CMD_SEARCH, keyword));
    }

    private void openProfileDialog() {
        JDialog dialog = new JDialog(this, "Ubah Profil", true);
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField displayField = new JTextField(currentUser.getDisplayName(), 18);
        JPasswordField oldPassField = new JPasswordField(18);
        JPasswordField newPassField = new JPasswordField(18);

        gbc.gridx = 0; gbc.gridy = 0; panel.add(new JLabel("Nama Tampilan"), gbc);
        gbc.gridx = 1; panel.add(displayField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Password Lama (opsional)"), gbc);
        gbc.gridx = 1; panel.add(oldPassField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Password Baru (opsional)"), gbc);
        gbc.gridx = 1; panel.add(newPassField, gbc);

        JButton saveBtn = new JButton("Simpan");
        JButton cancelBtn = new JButton("Batal");
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(saveBtn);
        btns.add(cancelBtn);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(btns, gbc);

        saveBtn.addActionListener(e -> {
            String newDisplay = displayField.getText().trim();
            String oldPass = new String(oldPassField.getPassword());
            String newPass = new String(newPassField.getPassword());
            String err = Validator.validateDisplayName(newDisplay);
            if (err != null) {
                JOptionPane.showMessageDialog(dialog, err, "Validasi", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!newPass.isEmpty()) {
                err = Validator.validatePassword(newPass);
                if (err != null) {
                    JOptionPane.showMessageDialog(dialog, err, "Validasi", JOptionPane.WARNING_MESSAGE);
                    return;
                }
            }
            connection.sendLine(Protocol.encode(Protocol.CMD_PROFILE_UPDATE, newDisplay, oldPass, newPass));
            dialog.dispose();
        });
        cancelBtn.addActionListener(e -> dialog.dispose());

        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    @Override
    public void onFrame(Protocol.Frame frame) {
        switch (frame.command()) {
            case Protocol.CMD_OK -> handleOkFrame(frame);
            case Protocol.CMD_READY -> sendPendingFileBytes();
            case Protocol.CMD_ERROR -> {
                pendingUploadBytes = null;
                pendingUploadName = null;
                fileButton.setEnabled(true);
                String msg = frame.field(2);
                JOptionPane.showMessageDialog(this, msg, "Error (" + frame.field(0) + ")", JOptionPane.ERROR_MESSAGE);
            }
            case Protocol.CMD_USER_ONLINE -> {
                String uname = frame.field(0);
                String dname = frame.field(1);
                onlineDisplayNames.put(uname, dname);
                if (uname.equalsIgnoreCase(currentUser.getUsername())) {
                    currentUser.setDisplayName(dname);
                    updateUserLabel();
                    updateWindowTitle();
                }
                refreshRoomList();
            }
            case Protocol.CMD_USER_OFFLINE -> {
                onlineDisplayNames.remove(frame.field(0));
                refreshRoomList();
            }
            case Protocol.CMD_MSG -> handleIncomingMessage(frame);
            case Protocol.CMD_MSG_EDITED -> handleEditedMessage(frame);
            case Protocol.CMD_MSG_DELETED -> handleDeletedMessage(frame);
            case Protocol.CMD_SERVER_NOTICE ->
                    JOptionPane.showMessageDialog(this, frame.field(0), "Pemberitahuan Server", JOptionPane.INFORMATION_MESSAGE);
            default -> {
            }
        }
    }

    private void handleOkFrame(Protocol.Frame frame) {
        String req = frame.field(0);
        if (Protocol.CMD_USERS.equals(req)) {
            onlineDisplayNames.clear();
            for (int i = 1; i + 1 < frame.fieldCount(); i += 2) {
                onlineDisplayNames.put(frame.field(i), frame.field(i + 1));
            }
            refreshRoomList();
        } else if (Protocol.CMD_PROFILE_UPDATE.equals(req)) {
            currentUser.setDisplayName(frame.field(1));
            updateUserLabel();
            updateWindowTitle();
            JOptionPane.showMessageDialog(this, "Profil berhasil diperbarui.", "Profil", JOptionPane.INFORMATION_MESSAGE);
        } else if (Protocol.CMD_SEARCH.equals(req)) {
            showSearchResults(frame);
        } else if (Protocol.CMD_FILE_SEND.equals(req)) {
            fileButton.setEnabled(true);
        }
    }

    private void sendPendingFileBytes() {
        byte[] bytes = this.pendingUploadBytes;
        this.pendingUploadBytes = null;
        this.pendingUploadName = null;
        if (bytes == null) {
            fileButton.setEnabled(true);
            return;
        }
        Thread uploadThread = new Thread(() -> {
            try {
                connection.sendRawBytes(bytes);
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    fileButton.setEnabled(true);
                    JOptionPane.showMessageDialog(this, "Gagal mengirim file: " + e.getMessage(),
                            "Error Upload", JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "chatnet-file-upload");
        uploadThread.setDaemon(true);
        uploadThread.start();
    }

    @Override
    public void onFileData(long fileId, String fileName, byte[] data) {
        if (Validator.isImageFile(fileName)) {
            showImagePreviewDialog(fileName, data);
        } else {
            saveFileDialog(fileName, data);
        }
    }

    private void showImagePreviewDialog(String fileName, byte[] data) {
        ImageIcon rawIcon = new ImageIcon(data);
        int w = rawIcon.getIconWidth();
        int h = rawIcon.getIconHeight();
        ImageIcon displayIcon = rawIcon;
        if (w > 540 || h > 420) {
            double scale = Math.min(540.0 / w, 420.0 / h);
            Image scaled = rawIcon.getImage().getScaledInstance(
                    (int) Math.max(1, w * scale), (int) Math.max(1, h * scale), Image.SCALE_SMOOTH);
            displayIcon = new ImageIcon(scaled);
        }

        JDialog dialog = new JDialog(this, "Pratinjau Gambar: " + fileName, true);
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JScrollPane(new JLabel(displayIcon)), BorderLayout.CENTER);

        JButton saveBtn = new JButton("Simpan ke Disk...");
        JButton closeBtn = new JButton("Tutup");
        saveBtn.addActionListener(e -> saveFileDialog(fileName, data));
        closeBtn.addActionListener(e -> dialog.dispose());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(saveBtn);
        btns.add(closeBtn);
        panel.add(btns, BorderLayout.SOUTH);

        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void saveFileDialog(String fileName, byte[] data) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Simpan File");
        chooser.setSelectedFile(new File(Validator.sanitizeFileName(fileName)));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Files.write(chooser.getSelectedFile().toPath(), data);
                JOptionPane.showMessageDialog(this,
                        "File berhasil disimpan ke:\n" + chooser.getSelectedFile().getAbsolutePath(),
                        "Unduh Selesai", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, "Gagal menyimpan file: " + e.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleIncomingMessage(Protocol.Frame frame) {
        ChatMessage msg = new ChatMessage();
        msg.setId(parseLong(frame.field(0), 0));
        msg.setSenderUsername(frame.field(1));
        String toUser = frame.field(2);
        msg.setReceiverUsername(toUser.isEmpty() ? null : toUser);
        msg.setMsgType(frame.field(3));
        msg.setContent(frame.field(4));
        msg.setCreatedAt(frame.field(5));
        String fId = frame.field(6);
        if (!fId.isEmpty()) {
            msg.setFileId(parseLong(fId, 0));
        }
        String editedAt = frame.field(7);
        if (!editedAt.isEmpty()) {
            msg.setEditedAt(editedAt);
        }
        String fName = frame.field(8);
        if (!fName.isEmpty()) {
            msg.setFileName(fName);
        }
        String fSize = frame.field(9);
        if (!fSize.isEmpty()) {
            msg.setFileSize(parseLong(fSize, 0));
        }

        if (belongsToActiveRoom(msg)) {
            messageListModel.addElement(msg);
            int last = messageListModel.size() - 1;
            if (last >= 0) {
                messageList.ensureIndexIsVisible(last);
            }
        }
    }

    private boolean belongsToActiveRoom(ChatMessage msg) {
        if (activeChatPartner.isEmpty()) {
            return msg.getReceiverUsername() == null || msg.getReceiverUsername().isEmpty();
        }
        if (msg.getReceiverUsername() == null || msg.getReceiverUsername().isEmpty()) {
            return false;
        }
        String me = currentUser.getUsername();
        String sender = msg.getSenderUsername();
        String receiver = msg.getReceiverUsername();
        return (sender.equalsIgnoreCase(me) && receiver.equalsIgnoreCase(activeChatPartner))
                || (sender.equalsIgnoreCase(activeChatPartner) && receiver.equalsIgnoreCase(me));
    }

    private void handleEditedMessage(Protocol.Frame frame) {
        long msgId = parseLong(frame.field(0), -1);
        String newText = frame.field(1);
        String editedAt = frame.field(2);
        for (int i = 0; i < messageListModel.size(); i++) {
            ChatMessage m = messageListModel.get(i);
            if (m.getId() == msgId) {
                m.setContent(newText);
                m.setEditedAt(editedAt);
                messageListModel.set(i, m);
                break;
            }
        }
    }

    private void handleDeletedMessage(Protocol.Frame frame) {
        long msgId = parseLong(frame.field(0), -1);
        for (int i = messageListModel.size() - 1; i >= 0; i--) {
            if (messageListModel.get(i).getId() == msgId) {
                messageListModel.remove(i);
                break;
            }
        }
        updateSelectionButtons();
    }

    private void showSearchResults(Protocol.Frame frame) {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (int i = 1; i + 4 < frame.fieldCount(); i += 5) {
            count++;
            String id = frame.field(i);
            String from = frame.field(i + 1);
            String to = frame.field(i + 2);
            String text = frame.field(i + 3);
            String time = frame.field(i + 4);
            String scope = to.isEmpty() ? "Umum" : "Pribadi -> " + to;
            sb.append(String.format("[%s] #%s %s (%s): %s%n", time, id, from, scope, text));
        }
        if (count == 0) {
            JOptionPane.showMessageDialog(this, "Tidak ada pesan yang cocok.", "Hasil Pencarian", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTextArea area = new JTextArea(sb.toString(), 14, 52);
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(area),
                "Hasil Pencarian (" + count + ")", JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshRoomList() {
        String selectedBefore = roomList.getSelectedValue();
        roomListModel.clear();
        roomListModel.addElement(PUBLIC_ROOM_LABEL);
        for (Map.Entry<String, String> entry : onlineDisplayNames.entrySet()) {
            if (!entry.getKey().equalsIgnoreCase(currentUser.getUsername())) {
                roomListModel.addElement(entry.getValue() + " (@" + entry.getKey() + ")");
            }
        }
        if (selectedBefore != null && roomListModel.contains(selectedBefore)) {
            roomList.setSelectedValue(selectedBefore, true);
        } else {
            roomList.setSelectedIndex(0);
        }
    }

    private void updateUserLabel() {
        userLabel.setText("Masuk sebagai: " + currentUser.getDisplayName() + " (@" + currentUser.getUsername() + ")");
    }

    private void updateWindowTitle() {
        setTitle("ChatNet - " + currentUser.getDisplayName() + " (@" + currentUser.getUsername() + ")");
    }

    private String extractUsername(String entry) {
        int start = entry.lastIndexOf("(@");
        int end = entry.lastIndexOf(')');
        if (start >= 0 && end > start + 2) {
            return entry.substring(start + 2, end);
        }
        return "";
    }

    private static long parseLong(String s, long fallback) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return fallback;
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

    protected void logoutAndExit() {
        connection.sendLine(Protocol.encode(Protocol.CMD_LOGOUT));
        connection.setListener(null);
        connection.closeQuietly();
        dispose();
        new LoginFrame(host, port, currentUser.getUsername()).setVisible(true);
    }

    private class MessageCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof ChatMessage m) {
                String time = m.getCreatedAt() != null && m.getCreatedAt().length() >= 16
                        ? m.getCreatedAt().substring(11, 16)
                        : "";
                String editedTag = (m.getEditedAt() != null && !m.getEditedAt().isEmpty()) ? " (diedit)" : "";
                String body = m.getContent() == null ? "" : m.getContent();
                if (!ChatMessage.TYPE_TEXT.equals(m.getMsgType()) && m.getFileName() != null) {
                    body = "[" + m.getMsgType() + "] " + m.getFileName()
                            + (m.getFileSize() != null ? " (" + formatSize(m.getFileSize()) + ")" : "");
                }
                setText(String.format("[%s] %s: %s%s", time, m.getSenderUsername(), body, editedTag));
                if (!isSelected && currentUser.getUsername().equalsIgnoreCase(m.getSenderUsername())) {
                    setForeground(new Color(20, 85, 160));
                }
            }
            return this;
        }

        private String formatSize(long bytes) {
            if (bytes < 1024) {
                return bytes + " B";
            }
            if (bytes < 1024 * 1024) {
                return String.format("%.1f KB", bytes / 1024.0);
            }
            return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        }
    }
}
