# Spesifikasi Protokol Komunikasi (TCP)

Draf awal agar client dan server dikerjakan paralel. Boleh disempurnakan, tetapi harus tetap satu dokumen yang disepakati A dan B.

## Format
- TCP, port default **5000** (konfigurasi).
- Setiap pesan = **satu baris UTF-8** berakhir `\n`: `PERINTAH|field1|field2|...`
- Setiap field di-**encode Base64** (atau di-escape) agar karakter `|` dan baris baru dalam teks aman. Field kosong = string kosong.
- Data biner file dikirim **setelah** baris header, sebanyak `ukuran` byte.
- **Request** = client → server; **response** = balasan; **push** = server → client tanpa diminta.

## Request Client → Server
| Perintah | Field | Keterangan |
|---|---|---|
| `REGISTER` | username, displayName, password | Buat akun |
| `LOGIN` | username, password | Masuk |
| `LOGOUT` | – | Keluar |
| `MSG_SEND` | toUsername (kosong = umum), text | Kirim pesan |
| `MSG_EDIT` | messageId, newText | Ubah pesan sendiri |
| `MSG_DELETE` | messageId | Hapus pesan sendiri |
| `HISTORY` | withUsername (kosong = umum), limit, beforeId | Muat riwayat |
| `SEARCH` | keyword | Cari pesan (opsional) |
| `PROFILE_UPDATE` | displayName, oldPassword, newPassword | Ubah profil |
| `FILE_SEND` | toUsername, fileName, size | Awali unggah; lalu bytes |
| `FILE_GET` | fileId | Minta unduh |
| `USERS` | – | Minta daftar online |
| `PING` | – | Cek hidup |

## Response Server → Client
| Perintah | Field | Keterangan |
|---|---|---|
| `OK` | requestName, info... | Berhasil |
| `ERROR` | requestName, kodeError, pesan | Gagal |
| `READY` | – | Server siap menerima bytes file |
| `FILE_DATA` | fileId, fileName, size | Diikuti bytes |

## Push Server → Client
| Perintah | Field | Keterangan |
|---|---|---|
| `MSG` | id, from, to, type, text, time, fileId | Pesan baru |
| `MSG_EDITED` | id, newText, editedAt | Pesan diubah |
| `MSG_DELETED` | id | Pesan dihapus |
| `USER_ONLINE` / `USER_OFFLINE` | username, displayName | Perubahan status |
| `FILE_NOTIFY` | fileId, fileName, size, from | File tersedia |
| `SERVER_NOTICE` | text | Pengumuman/penutupan server |

## Kode Error (contoh)
`VALIDATION`, `USERNAME_TAKEN`, `BAD_CREDENTIALS`, `ALREADY_LOGGED_IN`, `NOT_AUTHENTICATED`, `NOT_OWNER`, `NOT_FOUND`, `FILE_TOO_LARGE`, `FILE_TYPE`, `INTERNAL`.

## Aturan Validasi (satu sumber: `common.Validator`)
| Input | Aturan |
|---|---|
| username | 4–20 karakter, huruf/angka/underscore |
| displayName | 1–40 karakter, tanpa karakter kontrol |
| password | 6–64 karakter |
| pesan | tidak kosong, maks. 1000 karakter |
| file | maks. 5 MB; ekstensi: png, jpg, jpeg, gif, pdf, txt, docx, zip; nama file dibersihkan dari path |

## Penanganan Kegagalan
- Client putus mendadak → server menangkap `IOException`, menutup socket, menghapus dari registry, mencatat `DISCONNECT`, mengirim `USER_OFFLINE`.
- Server mati → client menampilkan dialog dan tombol "Sambung ulang".
- Baris tidak dikenal atau terlalu panjang → `ERROR|VALIDATION`.
