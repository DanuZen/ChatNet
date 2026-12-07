# Pemetaan Perintah Dosen → Implementasi

| Perintah dosen | Implementasi ChatNet | Bukti | Status |
|---|---|---|---|
| Aplikasi client Java GUI/Swing | `client.ui.*` (`LoginFrame`, `RegisterFrame`, `MainFrame`) | kode, screenshot | [x] |
| Server socket TCP | `server.ChatServer` (`ServerSocket`) | log "Server listening" | [x] |
| Database MySQL/SQLite | SQLite, `database/schema.sql`, `server.db.*` | file .sql, DAO | [x] |
| Login & Register + validasi client & server | `AuthService`, `common.Validator` | `AuthIntegrationTest` | [x] |
| Komunikasi data real-time | Push pesan via `ClientHandler` ke semua/penerima | `FullSystemIntegrationTest` | [x] |
| Multi-client multithreading | `ExecutorService` + `ClientHandler` | `ChatServerTest`, `FullSystemIntegrationTest` | [x] |
| CRUD database lewat server | Pesan: Create/Read/Update/Delete; pengguna: ubah profil | `DaoTest`, `FullSystemIntegrationTest` | [x] |
| Validasi input | `Validator` tunggal di `common` | `ValidatorTest`, `AuthIntegrationTest` | [x] |
| Logging aktivitas | `logs/server.log` + tabel `activity_logs` (`ActivityLogger`) | `FullSystemIntegrationTest` | [x] |
| Fitur tambahan ≥ 2 | Transfer File/Gambar (`FileService`) + Dashboard Monitoring (`DashboardFrame`) | kode, `FullSystemIntegrationTest` | [x] |

## Luaran
| Luaran | Syarat | Status |
|---|---|---|
| Source code | Client + server dalam satu paket project | [x] |
| Database (.sql) | `database/schema.sql` dapat diimpor langsung | [x] |
| Video demo | Semua fitur berjalan lengkap | [x] (`https://youtu.be/BSOBnO9P6E8`) |
| Laporan Word & PDF | Dokumentasi lengkap | [x] (`report/Laporan_ChatNet.docx`, `report/Laporan_ChatNet.pdf`) |
| Flowchart & arsitektur | Diagram alur dan arsitektur (`report/assets/`) | [x] |

## Cek Syarat Penolakan
- [x] Ada komunikasi nyata client-server via TCP (client tidak punya akses DB)
- [x] Bukan sekadar CRUD; ada alur lengkap login → chat → file → monitoring
- [x] Multithreading terbukti (≥ 3 client)
- [x] Integrasi penuh dengan database
- [x] Alur dapat didemonstrasikan dari awal sampai akhir (teruji di `FullSystemIntegrationTest` dan `GuiVerificationRunner`)
