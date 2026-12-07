# Checklist Pengujian

| ID | Skenario | Hasil yang diharapkan | Lulus |
|---|---|---|---|
| TC-01 | Register valid | Akun dibuat, kembali ke login | [ ] |
| TC-02 | Register username sudah ada | Ditolak `USERNAME_TAKEN` | [ ] |
| TC-03 | Register data tidak valid | Ditolak di client; request manual ditolak server | [ ] |
| TC-04 | Login benar | Masuk, daftar online dan riwayat tampil | [ ] |
| TC-05 | Login password salah | Ditolak, tercatat `LOGIN_FAIL` | [ ] |
| TC-06 | Login ganda akun yang sama | Ditolak `ALREADY_LOGGED_IN` | [ ] |
| TC-07 | 3 client kirim pesan umum bersamaan | Semua menerima real-time, urutan benar | [ ] |
| TC-08 | Pesan pribadi A ke B | Hanya A dan B menerima | [ ] |
| TC-09 | Login ulang | Riwayat dimuat dari database | [ ] |
| TC-10 | Ubah pesan sendiri | Berubah real-time di semua client, `edited_at` terisi | [ ] |
| TC-11 | Ubah/hapus pesan orang lain | Ditolak `NOT_OWNER` | [ ] |
| TC-12 | Hapus pesan sendiri | Hilang real-time, `is_deleted=1` | [ ] |
| TC-13 | Ubah display name/password | Tersimpan; login dengan password baru berhasil | [ ] |
| TC-14 | Kirim gambar ≤ 5 MB | Penerima dapat pratinjau/unduh | [ ] |
| TC-15 | File > 5 MB atau ekstensi terlarang | Ditolak | [ ] |
| TC-16 | Client ditutup paksa | Server tetap hidup, user offline, log tercatat | [ ] |
| TC-17 | Server dimatikan saat client aktif | Client tampil pesan, tidak membeku | [ ] |
| TC-18 | Dashboard | Tabel client, jumlah online, statistik, log langsung benar | [ ] |
| TC-19 | Log | `logs/server.log` dan `activity_logs` berisi semua aktivitas | [ ] |
| TC-20 | Dua komputer di LAN | Client di komputer lain terhubung dengan IP server | [ ] |
| TC-21 | `schema.sql` diimpor ke DB kosong | Tanpa error | [ ] |
| TC-22 | Input `' OR 1=1 --` | Tidak terjadi SQL injection | [ ] |
