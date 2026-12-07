# Analisis Perintah Dosen – Project Akhir Praktikum Pemrograman Jaringan

Sumber: `PROJECT_AKHIR.pptx` (5 slide).

## 1. Inti Tugas
Membangun sistem **client-server** utuh, berkelompok **2 orang**, terdiri atas aplikasi **client**, **server socket TCP**, dan **database**, yang saling berkomunikasi secara **real-time**.

## 2. Syarat Penolakan (paling kritis)
| Kondisi | Akibat | Cara kita menghindarinya |
|---|---|---|
| Tidak ada komunikasi jaringan client-server | **Ditolak** | Client tidak pernah menyentuh database; semua lewat socket TCP ke server |
| Hanya CRUD tanpa komunikasi jaringan | **Ditolak** | CRUD dijalankan server atas perintah client lewat protokol |
| Tanpa multithreading | Tidak memenuhi | Satu thread (ClientHandler) per client + thread pool |
| Tidak terintegrasi penuh dengan database | Tidak memenuhi | Semua data (user, pesan, file, log) tersimpan di DB lewat server |

## 3. Komponen Wajib
| # | Komponen | Cara pemenuhan |
|---|---|---|
| 1 | Aplikasi Client (Java GUI/Swing) | paket `client`, Swing (FlatLaf opsional) |
| 2 | Server Socket TCP | `ServerSocket` pada port tetap, `Socket` per client |
| 3 | Database MySQL/SQLite | SQLite (`database/schema.sql`) |
| 4 | Login & Register | Validasi di client **dan** server, password di-hash |
| 5 | Komunikasi client-server real-time | Protokol teks + push dari server |
| 6 | Multi-client (multithreading) | `ExecutorService` + `ClientHandler` |
| 7 | CRUD database lewat server | Pesan: kirim, baca riwayat, ubah, hapus; pengguna: ubah profil |
| 8 | Validasi input | Kelas validator bersama (`common`), dipakai client dan server |
| 9 | Logging aktivitas | `logs/server.log` + tabel `activity_logs` |

## 4. Fitur Tambahan (pilih minimal 2)
| Opsi | Tingkat usaha | Keputusan |
|---|---|---|
| Transfer File/Gambar | Sedang | **Dipilih** (cocok untuk chat) |
| Dashboard Monitoring | Sedang | **Dipilih** (Swing di sisi server) |
| OTP via Email | Tinggi (SMTP, kredensial) | Tidak |
| Web Interface (Servlet/JSP) | Tinggi (Tomcat) | Tidak |
| Web Scraping | Sedang | Tidak |

## 5. Pilihan Tema (7) dan Rekomendasi
| Tema | Kecocokan | Catatan |
|---|---|---|
| 1. Monitoring Aktivitas Jaringan Client | Baik | Kurang interaktif untuk demo |
| **2. Sistem Chat Multi-Client** | **Terbaik** | Real-time alami, CRUD jelas, mudah didemokan, cocok dengan transfer file |
| 3. Sistem Distribusi File | Baik | CRUD kurang beragam |
| 4. Monitoring & Kontrol Client | Sedang | Perintah jarak jauh perlu kehati-hatian |
| 5. Sistem Informasi Terintegrasi | Sedang | Butuh web scraping |
| 6. Aggregator Data Web | Sedang | Bergantung situs eksternal |
| 7. Sistem Booking Real-Time | Baik | Butuh notifikasi dan penanganan konflik data |

**Rekomendasi: Tema 2 "Sistem Chat Multi-Client" (aplikasi: ChatNet)** dengan fitur tambahan **Transfer File/Gambar** dan **Dashboard Monitoring**. Alur lengkap mudah diperagakan, risiko teknis rendah, tanpa layanan eksternal. Jika kelompok memilih tema lain, dokumen lain perlu disesuaikan.

## 6. Luaran
1. Source code (client + server dalam satu paket project)
2. Database `.sql` yang dapat diimpor langsung
3. Video demo (semua fitur berjalan)
4. Laporan Word **dan** PDF
5. Flowchart dan arsitektur sistem

## 7. Informasi yang Belum Ada di Slide (tanyakan ke dosen/asisten)
- Batas waktu dan cara pengumpulan
- Rubrik/bobot penilaian
- Durasi video demo dan batas halaman laporan
- Apakah laporan wajib memakai template kampus
- Pembagian peran antaranggota dan penilaian individu
- Apakah repo GitHub wajib, atau cukup satu paket zip
