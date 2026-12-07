# ERD dan Skema Database (SQLite)

```mermaid
erDiagram
    USERS ||--o{ MESSAGES : "mengirim"
    USERS ||--o{ MESSAGES : "menerima (pribadi)"
    USERS ||--o{ FILES : "mengunggah"
    USERS ||--o{ CLIENT_SESSIONS : "memiliki"
    USERS ||--o{ ACTIVITY_LOGS : "menghasilkan"
    FILES ||--o| MESSAGES : "dilampirkan"
    USERS {
        int id PK
        text username UK
        text display_name
        text password_hash
        text salt
        text created_at
        text last_login
    }
    MESSAGES {
        int id PK
        int sender_id FK
        int receiver_id FK "NULL = umum"
        text msg_type "TEXT|FILE|IMAGE"
        text content
        int file_id FK
        text created_at
        text edited_at
        int is_deleted
    }
    FILES {
        int id PK
        int uploader_id FK
        text original_name
        text stored_name UK
        int size_bytes
        text mime_type
        text created_at
    }
    CLIENT_SESSIONS {
        int id PK
        int user_id FK
        text ip_address
        text hostname
        text connected_at
        text disconnected_at
    }
    ACTIVITY_LOGS {
        int id PK
        int user_id FK
        text event_type
        text detail
        text ip_address
        text created_at
    }
```

## Pemetaan CRUD
| Entitas | Create | Read | Update | Delete |
|---|---|---|---|---|
| users | Register | Login, daftar pengguna | Ubah display name/password | – |
| messages | Kirim pesan | Muat riwayat, cari | Ubah pesan | Hapus (soft delete `is_deleted=1`) |
| files | Unggah | Unduh, daftar | – | – |
| client_sessions | Saat konek | Dashboard | Isi `disconnected_at` | – |
| activity_logs | Setiap aktivitas | Dashboard/log viewer | – | – |

Catatan: hapus pesan memakai *soft delete* agar riwayat dan log konsisten. Jika dosen menuntut penghapusan fisik, ganti dengan `DELETE` pada `messages`.
Skema: `database/schema.sql`. Folder file unggahan: `storage/` (tidak di-commit).
