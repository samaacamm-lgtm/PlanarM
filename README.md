# PlanarM

Pemutar musik untuk Android yang mencari dan memutar lagu dari YouTube, tanpa API key. Dibuat dengan Kotlin dan Jetpack Compose.

**[Unduh APK versi terbaru](https://github.com/samaacamm-lgtm/PlanarM/releases/latest)** · Android 7.0 ke atas

## Fitur

**Menemukan musik**
- Beranda dengan "Baru diputar", "Rekomendasi untukmu", dan pilihan suasana (Santai, Fokus, Olahraga).
- Pencarian lagu, artis, dan album, lengkap dengan halaman artis dan daftar putar.

**Memutar**
- Berjalan di latar belakang dengan kontrol dari notifikasi.
- Antrean: "Tambahkan ke Antrean", lihat antrean, serta putar berurutan atau acak.
- Lirik yang berjalan mengikuti lagu, diambil dari subtitle YouTube. Hanya tersedia bila videonya punya subtitle.
- Pilihan kualitas audio: Tinggi, Sedang, atau Rendah.
- Saat sinyal jelek, pemutar mencoba lagi di lagu yang sama, bukan melompat.

**Koleksi**
- Lagu disukai, daftar putar, artis, album, dan unduhan untuk diputar offline.
- Import playlist publik Spotify lewat link, tanpa login Spotify (sekitar 100 lagu pertama).
- Menu titik tiga di tiap lagu: bagikan, sukai, tambahkan ke daftar putar atau antrean, unduh, buka artis.

**Akun (opsional)**
- Masuk dengan Google untuk menyinkronkan lagu disukai, riwayat, dan daftar putar antar-perangkat.

## Memasang

1. Unduh file `.apk` dari halaman [Releases](https://github.com/samaacamm-lgtm/PlanarM/releases/latest).
2. Buka file itu dan izinkan pemasangan dari sumber tersebut bila diminta.

Sejak v0.5.2 nama paketnya `com.planarm.planar`. Kalau masih memakai v0.5.0, versi baru terpasang terpisah dan data lama tidak ikut pindah.

## Masalah yang umum

| Gejala | Penjelasan |
|---|---|
| "YouTube sedang memblokir akses dari jaringan ini" | YouTube menahan alamat IP jaringanmu (sering terjadi di data seluler). Ganti jaringan, pakai VPN, atau tunggu beberapa menit. |
| "Lirik di lagu ini tidak ada" | Video lagunya tidak punya subtitle di YouTube. |
| Lagu impor dari Spotify kurang tepat | Yang dipilih adalah hasil teratas pencarian YouTube untuk "judul artis". |
| Unduhan hilang setelah uninstall | Unduhan disimpan di folder milik aplikasi, bukan di folder Musik. |

## Membangun dari sumber

Butuh JDK 17 dan Android SDK (compileSdk 35).

```bash
git clone https://github.com/samaacamm-lgtm/PlanarM.git
cd PlanarM
./gradlew assembleDebug          # APK ada di app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # tes unit (satu tes menghubungi YouTube sungguhan)
```

**Login Google dan sinkron (opsional).** Berkas `app/google-services.json` di repo ini milik proyek Firebase PlanarM. Untuk fork, ganti dengan proyek Firebase-mu sendiri, aktifkan Google Sign-In dan Firestore, lalu pasang aturan di [`firestore.rules`](firestore.rules).

**Kunci tanda tangan (opsional).** Buat `keystore.properties` di akar proyek (tidak ikut ke git) berisi `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`. Tanpa itu, build memakai debug key.

## Merilis

Perbarui versi di `app/build.gradle.kts` dan isi [`RELEASE_NOTES.md`](RELEASE_NOTES.md) (baris pertama adalah codename), lalu push tag:

```bash
git tag v0.6.0
git push origin v0.6.0
```

Workflow **Release APK** akan membangun APK dan menerbitkan rilisnya. Kunci tanda tangan di CI dibaca dari secret `PLANARM_KEYSTORE_BASE64`, `PLANARM_KEYSTORE_PASSWORD`, dan `PLANARM_KEY_ALIAS`.

## Susunan kode

```
app/src/main/java/com/example/planarm/
├── data/      database Room, sinkron cloud, unduhan, lirik, impor Spotify
├── player/    ExoPlayer (Media3), resolusi audio YouTube, penanganan error
├── service/   layanan pemutaran di latar belakang
└── ui/        layar dan komponen Jetpack Compose
```

Dibuat dengan Jetpack Compose (Material 3), Media3, Room, Hilt, OkHttp, Coil, Haze, Firebase, dan [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0).

## Lisensi

PlanarM dirilis di bawah [GNU General Public License v3.0](LICENSE).

## Penafian

PlanarM tidak berafiliasi dengan YouTube, Google, atau Spotify. Gunakan untuk keperluan pribadi, dan patuhi ketentuan layanan serta hak cipta yang berlaku.
