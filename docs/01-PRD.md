# PRD – ChatNet (Sistem Chat Multi-Client)

> Project Akhir Praktikum Pemrograman Jaringan, kelompok 2 orang.
> Asumsi: tema 2 + fitur tambahan Transfer File/Gambar dan Dashboard Monitoring (lihat `00-ANALISIS-PERINTAH.md`).

## 1. Ringkasan
ChatNet adalah aplikasi chat desktop (Java Swing) berarsitektur client-server. Banyak client terhubung ke satu server lewat **socket TCP**. Server memvalidasi, memproses, menyimpan data ke **SQLite**, dan meneruskan pesan secara real-time. Server memiliki **dashboard monitoring** dan **log aktivitas**.

## 2. Target Pengguna
Mahasiswa/kelompok kecil dalam satu jaringan lokal (LAN/Wi-Fi) yang ingin bertukar pesan dan file, serta admin (penyelenggara server) yang memantau aktivitas.

## 3. Tujuan
| Tujuan | Ukuran berhasil |
|---|---|
| Komunikasi real-time banyak client | ≥ 3 client bersamaan, pesan sampai < 1 detik di LAN |
| Seluruh data lewat server | Client tidak memiliki koneksi database |
| Memenuhi syarat dosen | Lihat `02-REQUIREMENTS-TRACEABILITY.md` |

## 4. Ruang Lingkup
**In scope:** register/login, chat umum, chat pribadi, daftar online, riwayat, ubah dan hapus pesan sendiri, kirim/terima file dan gambar, dashboard server, log aktivitas, validasi input, multithreading.
**Out of scope:** enkripsi end-to-end/TLS, grup kustom, panggilan suara/video, aplikasi web/mobile, OTP email.

## 5. Kebutuhan Fungsional
| ID | Kebutuhan | Prioritas |
|---|---|---|
| FR-01 | Register: username, display name, password, konfirmasi; validasi client dan server; username unik | Must |
| FR-02 | Login username dan password; satu akun tidak boleh login ganda | Must |
| FR-03 | Server melayani banyak client bersamaan (satu thread per client) | Must |
| FR-04 | Pesan ke ruang umum diteruskan real-time ke semua client online | Must |
| FR-05 | Pesan pribadi ke satu pengguna | Must |
| FR-06 | Daftar pengguna online real-time | Must |
| FR-07 | Riwayat chat dimuat dari database setelah login (Read) | Must |
| FR-08 | Ubah pesan sendiri (Update), tampil real-time | Must |
| FR-09 | Hapus pesan sendiri (Delete), hilang real-time | Must |
| FR-10 | Ubah display name dan password | Should |
| FR-11 | Kirim file/gambar (maks. 5 MB) ke umum atau pengguna tertentu; unduh; gambar tampil pratinjau | Must (fitur tambahan 1) |
| FR-12 | Dashboard server: daftar client (IP, hostname, username, waktu konek, status), jumlah online, total pesan/file, log langsung | Must (fitur tambahan 2) |
| FR-13 | Log aktivitas ke file dan tabel `activity_logs` | Must |
| FR-14 | Validasi seluruh input (panjang, karakter, ukuran file, tipe) | Must |
| FR-15 | Cari pesan di riwayat | Could |

## 6. Kebutuhan Non-Fungsional
- **Keandalan:** client tidak crash saat server mati (ada pesan dan opsi sambung ulang); server tidak crash karena satu client bermasalah.
- **Keamanan dasar:** password di-hash (PBKDF2 + salt); `PreparedStatement`; batas ukuran pesan/file.
- **Konkurensi:** struktur data bersama aman thread; akses DB aman.
- **Portabilitas:** JDK 17+, Maven, SQLite (tanpa instalasi server DB); host/port dapat dikonfigurasi.
- **Keterbacaan:** pemisahan paket `common`, `server`, `client`.

## 7. Kriteria Penerimaan
- [ ] ≥ 3 client (idealnya 2 komputer di satu jaringan) saling berkirim pesan
- [ ] Syarat penolakan terhindari (komunikasi jaringan nyata, multithreading, DB terintegrasi)
- [ ] Semua FR Must berjalan dan dapat didemonstrasikan
- [ ] `schema.sql` dapat diimpor tanpa error

## 8. Risiko
| Risiko | Mitigasi |
|---|---|
| Firewall memblokir port saat demo | Uji dini, siapkan port cadangan, buka aturan firewall |
| Konflik tulis SQLite | Akses DB hanya lewat server; WAL + `busy_timeout`; DAO aman thread |
| Thread/socket bocor | try-with-resources, `finally`, hapus client dari registry saat putus |
| UI Swing membeku | Jaringan di thread terpisah; update UI lewat `SwingUtilities.invokeLater` |
| Waktu kurang | Kerjakan Must dulu; FR-10 dan FR-15 terakhir |
