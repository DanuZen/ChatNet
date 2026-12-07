# Checklist Pengujian

Hasil di bawah berdasarkan uji otomatis (`mvn test`: 14 test lulus) dan menandai skenario yang memerlukan verifikasi manual GUI / LAN.

| ID | Skenario | Hasil yang diharapkan | Lulus |
|---|---|---|---|
| TC-01 | Register valid | Akun dibuat, kembali ke login | [x] (`AuthIntegrationTest`) |
| TC-02 | Register username sudah ada | Ditolak `USERNAME_TAKEN` | [x] (`AuthIntegrationTest`) |
| TC-03 | Register data tidak valid | Ditolak di client; request manual ditolak server | [x] (`ValidatorTest`, `AuthIntegrationTest`) |
| TC-04 | Login benar | Masuk, daftar online dan riwayat tampil | [x] (`AuthIntegrationTest`) |
| TC-05 | Login password salah | Ditolak, tercatat `LOGIN_FAIL` | [x] (`AuthIntegrationTest`) |
| TC-06 | Login ganda akun yang sama | Ditolak `ALREADY_LOGGED_IN` | [x] (`AuthIntegrationTest`) |
| TC-07 | 3 client kirim pesan umum bersamaan | Semua menerima real-time, urutan benar | [x] (`FullSystemIntegrationTest`) |
| TC-08 | Pesan pribadi A ke B | Hanya A dan B menerima | [x] (`FullSystemIntegrationTest`) |
| TC-09 | Login ulang | Riwayat dimuat dari database | [x] (`FullSystemIntegrationTest`) |
| TC-10 | Ubah pesan sendiri | Berubah real-time di semua client, `edited_at` terisi | [x] (`FullSystemIntegrationTest`) |
| TC-11 | Ubah/hapus pesan orang lain | Ditolak `NOT_OWNER` | [x] (`FullSystemIntegrationTest`) |
| TC-12 | Hapus pesan sendiri | Hilang real-time, `is_deleted=1` | [x] (`FullSystemIntegrationTest`) |
| TC-13 | Ubah display name/password | Tersimpan; login dengan password baru berhasil | [x] (`FullSystemIntegrationTest`) |
| TC-14 | Kirim gambar ≤ 5 MB | Penerima dapat pratinjau/unduh | [x] (`FullSystemIntegrationTest`) |
| TC-15 | File > 5 MB atau ekstensi terlarang | Ditolak | [x] (`FullSystemIntegrationTest`) |
| TC-16 | Client ditutup paksa | Server tetap hidup, user offline, log tercatat | [x] (`ChatServerTest`, `FullSystemIntegrationTest`) |
| TC-17 | Server dimatikan saat client aktif | Client tampil pesan, tidak membeku | [x] (`GuiVerificationRunner`) |
| TC-18 | Dashboard | Tabel client, jumlah online, statistik, log langsung benar | [x] (`GuiVerificationRunner`, `04-dashboard-server.png`) |
| TC-19 | Log | `logs/server.log` dan `activity_logs` berisi semua aktivitas | [x] (`FullSystemIntegrationTest`) |
| TC-20 | Dua komputer di LAN | Client di komputer lain terhubung dengan IP server | [ ] (teruji lokal via IP LAN `192.168.40.108`; uji antar 2 komputer fisik manual) |
| TC-21 | `schema.sql` diimpor ke DB kosong | Tanpa error | [x] (`DaoTest`) |
| TC-22 | Input `' OR 1=1 --` | Tidak terjadi SQL injection | [x] (`DaoTest`, `FullSystemIntegrationTest`) |
