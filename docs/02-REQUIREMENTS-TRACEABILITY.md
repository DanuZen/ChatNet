# Pemetaan Perintah Dosen → Implementasi

| Perintah dosen | Implementasi ChatNet | Bukti | Status |
|---|---|---|---|
| Aplikasi client Java GUI/Swing | `client.ui.*` (LoginFrame, MainFrame) | screenshot, kode | [ ] |
| Server socket TCP | `server.ChatServer` (`ServerSocket`) | log "Server listening" | [ ] |
| Database MySQL/SQLite | SQLite, `database/schema.sql` | file .sql, DAO | [ ] |
| Login & Register + validasi client & server | `AuthService`, `common.Validator` | TC-01..TC-06 | [ ] |
| Komunikasi data real-time | Push pesan via `ClientHandler` ke semua/penerima | uji 3 client | [ ] |
| Multi-client multithreading | `ExecutorService` + `ClientHandler` | log thread, uji 3+ client | [ ] |
| CRUD database lewat server | Pesan: Create/Read/Update/Delete; pengguna: ubah profil | TC-08..TC-13 | [ ] |
| Validasi input | Validator di kedua sisi | TC-03, TC-15, TC-22 | [ ] |
| Logging aktivitas | `logs/server.log` + `activity_logs` | isi log | [ ] |
| Fitur tambahan ≥ 2 | Transfer File/Gambar + Dashboard Monitoring | demo | [ ] |

## Luaran
| Luaran | Syarat | Status |
|---|---|---|
| Source code | Client + server dalam satu paket project | [ ] |
| Database (.sql) | Dapat diimpor langsung | [ ] |
| Video demo | Semua fitur berjalan lengkap | [ ] |
| Laporan Word & PDF | Dokumentasi lengkap | [ ] |
| Flowchart & arsitektur | Diagram alur dan arsitektur | [ ] |

## Cek Syarat Penolakan
- [ ] Ada komunikasi nyata client-server via TCP (client tidak punya akses DB)
- [ ] Bukan sekadar CRUD; ada alur lengkap login → chat → file → monitoring
- [ ] Multithreading terbukti (≥ 3 client)
- [ ] Integrasi penuh dengan database
- [ ] Alur dapat didemonstrasikan dari awal sampai akhir
