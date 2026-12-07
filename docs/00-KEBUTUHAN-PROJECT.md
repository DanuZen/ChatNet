# Kebutuhan Project ChatNet (Checklist Persiapan)

## A. Perangkat Lunak (di komputer kedua anggota)
| Kebutuhan | Keterangan | Cek |
|---|---|---|
| JDK 17 atau lebih baru | Temurin/Oracle/OpenJDK; set `JAVA_HOME` | `java -version`, `javac -version` |
| Apache Maven 3.9+ | Build dan unduh dependensi | `mvn -v` |
| IDE | IntelliJ IDEA Community / NetBeans (GUI builder) / VS Code + Extension Pack for Java; Antigravity untuk agen | – |
| Git | Kolaborasi dua orang | `git --version` |
| DB Browser for SQLite | Melihat isi database saat demo/uji | – |
| Microsoft Word | Laporan .docx, ekspor ke PDF | – |
| Perekam layar | OBS Studio atau perekam bawaan Windows | – |

## B. Akun dan Jaringan
| Kebutuhan | Untuk apa |
|---|---|
| GitHub/GitLab | Repo bersama (kedua anggota sebagai collaborator) |
| YouTube/Google Drive | Upload video demo |
| Satu jaringan Wi-Fi/LAN untuk 2 komputer | Uji dan demo client di komputer lain |
| Izin firewall untuk port 5000 | Klien dari komputer lain dapat terhubung |

## C. Data yang Perlu Dilengkapi
- Nama dan NIM anggota ke-2, nama dosen/asisten pengampu praktikum
- Batas waktu, rubrik, format dan batas laporan, durasi video (tanyakan ke dosen)
- Konfirmasi tema dan fitur tambahan (default: Chat Multi-Client + Transfer File + Dashboard)

## D. Spesifikasi Komputer yang Disarankan
RAM 8 GB, ruang kosong 5 GB, dua komputer (atau satu komputer + satu laptop) untuk uji jaringan nyata.

## E. Urutan Pengerjaan Singkat
1. Siapkan A, B, C; sepakati pembagian peran dan protokol (`docs/07-PROTOCOL.md`)
2. Taruh 2 file di folder kosong, buka di Antigravity, tempel prompt master
3. Agen menyusun dan menginisiasi proyek Maven, lalu mengerjakan fase demi fase (`docs/05-TASKS.md`)
4. Kedua anggota menjalankan dan menguji (`docs/08-TESTING-CHECKLIST.md`), termasuk di LAN
5. Siapkan screenshot, laporan Word + PDF, diagram, video
6. Kumpulkan: source code, `schema.sql`, laporan Word dan PDF, video demo, flowchart dan arsitektur
