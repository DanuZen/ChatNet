# Alur Sistem dan Alur Kerja (Flowchart)

## 1. Use Case
```mermaid
flowchart LR
    U([Pengguna])
    A([Admin Server])
    subgraph ChatNet
        UC1(Register)
        UC2(Login)
        UC3(Kirim pesan umum)
        UC4(Kirim pesan pribadi)
        UC5(Lihat riwayat)
        UC6(Ubah / hapus pesan)
        UC7(Kirim / unduh file)
        UC8(Ubah profil)
        UC9(Pantau dashboard)
        UC10(Lihat log)
    end
    U --> UC1 & UC2 & UC3 & UC4 & UC5 & UC6 & UC7 & UC8
    A --> UC9 & UC10
```

## 2. Flowchart Login/Register
```mermaid
flowchart TD
    S([Mulai]) --> C[Client tampil form] --> V1{Validasi client lolos?}
    V1 -->|Tidak| E1[Tampilkan pesan error] --> C
    V1 -->|Ya| SND[Kirim LOGIN/REGISTER ke server via TCP] --> V2{Validasi server lolos?}
    V2 -->|Tidak| ERR[Server balas ERROR + catat log] --> E1
    V2 -->|Ya| DB[(Cek / simpan di database)] --> OK{Berhasil?}
    OK -->|Tidak| ERR
    OK -->|Ya| RES[Server balas OK + daftar online + riwayat] --> MAIN([Masuk ke jendela chat])
```

## 3. Flowchart Kirim Pesan (Real-time)
```mermaid
flowchart TD
    A([Pengguna menulis pesan]) --> B{Valid? tidak kosong, maks 1000 karakter}
    B -->|Tidak| X[Peringatan di client]
    B -->|Ya| C[Client kirim MSG_SEND ke server]
    C --> D[ClientHandler menerima di thread-nya]
    D --> E[(Simpan ke tabel messages)]
    E --> F{Pesan umum atau pribadi?}
    F -->|Umum| G[Server push ke semua client online]
    F -->|Pribadi| H[Server push ke penerima dan pengirim]
    G --> I[Client menampilkan pesan lewat invokeLater]
    H --> I
    E --> L[(Catat activity_logs + server.log)]
```

## 4. Sequence Transfer File
```mermaid
sequenceDiagram
    participant A as Client Pengirim
    participant S as Server (ClientHandler)
    participant D as DB + folder storage
    participant B as Client Penerima
    A->>S: FILE_SEND|tujuan|nama|ukuran
    S->>S: validasi ukuran dan tipe
    S-->>A: READY
    A->>S: bytes file (sebanyak ukuran)
    S->>D: simpan file + baris files + messages
    S-->>A: OK|FILE_SEND|fileId
    S->>B: FILE_NOTIFY|fileId|nama|ukuran|pengirim
    B->>S: FILE_GET|fileId
    S->>B: FILE_DATA|fileId|nama|ukuran lalu bytes
```

## 5. Model Thread Server
```mermaid
flowchart LR
    M[Main thread: ServerSocket.accept] -->|socket baru| P[ExecutorService]
    P --> H1[ClientHandler 1]
    P --> H2[ClientHandler 2]
    P --> H3[ClientHandler n]
    H1 & H2 & H3 --> R[(ClientRegistry: ConcurrentHashMap)]
    H1 & H2 & H3 --> DAO[DAO / SQLite]
    R --> DASH[Dashboard Swing: refresh berkala]
```

## 6. Alur Kerja Tim (2 orang)
- Anggota A: server, database, dashboard. Anggota B: client Swing, validasi UI, laporan.
- Protokol (`docs/07-PROTOCOL.md`) disepakati lebih dulu agar client dan server dikerjakan paralel.
- Branch per fitur: `feat/auth`, `feat/chat`, `feat/file`, `feat/dashboard`; merge lewat PR, saling review.
- Pesan commit: `feat:`, `fix:`, `docs:`, `refactor:`.
