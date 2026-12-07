# Arsitektur Sistem

```mermaid
flowchart LR
    subgraph Clients
        C1[Client 1 Swing]
        C2[Client 2 Swing]
        C3[Client n Swing]
    end
    subgraph Server
        SS[ServerSocket :5000]
        TP[Thread pool + ClientHandler]
        SV[Service: Auth, Chat, File]
        DASH[Dashboard Swing]
    end
    DB[(SQLite chatnet.db)]
    FS[(Folder storage/)]
    LG[(logs/server.log)]
    C1 & C2 & C3 <-->|TCP| SS
    SS --> TP --> SV
    SV --> DB
    SV --> FS
    SV --> LG
    SV --> DASH
```

## Struktur Paket (Maven, satu project)
```
chatnet/
├── pom.xml
├── database/schema.sql
├── src/main/java/id/ac/unp/chatnet/
│   ├── common/                 # dipakai client dan server
│   │   ├── Protocol.java       # konstanta perintah, encode/decode baris
│   │   ├── Validator.java      # aturan validasi tunggal
│   │   └── model/              # UserInfo, ChatMessage, FileInfo
│   ├── server/
│   │   ├── ServerMain.java
│   │   ├── ChatServer.java     # ServerSocket + ExecutorService
│   │   ├── ClientHandler.java  # satu thread per client
│   │   ├── ClientRegistry.java # ConcurrentHashMap client online
│   │   ├── service/            # AuthService, ChatService, FileService
│   │   ├── db/                 # Database, UserDao, MessageDao, FileDao, LogDao
│   │   ├── log/                # ActivityLogger
│   │   └── ui/DashboardFrame.java
│   └── client/
│       ├── ClientMain.java
│       ├── net/ServerConnection.java  # socket, thread pembaca, listener
│       └── ui/                        # LoginFrame, RegisterFrame, MainFrame, panel
├── storage/   # file unggahan (di-.gitignore)
└── logs/      # server.log (di-.gitignore)
```
(Nama paket `id.ac.unp.chatnet` boleh diganti sesuai selera kelompok.)

## Prinsip
1. **Client tidak mengakses database.** Hanya `server` yang memakai SQLite.
2. **Validator tunggal** di `common`, dipanggil client (umpan balik cepat) dan server (otoritatif).
3. **Satu thread per client** (`ClientHandler`) dari `ExecutorService`; registry `ConcurrentHashMap`; penulisan ke satu socket disinkronkan.
4. **UI Swing tidak boleh diblok**: jaringan di thread terpisah, update UI lewat `SwingUtilities.invokeLater`.
5. **DAO** memakai `PreparedStatement` dan try-with-resources; SQLite: `journal_mode=WAL`, `busy_timeout`, `foreign_keys=ON`.
6. **Konfigurasi** host/port/folder di `config.properties`, bukan hard-code.
7. **Logging** ke file dan tabel `activity_logs`.

## Dependensi (Maven)
- `org.xerial:sqlite-jdbc` (server)
- `com.formdev:flatlaf` (opsional, tampilan)
- `org.junit.jupiter:junit-jupiter` (uji validator dan DAO dengan SQLite in-memory)
Cek versi terbaru di Maven Central saat inisiasi.
