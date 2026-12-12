# Fati-X Voice

Aplikasi Android Text to Speech (Kotlin, Jetpack Compose, Material 3) dengan mode **Online (suara AI)** dan **Offline (Android TextToSpeech)**.
Package: `com.fatix.voice` · minSdk 26 · Antarmuka Bahasa Indonesia · Tema Dark Premium.

## Fitur
- Editor teks, tempel, hapus, penghitung karakter (maks 50.000), indikator proses, tombol Batal.
- Pemutar (Media3): Putar / Jeda / Lanjutkan / Stop, progress, durasi.
- Teks panjang dipecah otomatis per kalimat, lalu audionya digabung berurutan.
- Speed 0.5–2.0x, Pitch 0.5–2.0, Volume 0–100%.
- Suara pilihan diingat per bahasa dan per mode (Online/Offline).
- Pilihan suara + pratinjau (online: katalog Google; offline: suara terpasang di perangkat).
- Riwayat (Room), putar ulang, bagikan, simpan, hapus satuan/semua (dengan konfirmasi).
- Dokumen: impor TXT dan PDF berisi teks (PDFBox-Android), kirim ke editor atau langsung dikonversi.
- Ekspor **WAV** dan **M4A (AAC)** lewat Storage Access Framework. **MP3 tidak tersedia** (Android tidak punya encoder MP3 bawaan).

## Arsitektur
`tts/TtsProvider` adalah antarmuka provider. Implementasi: `GoogleCloudProvider` (online) dan `AndroidTtsProvider` (offline).
Menambah provider baru (mis. Azure, ElevenLabs) = buat kelas baru dan pilih di `TtsRepository`. UI tidak berubah.

## Konfigurasi layanan online
Provider bawaan: **Google Cloud Text-to-Speech** (ada kuota gratis bulanan, terbatas, dan bisa berubah. Cek halaman harga Google; tidak ada jaminan gratis tanpa batas).
Pilih salah satu:
1. **API Key langsung (sederhana, untuk pemakaian pribadi):** aktifkan *Cloud Text-to-Speech API* di Google Cloud, buat API Key (batasi ke API tersebut), lalu isi di **Pengaturan → Layanan online**. Kunci disimpan hanya di perangkat, tidak ada di source code/repo, dan `allowBackup=false`.
2. **Proxy (disarankan untuk dibagikan ke banyak orang):** buat endpoint `POST {URL}/v1/text:synthesize` yang meneruskan body ke Google dengan menambahkan API Key di server. Isi URL itu di Pengaturan, atau simpan sebagai GitHub Secret `TTS_PROXY_URL` agar jadi default saat build (URL bukan rahasia; **jangan** taruh API Key di Secrets untuk di-bake ke APK).

Jika belum dikonfigurasi, aplikasi menampilkan petunjuk dan tombol menuju Pengaturan. Mode Offline tetap berfungsi.
Privasi: pada mode Online, teks dikirim ke penyedia (Google atau proxy Anda). Mode Offline tidak memakai jaringan sama sekali.

## Mode offline
Memakai mesin TTS bawaan perangkat. Jika paket bahasa Indonesia belum ada, aplikasi menampilkan pesan dan tombol **Pasang data suara**. Kualitas bergantung mesin/perangkat dan umumnya tidak setara suara AI online.

## Build lokal
JDK 17 + Android Studio (Koala+). Buka folder ini, tunggu sync, jalankan **app**. Atau: `./gradlew testDebugUnitTest assembleDebug` → `app/build/outputs/apk/debug/`.

## Build APK lewat GitHub Actions
1. Buat repo GitHub, push seluruh isi folder ini ke branch `main`.
2. Tab **Actions → Build Debug APK** berjalan otomatis (atau *Run workflow*).
3. Unduh APK dari **Artifacts → FatiX-Voice-debug-apk**.

### APK Release (opsional)
Buat keystore sendiri (jangan di-commit), lalu isi GitHub Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Jalankan workflow **Build Release APK (signed)**.

## Ikon dan logo
Ikon launcher dan logo di aplikasi memakai gambar logo Fati-X Voice (`res/drawable-nodpi/logo_fatix.png`, foreground adaptive `ic_launcher_foreground_img.png`). Ikon Play Store 512px ada di `store/play_store_icon_512.png`.

## Ikon (lama)
Ikon adaptif (vektor waveform Navy/Biru/Cyan/Ungu) ada di `res/mipmap-anydpi-v26` dan `res/drawable/ic_launcher_foreground.xml`.
Untuk memakai logo resmi Anda: Android Studio → *New → Image Asset* dan pilih file logo.

## Catatan
- Nama suara online mengikuti katalog Google dan dapat berubah. Daftar ada di `tts/Models.kt`.
- Volume diterapkan pada pemutar, pitch online dikonversi ke semitone, pitch offline sesuai kemampuan mesin TTS.

## Dokumentasi tambahan
- `docs/ONLINE_SETUP.md`: langkah mengaktifkan mode Online.
- `docs/RELEASE.md` dan `tools/make-keystore.sh`: APK Release bertanda tangan.
