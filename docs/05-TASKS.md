# Daftar Tugas (Kelompok 2 Orang)

Legenda: **A** = Wira (server, database, dashboard), **B** = {{Nama Anggota 2}} (client, validasi UI, laporan). Estimasi dalam jam. Ubah pembagian sesuai kesepakatan.

## Fase 0 – Persiapan (± 3 jam)
- [ ] T0.1 Install JDK 17+, Maven, IDE; cek `java -version`, `mvn -v` (A, B)
- [ ] T0.2 Buat repo GitHub, tambahkan anggota 2 (dan dosen/asisten bila diminta) (A)
- [ ] T0.3 Inisiasi proyek Maven, paket `common`, `server`, `client` (A)
- [ ] T0.4 Sepakati protokol `docs/07-PROTOCOL.md` (A+B)

## Fase 1 – Fondasi (± 5 jam)
- [ ] T1.1 `common`: model, konstanta protokol, `Validator`, `Protocol` encode/decode (B)
- [ ] T1.2 `server.db`: koneksi SQLite, inisialisasi skema, DAO user/message/file/log (A)
- [ ] T1.3 `server`: `ChatServer` (accept + thread pool), `ClientHandler`, `ClientRegistry` (A)
- [ ] T1.4 Logger: `logs/server.log` + tabel `activity_logs` (A)

## Fase 2 – Autentikasi (± 4 jam), syarat wajib
- [ ] T2.1 Register dan login di server (hash PBKDF2, tolak login ganda) (A)
- [ ] T2.2 `LoginFrame` dan `RegisterFrame` dengan validasi client (B)
- [ ] T2.3 `ServerConnection` (thread pembaca, listener) (B)

## Fase 3 – Chat dan CRUD (± 8 jam)
- [ ] T3.1 Pesan umum dan pribadi, broadcast real-time (A server, B UI)
- [ ] T3.2 Daftar online real-time (A+B)
- [ ] T3.3 Riwayat chat (Read) dan pencarian (A+B)
- [ ] T3.4 Ubah dan hapus pesan, sinkron real-time (A+B)
- [ ] T3.5 Ubah profil/password (A+B)

## Fase 4 – Fitur Tambahan (± 7 jam)
- [ ] T4.1 Transfer file/gambar: server (A), client dan pratinjau gambar (B)
- [ ] T4.2 Dashboard monitoring Swing: tabel client, statistik, log langsung (A)

## Fase 5 – Kehandalan dan Uji (± 4 jam)
- [ ] T5.1 Uji 3+ client, uji 2 komputer di LAN, uji client putus mendadak
- [ ] T5.2 Jalankan `docs/08-TESTING-CHECKLIST.md`
- [ ] T5.3 Perbaiki bug, rapikan kode, hapus kode mati

## Fase 6 – Dokumentasi dan Luaran (± 6 jam)
- [ ] T6.1 Gambar flowchart dan arsitektur final (`report/assets`) (A+B)
- [ ] T6.2 Screenshot semua fitur (B)
- [ ] T6.3 Laporan Word dan PDF (`docs/09-REPORT-OUTLINE.md`) (A+B)
- [ ] T6.4 Rekam video demo (`docs/10-DEMO-SCRIPT.md`) (A+B)
- [ ] T6.5 Kemas: source code, `schema.sql`, laporan, video, diagram; cek `02-REQUIREMENTS-TRACEABILITY.md`
