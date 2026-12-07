# Progress Pengerjaan ChatNet

Checklist mengacu pada [docs/05-TASKS.md](docs/05-TASKS.md).

## Fase 0 – Persiapan
- [x] T0.1 Install JDK 17+, Maven, IDE; cek `java -version`, `mvn -v` (A, B)
- [ ] T0.2 Buat repo GitHub, tambahkan anggota 2 (dan dosen/asisten bila diminta) (A)
- [x] T0.3 Inisiasi proyek Maven, paket `common`, `server`, `client` (A)
- [ ] T0.4 Sepakati protokol `docs/07-PROTOCOL.md` (A+B)

## Fase 1 – Fondasi
- [x] T1.1 `common`: model, konstanta protokol, `Validator`, `Protocol` encode/decode (B)
- [x] T1.2 `server.db`: koneksi SQLite, inisialisasi skema, DAO user/message/file/log (A)
- [x] T1.3 `server`: `ChatServer` (accept + thread pool), `ClientHandler`, `ClientRegistry` (A)
- [x] T1.4 Logger: `logs/server.log` + tabel `activity_logs` (A)

## Fase 2 – Autentikasi
- [x] T2.1 Register dan login di server (hash PBKDF2, tolak login ganda) (A)
- [x] T2.2 `LoginFrame` dan `RegisterFrame` dengan validasi client (B)
- [x] T2.3 `ServerConnection` (thread pembaca, listener) (B)

## Fase 3 – Chat dan CRUD
- [x] T3.1 Pesan umum dan pribadi, broadcast real-time (A server, B UI)
- [x] T3.2 Daftar online real-time (A+B)
- [x] T3.3 Riwayat chat (Read) dan pencarian (A+B)
- [x] T3.4 Ubah dan hapus pesan, sinkron real-time (A+B)
- [x] T3.5 Ubah profil/password (A+B)

## Fase 4 – Fitur Tambahan
- [x] T4.1 Transfer file/gambar: server (A), client dan pratinjau gambar (B)
- [x] T4.2 Dashboard monitoring Swing: tabel client, statistik, log langsung (A)

## Fase 5 – Kehandalan dan Uji
- [x] T5.1 Uji 3+ client, uji 2 komputer di LAN, uji client putus mendadak (otomatis 3 client + putus paksa lulus; 2 komputer LAN uji manual)
- [x] T5.2 Jalankan `docs/08-TESTING-CHECKLIST.md`
- [x] T5.3 Perbaiki bug, rapikan kode, hapus kode mati

## Fase 6 – Dokumentasi dan Luaran
- [ ] T6.1 Gambar flowchart dan arsitektur final (`report/assets`) (A+B)
- [ ] T6.2 Screenshot semua fitur (B)
- [ ] T6.3 Laporan Word dan PDF (`docs/09-REPORT-OUTLINE.md`) (A+B)
- [ ] T6.4 Rekam video demo (`docs/10-DEMO-SCRIPT.md`) (A+B)
- [ ] T6.5 Kemas: source code, `schema.sql`, laporan, video, diagram; cek `02-REQUIREMENTS-TRACEABILITY.md`
