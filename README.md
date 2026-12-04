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
<!-- Generated automatically by scripts/update_ai_showcase.py (Codebase Auto-Scan) on 2026-12-04 08:19 UTC -->

### Tangkapan Layar & Pratinjau Fitur APK

| 1. Tampilan Awal UI (Beranda) | 2. Pembaca Alkitab (66 Kitab TB) | 3. Audio Player & Timer Tidur |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01_beranda_home.jpg" width="240" alt="1. Tampilan Awal UI (Beranda)" /> | <img src="docs/screenshots/02_alkitab_reader.jpg" width="240" alt="2. Pembaca Alkitab (66 Kitab TB)" /> | <img src="docs/screenshots/03_player_sleep_timer.jpg" width="240" alt="3. Audio Player & Timer Tidur" /> |

| 4. Unduh Audio 1 Ketuk per Kitab | 5. AI Audio Studio & 6 Musik | 6. AI Bible Assistant (Gemini) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04_offline_per_book.jpg" width="240" alt="4. Unduh Audio 1 Ketuk per Kitab" /> | <img src="docs/screenshots/05_ai_audio_studio.jpg" width="240" alt="5. AI Audio Studio & 6 Musik" /> | <img src="docs/screenshots/06_ai_assistant.jpg" width="240" alt="6. AI Bible Assistant (Gemini)" /> |

### Fitur Utama Terkini (Codebase Auto-Scan)

1. **Unduh Audio Offline 1 Ketuk per Kitab di Latar Belakang (`BookAudioDownloadService`)** — Cukup pilih 1 kitab (mis. Kejadian, Mazmur, Matius, Yohanes) tanpa klik per pasal. Menggunakan Android Foreground Service (`dataSync`) + `WakeLock`, prefetch teks 4x paralel, suara TTS lokal prioritas utama, serta timeout 60 detik & 3x auto-retry agar cepat dan tidak mudah putus walau layar mati.
2. **Timer Tidur Latar Belakang & Tutup Aplikasi Otomatis (`SleepTimerMode`)** — Atur durasi 5–60 menit atau *Akhir Pasal* saat mendengarkan di latar belakang. Audio meredup halus (*fade-out* 5 detik terakhir), posisi ayat tersimpan otomatis, lalu layanan media dan aplikasi dapat ditutup otomatis.
3. **Update APK Aman Tanpa Menghapus Audio Offline** — Database SQLite Room non-destruktif, aturan `backup_rules` & `data_extraction_rules`, `versionCode` naik otomatis di CI, dan pemulihan indeks otomatis (`reconcileOfflineAudioStorage`) menjaga seluruh audio & teks offline tetap utuh saat memperbarui APK.
4. **66 Kitab Alkitab (1.189 Pasal) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab Terjemahan Baru (TB) sudah tertanam langsung ke SQLite saat peluncuran pertama tanpa perlu mengunduh teks manual; pengguna cukup mengunduh **Audio Offline per Kitab**.
5. **6 Kategori Musik Latar Sinematik Bebas Royalti + Auto-Ducking** — *Creation, Worship, Miracle, Passion, Victory, Peace* dengan volume narator & musik independen, fade-in/out mulus, serta peredupan otomatis saat narator berbicara.
6. **AI Audio Studio & AI Bible Assistant (Google Gemini via Firebase AI Logic)** — 2 narator Indonesia (*Daniel* & *Ruth*), arahan ekspresi sinematik, paket audio kurasi AI, serta tanya-jawab konteks ayat yang memisahkan teks Alkitab resmi dari refleksi AI.
7. **Antarmuka Material Design 3 / Material You (7 Layar Utama)** — Mencakup `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*.

_Terakhir disinkronkan otomatis: **2026-12-04 08:19 UTC** • Lihat detail arsitektur di [`docs/FEATURES_SHOWCASE.md`](docs/FEATURES_SHOWCASE.md)._
<!-- AI-FEATURES-END -->

---

## Catatan Transparansi Arsitektur & Batasan

- **Native Android (Kotlin + Jetpack Compose) vs Tauri v2:** Lingkungan build AI Studio Android menargetkan toolchain Native Android Gradle (`Kotlin`, `Jetpack Compose`, `Room SQLite`, `Media3 ExoPlayer`, `Firebase AI Logic`). Seluruh fitur inti diimplementasikan penuh secara Native Android agar cepat, stabil di latar belakang, dan langsung dapat di-build menjadi APK.
- **Teks Alkitab Offline Tertanam di APK:** Seluruh 66 kitab (1.189 pasal, 31.084 ayat) *Terjemahan Baru (TB)* tertanam langsung sebagai paket terkompresi di `app/src/main/assets/bible_seed.json.gz` (diimpor otomatis ke SQLite pada peluncuran pertama atas izin pemilik proyek dengan atribusi © **Lembaga Alkitab Indonesia 1974** / SABDA). Pengguna dapat membaca & mencari seluruh Alkitab secara offline seketika, dan hanya perlu mengunduh **Audio per Kitab** sesuai kebutuhan.
- **Suara Narator Film Gemini AI + Cadangan TTS Offline:** Saat online dalam Mode Google AI, narasi Alkitab disintesis menggunakan **Gemini AI Voice (`gemini-3.8-flash-tts` / failover `gemini-3.8-flash-lite-tts`)** dengan suara sinematik **Daniel (`Charon`)** & **Ruth (`Aoede`)**, arahan `SpeechMetadata` penuh perasaan, serta artikulasi ejaan **"Allah"** Bahasa Indonesia yang jernih dan takzim. Jika offline atau kuota habis, aplikasi otomatis beralih ke **TTS Lokal Indonesia (`id-ID`)** di perangkat. Musik latar V2 kini menggunakan ensemble string hangat, piano/harp ekspresif, solo cello/flute, serta reverb aula sinema (*32 kHz stereo*).

---

## Update APK Tanpa Menghapus Data Audio Lama

Agar pembaruan APK berikutnya menimpa instalasi lama secara langsung (*in-place update*) dan **tidak menghapus audio offline yang sudah diunduh**:
1. **Di sisi aplikasi (sudah aktif otomatis):** Room SQLite non-destruktif, `backup_rules.xml` & `data_extraction_rules.xml` melindungi database dan folder `audio_chapters`, `reconcileOfflineAudioStorage()` memulihkan indeks audio lokal saat aplikasi dibuka, serta `versionCode` naik otomatis di setiap build GitHub Actions.
2. **Pembaruan langsung dengan Debug APK (otomatis konsisten):** Berkas `Gendev-Audio-Bible-*-debug.apk` selalu ditandatangani dengan kunci debug konsisten dari `debug.keystore.base64`, sehingga dapat langsung diperbarui menimpa versi sebelumnya tanpa perlu mengatur secret apa pun.
3. **Pembaruan langsung dengan Release APK (via GitHub Secrets atau Workflow Otomatis):** File `.env` / panel Secrets di Google AI Studio tidak ikut terunggah ke GitHub demi keamanan (diabaikan oleh `.gitignore`). Agar **Release APK** selalu memakai sertifikat rilis permanen antar-build CI:
   - **Cara Otomatis di GitHub:** Tambahkan 1 Fine-grained PAT bernama `GH_SECRETS_TOKEN` (izin **Secrets: Read and write** & **Actions: Read and write**) di GitHub Secrets, lalu jalankan workflow **Actions -> Auto-Setup Permanent Release Signing Secrets**. Workflow akan membuat keystore di memori runner, menyimpan ke-3 secret (`ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_PASSWORD`) ke GitHub Secrets tanpa menyimpan berkas `.jks` di repositori, lalu langsung memicu build Release APK.
   - **Cara Manual:** Isi langsung ke-3 secret tersebut di **Repository Settings -> Secrets and variables -> Actions**.
   *(Jika belum diisi, GitHub Actions tetap otomatis membangun Release APK `*-release-ci-signed.apk` untuk diuji, sementara untuk update menimpa langsung tanpa uninstall sementara bisa memakai **Debug APK**.)*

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
