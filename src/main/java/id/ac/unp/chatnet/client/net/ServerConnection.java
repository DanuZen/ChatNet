package id.ac.unp.chatnet.client.net;

import id.ac.unp.chatnet.common.Protocol;

import javax.swing.SwingUtilities;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Koneksi socket TCP client ke server beserta thread pembaca dan listener.
 * Seluruh callback listener dikirim ke Swing EDT lewat SwingUtilities.invokeLater.
 */
public class ServerConnection implements AutoCloseable {
    private static final int CONNECT_TIMEOUT_MS = 5000;

    public interface ServerListener {
        void onFrame(Protocol.Frame frame);

        default void onFileData(long fileId, String fileName, byte[] data) {
        }

        void onDisconnected(String reason);
    }

    private final Socket socket;
    private final BufferedInputStream in;
    private final BufferedOutputStream out;
    private final Object writeLock = new Object();

    private volatile ServerListener listener;
    private volatile boolean closed;

    private ServerConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new BufferedInputStream(socket.getInputStream());
        this.out = new BufferedOutputStream(socket.getOutputStream());
    }

    public static ServerConnection connect(String host, int port, ServerListener listener) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        ServerConnection conn = new ServerConnection(socket);
        conn.setListener(listener);
        conn.startReaderThread();
        return conn;
    }

    public void setListener(ServerListener listener) {
        this.listener = listener;
    }

    private void startReaderThread() {
        Thread reader = new Thread(this::readLoop, "chatnet-client-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void readLoop() {
        String disconnectReason = "Koneksi ke server ditutup.";
        try {
            String line;
            while (!closed && (line = readLine(in, Protocol.MAX_LINE_LENGTH)) != null) {
                if (line.isBlank()) {
                    continue;
                }
                Protocol.Frame frame;
                try {
                    frame = Protocol.decode(line);
                } catch (IllegalArgumentException e) {
                    continue;
                }

                if (Protocol.CMD_FILE_DATA.equals(frame.command())) {
                    long fileId = parseLong(frame.field(0));
                    String fileName = frame.field(1);
                    long size = parseLong(frame.field(2));
                    if (size > 0 && size <= Integer.MAX_VALUE) {
                        byte[] data = in.readNBytes((int) size);
                        if (data.length != size) {
                            throw new IOException("Data file tidak lengkap.");
                        }
                        notifyFileData(fileId, fileName, data);
                    }
                    continue;
                }

                notifyFrame(frame);
            }
        } catch (IOException e) {
            if (!closed) {
                disconnectReason = "Koneksi ke server terputus: " + e.getMessage();
            }
        } finally {
            boolean wasClosed = closed;
            closeQuietly();
            if (!wasClosed) {
                notifyDisconnected(disconnectReason);
            }
        }
    }

    public void sendLine(String line) {
        if (closed || line == null) {
            return;
        }
        synchronized (writeLock) {
            try {
                byte[] bytes = (line + "\n").getBytes(StandardCharsets.UTF_8);
                out.write(bytes);
                out.flush();
            } catch (IOException e) {
                closeQuietly();
                notifyDisconnected("Gagal mengirim data ke server: " + e.getMessage());
            }
        }
    }

    public void sendFilePayload(String headerLine, byte[] data) throws IOException {
        if (closed) {
            throw new IOException("Koneksi sudah ditutup.");
        }
        synchronized (writeLock) {
            out.write((headerLine + "\n").getBytes(StandardCharsets.UTF_8));
            out.write(data);
            out.flush();
        }
    }

    public boolean isClosed() {
        return closed || socket.isClosed();
    }

    private void notifyFrame(Protocol.Frame frame) {
        ServerListener l = this.listener;
        if (l != null) {
            SwingUtilities.invokeLater(() -> l.onFrame(frame));
        }
    }

    private void notifyFileData(long fileId, String fileName, byte[] data) {
        ServerListener l = this.listener;
        if (l != null) {
            SwingUtilities.invokeLater(() -> l.onFileData(fileId, fileName, data));
        }
    }

    private void notifyDisconnected(String reason) {
        ServerListener l = this.listener;
        if (l != null) {
            SwingUtilities.invokeLater(() -> l.onDisconnected(reason));
        }
    }

    public void closeQuietly() {
        closed = true;
        try {
            if (!socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    @Override
    public void close() {
        closeQuietly();
    }

    private static String readLine(InputStream in, int maxLength) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                buffer.write(b);
                if (buffer.size() > maxLength) {
                    throw new IOException("Baris protokol terlalu panjang.");
                }
            }
        }
        if (b == -1 && buffer.size() == 0) {
            return null;
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
