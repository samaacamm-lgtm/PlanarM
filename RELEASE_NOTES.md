# Dynamic Driver

Pembaruan besar sesudah rilis stabil pertama: akun Google, sinkron antar-perangkat, dan halaman Akun yang baru.

## Akun
- Masuk dengan Google dari tombol Akun di Beranda. Nama dan foto profil bisa kamu ubah sendiri, dan kamu bisa keluar kapan saja.
- Halaman Akun menampilkan jumlah langganan, daftar putar, dan unduhan, lengkap dengan pengaturan.
- Latar halaman Akun berupa gradasi yang menyesuaikan warna foto profilmu, memenuhi layar dan pas di tengah.

## Sinkron cloud
- Lagu disukai, riwayat putar, dan daftar putar disinkronkan dua arah ke akun Google-mu lewat Cloud Firestore. Data tiap pengguna terpisah dan hanya bisa diakses pemiliknya.
- Ganti akun mengosongkan data lokal supaya tidak bercampur dengan akun sebelumnya.

## Pengaturan
- **Kualitas audio** untuk streaming dan unduhan berikutnya.
- **Efek kaca** bisa dimatikan.
- Jalan pintas ke **Unduhan**.

## Stabilitas
- Perbaikan crash saat masuk dengan Google dan saat sinkron Firestore.
- Laporan crash terakhir bisa dilihat dan dibagikan dari halaman Akun.

## Penting sebelum memasang
- Nama paket aplikasi berubah menjadi `com.planarm.planar`. Versi ini terpasang terpisah dari v0.5.0, dan data lokal versi lama tidak ikut pindah. Setelah yakin, kamu boleh menghapus versi lama.
- APK ditandatangani dengan kunci tetap, jadi pembaruan berikutnya bisa langsung menimpa versi ini tanpa uninstall.

**Changelog lengkap:** https://github.com/samaacamm-lgtm/PlanarM/compare/v0.5.0...v0.5.2
