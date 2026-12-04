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

## Tangkapan Layar & Fitur Utama

<!-- AI-FEATURES-START -->
<!-- Generated automatically by scripts/update_ai_showcase.py (Codebase Auto-Scan) on 2026-12-04 05:50 UTC -->

### Tangkapan Layar & Pratinjau Fitur APK

| Cinematic Audio Player & Timer Tidur | Unduh Audio 1 Ketuk per Kitab (Latar Belakang) | AI Audio Studio & 6 Musik Sinematik |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01_player_sleep_timer.jpg" width="240" alt="Cinematic Audio Player & Timer Tidur" /> | <img src="docs/screenshots/02_offline_per_book.jpg" width="240" alt="Unduh Audio 1 Ketuk per Kitab (Latar Belakang)" /> | <img src="docs/screenshots/03_ai_audio_studio.jpg" width="240" alt="AI Audio Studio & 6 Musik Sinematik" /> |

### Fitur Utama Terkini (Codebase Auto-Scan)

1. **Unduh Audio Offline 1 Ketuk per Kitab di Latar Belakang (`BookAudioDownloadService`)** — Cukup pilih 1 kitab (mis. Kejadian, Mazmur, Matius, Yohanes) tanpa klik per pasal. Menggunakan Android Foreground Service (`dataSync`) + `WakeLock`, prefetch teks 4x paralel, suara TTS lokal prioritas utama, serta timeout 60 detik & 3x auto-retry agar cepat dan tidak mudah putus walau layar mati.
2. **Timer Tidur Latar Belakang & Tutup Aplikasi Otomatis (`SleepTimerMode`)** — Atur durasi 5–60 menit atau *Akhir Pasal* saat mendengarkan di latar belakang. Audio meredup halus (*fade-out* 5 detik terakhir), posisi ayat tersimpan otomatis, lalu layanan media dan aplikasi dapat ditutup otomatis.
3. **Update APK Aman Tanpa Menghapus Audio Offline** — Database SQLite Room non-destruktif, aturan `backup_rules` & `data_extraction_rules`, `versionCode` naik otomatis di CI, dan pemulihan indeks otomatis (`reconcileOfflineAudioStorage`) menjaga seluruh audio & teks offline tetap utuh saat memperbarui APK.
4. **Integrasi Sumber Alkitab (`sonnylazuardi/alkitab-api` & SABDA + Dukungan `bible_seed.json`)** — Mempertahankan teks Terjemahan Baru (TB) secara verbatim tanpa diubah AI, otomatis menyimpan teks pasal di SQLite saat dibaca/diunduh, serta mendukung auto-impor paket `assets/bible_seed.json` jika tersedia.
5. **6 Kategori Musik Latar Sinematik Bebas Royalti + Auto-Ducking** — *Creation, Worship, Miracle, Passion, Victory, Peace* dengan volume narator & musik independen, fade-in/out mulus, serta peredupan otomatis saat narator berbicara.
6. **AI Audio Studio & AI Bible Assistant (Google Gemini via Firebase AI Logic)** — 2 narator Indonesia (*Daniel* & *Ruth*), arahan ekspresi sinematik, paket audio kurasi AI, serta tanya-jawab konteks ayat yang memisahkan teks Alkitab resmi dari refleksi AI.
7. **Antarmuka Material Design 3 / Material You (7 Layar Utama)** — Mencakup `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*.

_Terakhir disinkronkan otomatis: **2026-12-04 05:50 UTC** • Lihat detail arsitektur di [`docs/FEATURES_SHOWCASE.md`](docs/FEATURES_SHOWCASE.md)._
<!-- AI-FEATURES-END -->

---

## Catatan Transparansi Arsitektur & Batasan

- **Native Android (Kotlin + Jetpack Compose) vs Tauri v2:** Lingkungan build AI Studio Android menargetkan toolchain Native Android Gradle (`Kotlin`, `Jetpack Compose`, `Room SQLite`, `Media3 ExoPlayer`, `Firebase AI Logic`). Seluruh fitur inti diimplementasikan penuh secara Native Android agar cepat, stabil di latar belakang, dan langsung dapat di-build menjadi APK.
- **Teks Alkitab Offline & Hak Cipta:** Teks resmi *Terjemahan Baru (TB)* merupakan hak cipta © **Lembaga Alkitab Indonesia (LAI) 1974**, sehingga tidak dibundel secara ilegal di dalam repositori publik. Aplikasi otomatis mengambil & menyimpan teks pasal secara paralel ke SQLite saat dibaca atau saat mengunduh audio kitab (sehingga pengguna cukup fokus memilih **Audio per Kitab**), dan mendukung auto-impor paket `app/src/main/assets/bible_seed.json` pada peluncuran pertama jika Anda menempatkan dataset berlisensi/domain publik milik sendiri.
- **Kualitas & Kecepatan Suara TTS:** Sintesis audio memprioritaskan paket suara Bahasa Indonesia (`id-ID`) lokal/offline perangkat agar cepat dan anti-timeout (timeout 60 detik + 3x retry otomatis), berjalan di latar belakang via `BookAudioDownloadService`.

---

## Update APK Tanpa Menghapus Data Audio Lama

Agar pembaruan APK berikutnya menimpa instalasi lama secara langsung (*in-place update*) dan **tidak menghapus audio offline yang sudah diunduh**:
1. **Di sisi aplikasi (sudah aktif otomatis):** Room SQLite non-destruktif, `backup_rules.xml` & `data_extraction_rules.xml` melindungi database dan folder `audio_chapters`, `reconcileOfflineAudioStorage()` memulihkan indeks audio lokal saat aplikasi dibuka, serta `versionCode` naik otomatis di setiap build GitHub Actions.
2. **Di sisi GitHub Secrets (wajib untuk tanda tangan permanen):** Android hanya mengizinkan update tanpa uninstall jika tanda tangan APK lama & baru identik. Tambahkan 3 secret berikut di **Repository Settings -> Secrets and variables -> Actions**:
   - `ANDROID_KEYSTORE_BASE64`: hasil `base64 -w 0 my-upload-key.jks`
   - `ANDROID_STORE_PASSWORD`: password keystore
   - `ANDROID_KEY_PASSWORD`: password key alias `upload`
   *(Opsional: tambahkan `ANDROID_DEBUG_KEYSTORE_BASE64` jika ingin Debug APK juga konsisten antar-build CI.)*

---

## Otomatisasi GitHub Actions (APK Release & AI Docs Showcase)

1. **Build & Release APK Otomatis (`.github/workflows/android-release.yml`):**
   - Berjalan otomatis pada push ke `main`/`master`, tag `v*`, dan manual via **Actions -> Run workflow**.
   - Selalu membangun **2 APK sekaligus (Debug APK & Release APK)** dan mengunggahnya langsung ke **GitHub Releases** & **Actions Artifacts**.
2. **Pembaruan Otomatis Fitur & Screenshot oleh AI (`.github/workflows/ai-docs-showcase.yml`):**
   - Berjalan otomatis setiap ada perubahan kode di `app/src/**` (atau manual via **Actions -> AI Feature Showcase & Screenshot Auto-Updater**).
   - Menjalankan `scripts/update_ai_showcase.py`: jika secret `GEMINI_API_KEY` diisi di GitHub Secrets, **Google Gemini AI** otomatis memperbarui ringkasan fitur terbaru pada `README.md`, `docs/FEATURES_SHOWCASE.md`, serta dapat menyegarkan visual showcase saat opsi `regenerate_images` diaktifkan. Tanpa secret pun, skrip tetap berjalan dalam mode *Codebase Auto-Scan* tanpa error.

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
