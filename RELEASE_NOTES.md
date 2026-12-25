# Berrylium

Rilis besar: lirik tersinkron dari YouTube, impor playlist Spotify, dan pemutar yang jauh lebih tahan saat sinyal jelek.

## Lirik
- Tombol **Lirik** di layar Sedang Diputar sekarang berfungsi. Lirik diambil dari subtitle yang disediakan YouTube dan berjalan mengikuti lagu: baris yang sedang dinyanyikan disorot, dan mengetuk sebuah baris melompat ke bagian itu.
- Kalau sebuah video punya beberapa subtitle, kamu bisa memilih bahasanya. Subtitle buatan manusia didahulukan; subtitle otomatis dipakai bila hanya itu yang ada dan ditandai mungkin kurang akurat.
- Kalau YouTube tidak menyediakan subtitle untuk lagu itu, tampil "Lirik di lagu ini tidak ada".
- Perpindahan baris lirik kini beranimasi halus: baris yang sedang dinyanyikan membesar dan terang, baris lain meredup, dan daftar bergulir otomatis.

## Menu lagu
- Menu titik tiga di samping lagu sekarang berupa popup dari bawah (sampul, judul, dan artis di atasnya) berisi **Bagikan**, **Tambahkan ke Lagu yang Disukai**, **Tambahkan ke playlist**, **Tambahkan ke Antrean**, **Buka Antrean**, **Unduh**, dan **Buka artis**. Tersedia di Beranda, Pencarian, Koleksi, halaman artis dan daftar putar, serta layar pemutar.
- Pencarian kini punya titik tiga di tiap lagu.
- Lagu yang ditambahkan ke antrean diputar setelah lagu yang sedang berjalan, di depan lagu saran otomatis, sesuai urutan penambahan.

## Import dari Spotify
- Tempel link playlist publik Spotify (tanpa login) dari halaman Koleksi atau Daftar Putar. Lagunya dicari di aplikasi lalu dimasukkan ke daftar putar baru, lengkap dengan progres dan daftar lagu yang tidak ditemukan.
- Spotify hanya membagikan sekitar 100 lagu pertama sebuah playlist lewat halaman publiknya.

## Pemutar
- Saat sinyal jelek, lagu tidak lagi lompat sendiri: pemutar mencoba lagi di lagu yang sama, lalu berhenti dengan pesan bila tetap gagal.
- Lagu yang sebenarnya sehat tidak lagi salah dianggap rusak: URL audio yang basi dibuang dan dicoba ulang.
- Saat YouTube memblokir akses dari jaringanmu ("Sign in to confirm you're not a bot"), muncul pesan yang jelas, bukan diam berlama-lama atau melompati lagu. Coba ganti jaringan (Wi-Fi atau data seluler), pakai VPN, atau tunggu beberapa menit.
- Pesan "Lagu dilewati" kini menyebut alasannya, mis. HTTP 403.

## Pengaturan
- Versi dan codename aplikasi kini tampil di **Pengaturan** (baris Versi) dan di bagian bawah halaman Akun.

## Catatan
- Nama paket tidak berubah sejak v0.5.2, jadi versi ini langsung memperbarui yang terpasang.

**Changelog lengkap:** https://github.com/samaacamm-lgtm/PlanarM/compare/v0.5.2...v0.6.0
