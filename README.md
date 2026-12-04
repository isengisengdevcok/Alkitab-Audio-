# Gendev Audio Bible — Cinematic Edition

> **Deskripsi Repositori GitHub (disarankan):**
> `Gendev Audio Bible — A cinematic AI-powered Indonesian Bible audio app for Android featuring offline SQLite sync, per-book batch audio download, orchestral background music, Media3 background playback, and Google Gemini AI integration.`
>
> **Topics GitHub (disarankan):**
> `android`, `kotlin`, `jetpack-compose`, `material3`, `media3`, `exoplayer`, `room-sqlite`, `audio-bible`, `alkitab-api`, `gemini-ai`, `firebase-ai-logic`, `offline-audio`

---

## Ringkasan

**Gendev Audio Bible — Cinematic Edition** adalah aplikasi Audio Alkitab berbahasa Indonesia bergaya sinematik untuk Android dengan tema **Luxury Dark Sanctuary** (Material Design 3 & Material You), penyimpanan lokal SQLite (Room), pemutaran audio latar belakang (Media3 `MediaSessionService`), 6 kategori musik latar instrumental bebas royalti dengan *auto-ducking*, serta integrasi **Google Gemini AI** melalui **Firebase AI Logic & App Check**.

---

## Fitur Utama yang Benar-Benar Diimplementasikan

1. **Integrasi Sumber Alkitab (`sonnylazuardi/alkitab-api` & SABDA)**
   - Mendukung endpoint GraphQL self-hosted `sonnylazuardi/alkitab-api` (`passages(version, book, chapter) { verses { verse type content } }`) serta parser langsung ke sumber hulu yang sama (`https://alkitab.mobi/<version>/<bookAbbr>/<chapter>/`).
   - Terjemahan utama **Terjemahan Baru (TB)**, plus pilihan **TL**, **BIS**, dan **FAYH**.
   - **Sinkronisasi SQLite Lokal (Room):** unduh 1 pasal, 1 kitab penuh (mis. Kejadian 1–50), Perjanjian Baru/Lama, atau seluruh 1.189 pasal, lengkap dengan progres live, pencegahan unduhan ganda, checkpoint **jeda & lanjutkan** saat koneksi terputus, dan pencarian ayat offline.
   - Teks Alkitab dipertahankan **verbatim** — AI tidak pernah menciptakan atau mengubah teks Alkitab.

2. **AI Audio Studio & Unduh Audio Offline Cerdas**
   - **2 Profil Narator Bahasa Indonesia:** *Daniel (Pria Dewasa — Hangat & Berwibawa)* dan *Ruth (Wanita Dewasa — Lembut & Penuh Penghayatan)*.
   - **Pengaturan Lengkap:** Gaya narasi (*Sinematik Film, Khidmat & Doa, Kisah Hangat, Dramatis & Agung, Lembut & Tenang*), tempo, intonasi, jeda antarayat, volume narator, dan pratinjau suara instan.
   - **Unduh Audio Fleksibel untuk Offline:**
     - Unduh **1 Pasal** langsung dari Reader atau Studio.
     - Unduh **Audio 1 Kitab Penuh** sekaligus (misalnya seluruh Kitab Kejadian pasal 1–50 atau Yohanes 1–21) dengan progres per pasal, lewati pasal yang sudah ada, dan tombol Jeda.
     - **Smart Offline Prefetch:** otomatis menyiapkan audio pasal berikutnya di latar belakang saat Anda sedang mendengarkan.
     - **Paket Audio Cerdas Kurasi Gemini AI:** memilih 3–4 pasal sesuai tema rohani lalu otomatis mengunduh teks & menghasilkan berkas audio offline.
   - Penggabungan segmen WAV terurut per ayat (`WavAudioMerger`) dengan metadata timestamp milidetik untuk sorotan ayat real-time.
   - **Mode Google AI & Mode AI Lokal (Offline):** dilengkapi diagnostik RAM, penyimpanan, Android SDK, serta ketersediaan paket suara Bahasa Indonesia (`id-ID`) lokal secara transparan.

3. **Sistem Musik Latar Sinematik (100% Orisinal & Bebas Royalti)**
   - 6 kategori instrumental stereo PCM WAV yang disintesis secara lokal dan mulus tanpa putus (*seamless loop*): **Creation**, **Worship**, **Miracle**, **Passion**, **Victory**, **Peace**, plus opsi **Tanpa Musik**.
   - **Auto-Ducking Otomatis** saat narator berbicara dan naik halus pada jeda antarayat, fade-in/fade-out, volume narator & musik independen, serta pengaturan per pasal.

4. **Cinematic Audio Player Profesional (Media3 / ExoPlayer)**
   - Background playback stabil melalui `MediaSessionService` (`foregroundServiceType="mediaPlayback"`).
   - Kontrol layar kunci, notifikasi media Android, serta dukungan tombol Bluetooth & headset (otomatis jeda jika headset terlepas).
   - Navigasi per ayat, ulang ayat/pasal, kecepatan 0.75x–1.5x, simpan posisi terakhir otomatis, dan lanjut otomatis ke pasal berikutnya.

5. **AI Bible Assistant (Google Gemini via Firebase AI Logic)**
   - Streaming respons menggunakan `gemini-4-hydrogen` (`ThinkingLevel.LOW`) dengan failover otomatis ke `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).
   - Menjelaskan konteks ayat, merangkum pasal, mencari ayat berdasarkan topik, menyarankan gaya narasi & musik, memeriksa pengucapan nama Alkitab, dan mendeteksi potensi kendala ritme audio.
   - Selalu memisahkan secara tegas antara **Referensi Teks Alkitab Resmi** dan **Refleksi/Interpretasi AI**, serta tetap terpisah dari fitur baca & putar Alkitab offline.

6. **7 Halaman Inti Material Design 3 / Material You**
   - `Home`, `Bible Reader`, `Cinematic Audio Player`, `AI Audio Studio`, `Offline Library`, `AI Bible Assistant`, dan `Settings`.

---

## Catatan Transparansi Arsitektur & Batasan

- **Native Android (Kotlin + Jetpack Compose) vs Tauri v2:** Lingkungan build AI Studio Android saat ini menargetkan toolchain Native Android Gradle (`Kotlin`, `Jetpack Compose`, `Room SQLite`, `Media3 ExoPlayer`, `Firebase AI Logic`) dan tidak menyediakan runtime Tauri v2 / Cargo / Android NDK di container preview. Agar aplikasi **benar-benar dapat di-build, diuji, dan dijalankan langsung sebagai APK Android profesional tanpa mockup**, seluruh fitur inti diimplementasikan secara penuh dalam arsitektur Native Android modern.
- **Kualitas Suara TTS:** Sintesis berkas WAV lokal memanfaatkan mesin Text-to-Speech Bahasa Indonesia pada perangkat Android (`id-ID`) dipadukan dengan arahan ekspresi, tempo, dan jeda dari Gemini AI. Kualitas suara sangat bergantung pada paket suara Bahasa Indonesia (Google Speech Services) yang terpasang di perangkat pengguna. Model TTS neural lokal eksternal (mis. Piper/ONNX) didokumentasikan pada arsitektur diagnostik dan tidak dibundel di dalam APK agar ukuran APK tetap ramping.
- **Push GitHub & Release:** Lingkungan agen ini tidak memiliki kredensial GitHub pribadi Anda. Seluruh kode sumber, dokumentasi, dan workflow `.github/workflows/android-release.yml` telah disiapkan lengkap; gunakan menu **Push to GitHub** di AI Studio lalu buat tag `v1.0.0` untuk memicu rilis APK otomatis di GitHub Releases.

---

## Persyaratan Pengembangan & Cara Build Lokal

- **JDK:** 17 atau 21 (Temurin disarankan)
- **Android SDK:** Compile SDK 36, Min SDK 24 (Android 7.0+)
- **Gradle:** 9.1.0+

```bash
# 1. Jalankan unit test JVM
gradle :app:testDebugUnitTest

# 2. Build Debug APK
gradle :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# 3. Build Release APK (membutuhkan keystore & environment variables)
export KEYSTORE_PATH=/path/ke/my-upload-key.jks
export STORE_PASSWORD=***
export KEY_PASSWORD=***
gradle :app:assembleRelease
```

---

## Otomatisasi GitHub Actions & Unduh APK dari Releases

Workflow berada di `.github/workflows/android-release.yml` dan otomatis menjalankan unit test, build APK, serta mempublikasikan berkas `.apk` langsung ke **GitHub Releases** pada:
- Push ke branch `main` atau `master` (otomatis memperbarui release `latest`)
- Pembuatan tag versi `v*` (contoh: `git tag v1.0.0 && git push origin v1.0.0`)
- Pemicu manual via tab **Actions -> Run workflow** (opsional mengisi label versi seperti `v1.0.0`)

### Mengaktifkan Signed Release APK di GitHub Secrets
Tambahkan 3 secret berikut pada **Repository Settings -> Secrets and variables -> Actions**:
- `ANDROID_KEYSTORE_BASE64`: hasil `base64 -w 0 my-upload-key.jks`
- `ANDROID_STORE_PASSWORD`: password keystore
- `ANDROID_KEY_PASSWORD`: password key alias `upload`

Jika secret signing belum diisi, workflow tetap berhasil menjalankan unit test dan mengunggah **Debug APK** langsung ke **GitHub Releases** serta **Actions Artifacts** secara transparan tanpa memalsukan tanda tangan release.

---

## Sumber Alkitab, Atribusi & Lisensi

- **Kode Sumber Aplikasi:** Lisensi MIT (lihat `LICENSE`).
- **Referensi API Alkitab:** [sonnylazuardi/alkitab-api](https://github.com/sonnylazuardi/alkitab-api) (Lisensi MIT untuk kode API).
- **Sumber Data Teks:** Alkitab Mobile SABDA (`alkitab.mobi` — Yayasan Lembaga SABDA / YLSA).
- **Hak Cipta Teks Alkitab:** Teks *Terjemahan Baru (TB)* merupakan hak cipta © **Lembaga Alkitab Indonesia (LAI) 1974**. Lisensi MIT pada kode sumber aplikasi ini **tidak** memberikan hak distribusi ulang atas teks Alkitab berhak cipta; aplikasi mengunduh teks sesuai permintaan pengguna untuk pembacaan dan studi pribadi.
- **Musik Latar:** Dihasilkan secara prosedural pada perangkat (`CinematicMusicSynthesizer.kt`) — 100% orisinal dan bebas royalti.

---

## Dokumentasi Lanjutan
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Arsitektur aplikasi & alur audio dual-track
- [`docs/ALKITAB_API.md`](docs/ALKITAB_API.md) — Integrasi `sonnylazuardi/alkitab-api` & sinkronisasi SQLite
- [`docs/GOOGLE_AI_CONFIG.md`](docs/GOOGLE_AI_CONFIG.md) — Keamanan Firebase AI Logic & App Check
- [`docs/BUILD_ANDROID.md`](docs/BUILD_ANDROID.md) — Panduan build Android & signing APK
