# Bahan Laporan Project Akhir – ChatNet

Dokumen ini berisi ringkasan teknis nyata dari source code untuk membantu penyusunan Laporan Word & PDF sesuai [docs/09-REPORT-OUTLINE.md](../docs/09-REPORT-OUTLINE.md).

## 1. Struktur Kode Nyata
```text
ChatNet/
├── pom.xml
├── config.properties
├── database/schema.sql
├── src/main/java/id/ac/unp/chatnet/
│   ├── common/
│   │   ├── Config.java
│   │   ├── Protocol.java
│   │   ├── Validator.java
│   │   └── model/ (UserInfo.java, ChatMessage.java, FileInfo.java)
│   ├── server/
│   │   ├── ServerMain.java
│   │   ├── ChatServer.java
│   │   ├── ClientHandler.java
│   │   ├── ClientRegistry.java
│   │   ├── db/ (Database.java, UserDao.java, MessageDao.java, FileDao.java, LogDao.java)
│   │   ├── log/ActivityLogger.java
│   │   ├── service/ (AuthService.java, ChatService.java, FileService.java)
│   │   └── ui/DashboardFrame.java
│   └── client/
│       ├── ClientMain.java
│       ├── net/ServerConnection.java
│       └── ui/ (LoginFrame.java, RegisterFrame.java, MainFrame.java)
└── src/test/java/id/ac/unp/chatnet/
    ├── common/ (ProtocolTest.java, ValidatorTest.java)
    └── server/ (ChatServerTest.java, AuthIntegrationTest.java, FullSystemIntegrationTest.java, db/DaoTest.java)
```

## 2. Cuplikan Kode Kunci

### a. `ServerSocket.accept()` dan Thread Pool (`ChatServer.java`)
```java
this.serverSocket = new ServerSocket(port);
this.running = true;
while (running) {
    Socket clientSocket = serverSocket.accept();
    ClientHandler handler = createHandler(clientSocket);
    executor.submit(handler);
}
```

### b. Penanganan Satu Client per Thread (`ClientHandler.java`)
```java
String line;
while (!closed && (line = readLine(in, Protocol.MAX_LINE_LENGTH)) != null) {
    if (line.isBlank()) {
        continue;
    }
    handleLine(line);
}
```
Penulisan ke socket disinkronkan dengan `synchronized (writeLock)` agar push dari thread lain tidak saling bertabrakan.

### c. Validator Tunggal (`Validator.java`)
Digunakan oleh sisi client (`LoginFrame`, `RegisterFrame`, `MainFrame`) untuk umpan balik cepat dan sisi server (`AuthService`, `ChatService`, `FileService`) sebagai validasi otoritatif:
- `validateUsername`: 4–20 karakter (`[a-zA-Z0-9_]+`)
- `validateDisplayName`: 1–40 karakter tanpa karakter kontrol
- `validatePassword`: 6–64 karakter
- `validateMessage`: tidak kosong, maksimal 1000 karakter
- `validateFile`: maksimal 5 MB (`5242880` byte), ekstensi `png, jpg, jpeg, gif, pdf, txt, docx, zip`, sanitasi path (`sanitizeFileName`).

## 3. Alur Nyata Satu Pesan (Real-Time)
1. Pengguna mengetik pesan di `MainFrame` lalu menekan **Kirim**.
2. `MainFrame` memanggil `Validator.validateMessage(text)`. Jika lolos, `ServerConnection.sendLine` mengirim baris `MSG_SEND|<base64(toUsername)>|<base64(text)>\n` melalui socket TCP.
3. Thread `ClientHandler` di server menerima baris, melakukan `Protocol.decode(line)`, dan memanggil `ChatService.sendMessage(...)`.
4. `ChatService` memvalidasi ulang pesan, menyimpan baris ke tabel `messages` melalui `MessageDao.insert(...)` (`PreparedStatement`), dan mencatat log ke `logs/server.log` + `activity_logs` via `ActivityLogger`.
5. `ChatService` menyusun frame push `MSG|id|from|to|type|text|time|fileId|editedAt|fileName|fileSize` dan memanggil `ClientRegistry.broadcastLine(...)` (untuk ruang umum) atau `ClientRegistry.sendToUser(...)` (untuk pesan pribadi).
6. Thread pembaca `ServerConnection` di masing-masing client menerima frame `MSG` dan memanggil `SwingUtilities.invokeLater(() -> listener.onFrame(frame))` untuk menampilkan pesan di `MainFrame` tanpa memblokir EDT.

## 4. Daftar Screenshot yang Perlu Diambil
1. **Server + Dashboard Monitoring**: jendela `DashboardFrame` saat server *listening* dan menampilkan beberapa client aktif, statistik, dan log langsung.
2. **Register Akun**: `RegisterFrame` (termasuk contoh pesan validasi gagal dan registrasi berhasil).
3. **Login & Tolak Login Ganda**: `LoginFrame` berhasil masuk dan pesan error saat akun yang sama login dari jendela lain.
4. **Chat Multi-Client (3 Client)**: minimal 3 jendela `MainFrame` saling mengirim pesan umum dan pesan pribadi secara real-time.
5. **CRUD Pesan & Profil**: bukti pesan diubah (`(diedit)`), pesan dihapus hilang real-time, serta dialog Ubah Profil.
6. **Transfer File & Pratinjau Gambar**: pengiriman file/gambar, notifikasi di penerima, dan dialog pratinjau gambar (`showImagePreviewDialog`).
7. **File Log**: isi `logs/server.log` yang mencatat aktivitas (`SERVER_START`, `CONNECT`, `REGISTER`, `LOGIN_OK`, `MSG_SEND`, `FILE_UPLOAD`, `DISCONNECT`).
8. **Isi Database**: tampilan tabel `users`, `messages`, `files`, `client_sessions`, dan `activity_logs` di **DB Browser for SQLite**.

## 5. Perbedaan / Penyesuaian Kode vs Dokumen Awal
1. **Frame `MSG`**: selain 7 field dasar (`id, from, to, type, text, time, fileId`), server menyertakan 3 field opsional di akhir (`editedAt, fileName, fileSize`) agar riwayat pesan yang sudah diedit dan nama/ukuran file langsung tampil di client.
2. **Response `OK|USERS` dan `OK|SEARCH`**: dikembalikan dalam satu frame `OK` (`OK|USERS|u1|d1|...` dan `OK|SEARCH|id|from|to|text|time|...`) agar tidak tercampur dengan aliran push chat real-time.
3. **Pengerjaan Kelompok**: dilakukan mandiri oleh 1 orang (Wira Fikri Ramadanu, 23343023); `README.md` telah disesuaikan.
