# Naskah Video Demo YouTube – ChatNet

Acuan: [docs/10-DEMO-SCRIPT.md](../docs/10-DEMO-SCRIPT.md) · Format target: `1280x720` H.264 + AAC (`report/Demo_ChatNet_YouTube.mp4`).

| Adegan | Topik | Naskah Narasi |
|---|---|---|
| **1. Pembuka** | Identitas & Tema | Halo, saya Wira Fikri Ramadanu dengan NIM 23343023. Pada video ini saya mendemonstrasikan Project Akhir Praktikum Pemrograman Jaringan berjudul ChatNet, sebuah aplikasi sistem chat multi-client berbasis Java Swing, Socket TCP, dan database SQLite, dengan fitur tambahan transfer file atau gambar serta dashboard monitoring server. |
| **2. Arsitektur & Flowchart** | Desain Sistem | Secara arsitektur, banyak client Java Swing terhubung ke satu ServerSocket pada port 5000 melalui TCP. Setiap client ditangani oleh thread terpisah bernama ClientHandler menggunakan ExecutorService. Seluruh data pengguna, pesan, file, dan log aktivitas disimpan ke SQLite melalui server, sehingga client tidak pernah mengakses database secara langsung. |
| **3. Server & Dashboard** | Menjalankan Server | Pertama, kita jalankan ServerMain yang langsung membuka Dashboard Monitoring berbasis Swing. Di sini terlihat status server listening pada port 5000, panel statistik, tabel client terhubung, serta log aktivitas langsung yang juga ditulis ke file logs/server.log. |
| **4. Register & Login** | Autentikasi & Validasi | Selanjutnya pada sisi client, kita buka jendela Register dan Login. Sistem menerapkan Validator tunggal di paket common untuk memeriksa panjang username, display name, dan password baik di client maupun di server. Password di-hash menggunakan PBKDF2 dengan salt acak, dan server menolak login ganda pada akun yang sama dengan kode error ALREADY_LOGGED_IN. |
| **5. Multi-Client Real-Time** | Chat Umum & Pribadi | Sekarang kita jalankan tiga client sekaligus, yaitu Wira yang terhubung melalui IP LAN 192.168.40.108, serta Budi dan Citra. Ketika satu client mengirim pesan ke ruang umum, server meneruskannya secara real-time ke seluruh client online dan memperbarui daftar pengguna online secara otomatis. |
| **6. CRUD Pesan & Profil** | Read, Update, Delete | ChatNet mendukung operasi CRUD penuh melalui server. Riwayat pesan dimuat ulang dari SQLite saat login, pengguna dapat mengubah pesan sendiri sehingga muncul label diedit secara real-time di semua client, serta menghapus pesan miliknya dengan soft delete. Percobaan mengubah atau menghapus pesan milik pengguna lain akan ditolak dengan kode NOT_OWNER. |
| **7. Transfer File & Gambar** | Upload, Pratinjau, Validasi | Untuk fitur tambahan pertama, pengguna dapat mengirim file atau gambar hingga ukuran maksimal 5 megabyte. Server memvalidasi ekstensi dan ukuran file, menolak file berbahaya atau melebihi batas, menyimpan berkas di folder storage, dan penerima dapat langsung melihat pratinjau gambar maupun mengunduhnya ke komputer. |
| **8. Dashboard, Log, & Database** | Monitoring & Persistensi | Pada Dashboard Monitoring, admin dapat memantau alamat IP, hostname, username, waktu koneksi, status online, total pesan, dan total file secara langsung. Jika salah satu client ditutup paksa, server tetap berjalan stabil, mencatat event DISCONNECT di logs/server.log dan tabel activity_logs, serta menyimpan seluruh data pengguna, pesan, dan file di SQLite. |
| **9. Penutup** | Ringkasan | Demikian demonstrasi aplikasi ChatNet. Seluruh source code, skema database SQLite, laporan Word dan PDF, serta hasil pengujian otomatis telah tersedia di repository GitHub DanuZen/ChatNet. Terima kasih atas perhatiannya. |

---

## Judul & Deskripsi YouTube (Siap Salin)

### Judul Video
```text
Demo Project Akhir Praktikum Pemrograman Jaringan – ChatNet (Java Swing, Socket TCP, SQLite)
```

### Deskripsi Video
```text
Project Akhir Praktikum Pemrograman Jaringan
Tema: Sistem Chat Multi-Client (ChatNet)

Identitas:
- Nama  : Wira Fikri Ramadanu
- NIM   : 23343023
- Dosen : Dr. Resmi Darni, S.Kom., M.Kom.
- Prodi : Informatika, Universitas Negeri Padang

Tentang ChatNet:
ChatNet adalah aplikasi chat desktop berarsitektur client-server menggunakan Java 17, Java Swing (FlatLaf), Socket TCP multithreading (ServerSocket + ExecutorService + ClientHandler), dan database SQLite. Seluruh komunikasi dan operasi CRUD berjalan real-time melalui server sehingga client tidak pernah mengakses database secara langsung.

Fitur Wajib:
- Login & Register dengan validasi di client dan server (Validator tunggal)
- Hashing password PBKDF2 + salt & penolakan login ganda (ALREADY_LOGGED_IN)
- Komunikasi real-time multi-client (pesan umum & pribadi, daftar online)
- CRUD database lewat server (Create, Read history, Update edit pesan, Soft Delete, ubah profil)
- Logging aktivitas ke logs/server.log dan tabel activity_logs

Fitur Tambahan:
1. Transfer File & Gambar (maks. 5 MB, whitelist ekstensi, pratinjau gambar)
2. Dashboard Monitoring Server berbasis Swing (tabel client, statistik, log langsung)

Daftar Isi (Timestamps):
00:00 Pembuka & Identitas Project
00:23 Arsitektur Sistem & Flowchart
00:47 Menjalankan Server & Dashboard Monitoring
01:05 Autentikasi: Register, Login & Validasi
01:30 Komunikasi Multi-Client Real-Time (3 Client)
01:50 CRUD Pesan & Profil Melalui Server
02:12 Fitur Tambahan: Transfer File & Pratinjau Gambar
02:32 Monitoring, Log Aktivitas & Database SQLite
02:59 Penutup & Repository

Source Code & Dokumentasi:
GitHub: https://github.com/DanuZen/ChatNet.git

#PemrogramanJaringan #JavaSwing #SocketTCP #SQLite #ClientServer #ChatNet #UNP
```
