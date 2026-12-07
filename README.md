# ChatNet – Sistem Chat Multi-Client (Java Swing, Socket TCP, SQLite)

Project Akhir Praktikum Pemrograman Jaringan. Kelompok 2 orang.

## Deskripsi dan Target Pengguna
ChatNet adalah aplikasi chat desktop berarsitektur client-server. Banyak client (Java Swing) terhubung ke server lewat socket TCP; server menangani tiap client dengan thread terpisah, menyimpan data ke SQLite, dan meneruskan pesan secara real-time. Target pengguna: mahasiswa atau kelompok kecil dalam satu jaringan lokal, serta admin yang memantau server lewat dashboard.

## Fitur
**Wajib:** Login/Register (validasi client dan server), komunikasi client-server real-time, multi-client (multithreading), CRUD lewat server (pesan dan profil), validasi input, logging aktivitas.
**Tambahan:** Transfer file/gambar, Dashboard Monitoring.

## Anggota dan Pembagian Tugas
| Nama | NIM | Peran |
|---|---|---|
| Wira Fikri Ramadanu | 23343023 | Server, database, dashboard |
| {{Nama Anggota 2}} | {{NIM}} | Client Swing, validasi UI, laporan |

## Teknologi
Java 17, Swing (FlatLaf opsional), Socket TCP, SQLite (sqlite-jdbc), Maven.

## Arsitektur
Client Swing ⇄ TCP ⇄ Server (ServerSocket + thread per client) ⇄ SQLite + folder file + log. Client tidak mengakses database. Detail: `docs/06-ARCHITECTURE.md`, protokol: `docs/07-PROTOCOL.md`.

## Cara Menjalankan
Prasyarat: JDK 17+, Maven.
```bash
git clone <url-repo> chatnet && cd chatnet
mvn clean package
# Terminal 1 - server (membuat chatnet.db dari database/schema.sql bila belum ada)
java -cp target/classes:target/dependency/* id.ac.unp.chatnet.server.ServerMain
# Terminal 2..n - client
java -cp target/classes:target/dependency/* id.ac.unp.chatnet.client.ClientMain
```
(Perintah final akan disesuaikan dengan `pom.xml`; Windows memakai `;` sebagai pemisah classpath.)
Client dari komputer lain: isi alamat IP server dan port 5000 di layar login atau `config.properties`; izinkan port 5000 di firewall.

## Database
`database/schema.sql` (SQLite). Impor manual: `sqlite3 chatnet.db < database/schema.sql`.

## Dokumentasi
Lihat folder `docs/` (analisis perintah, PRD, traceability, workflow/flowchart, ERD, tugas, arsitektur, protokol, pengujian, kerangka laporan, skrip demo) dan `report/assets/` (diagram siap pakai).

## Tautan
Video demo: (isi) · Laporan: `report/`
