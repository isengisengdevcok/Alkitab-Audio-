# Gendev Audio Bible — Cinematic Edition

> **Deskripsi Repositori GitHub (disarankan):**
> `Gendev Audio Bible — A cinematic AI-powered Indonesian Bible audio app for Android featuring offline SQLite sync, per-book batch audio download, orchestral background music, Media3 background playback, and Google Gemini AI integration.`
>
> **Topics GitHub (disarankan):**
> `android`, `kotlin`, `jetpack-compose`, `material3`, `media3`, `exoplayer`, `room-sqlite`, `audio-bible`, `alkitab-api`, `gemini-ai`, `firebase-ai-logic`, `offline-audio`

---

## Ringkasan

**Gendev Audio Bible — Cinematic Edition (v1.1.0)** adalah aplikasi Audio Alkitab berbahasa Indonesia bergaya sinematik untuk Android dengan tema **Luxury Dark Sanctuary** (Material Design 3 & Material You), 66 kitab (1.189 pasal) Alkitab *Terjemahan Baru (TB)* tertanam langsung di SQLite lokal, kartu **Ayat Acak Harian**, suara film ekspresif **Gemini AI Voice (`gemini-3.8-flash-tts`)** dengan pelafalan *"Allah"* yang jernih + cadangan TTS offline, 6 kategori musik pengiring orkestra **Studio V2 (32 kHz stereo)** dengan *auto-ducking*, pemutaran latar belakang Media3, serta integrasi **Google Gemini AI** melalui **Firebase AI Logic & App Check**.

---

## Tangkapan Layar & Fitur Utama

<!-- AI-FEATURES-START -->
<!-- Generated automatically by scripts/update_ai_showcase.py (Codebase Auto-Scan) on 2026-12-04 08:41 UTC -->

### Tangkapan Layar & Pratinjau Fitur APK

| 1. Beranda & Ayat Acak Harian | 2. Pembaca Alkitab (66 Kitab TB) | 3. Audio Player & Timer Tidur |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01_beranda_home.jpg" width="240" alt="1. Beranda & Ayat Acak Harian" /> | <img src="docs/screenshots/02_alkitab_reader.jpg" width="240" alt="2. Pembaca Alkitab (66 Kitab TB)" /> | <img src="docs/screenshots/03_player_sleep_timer.jpg" width="240" alt="3. Audio Player & Timer Tidur" /> |

| 4. Pustaka Offline & Unduh per Kitab | 5. AI Audio Studio (Film Voice & Musik V2) | 6. AI Bible Assistant (Gemini) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04_offline_per_book.jpg" width="240" alt="4. Pustaka Offline & Unduh per Kitab" /> | <img src="docs/screenshots/05_ai_audio_studio.jpg" width="240" alt="5. AI Audio Studio (Film Voice & Musik V2)" /> | <img src="docs/screenshots/06_ai_assistant.jpg" width="240" alt="6. AI Bible Assistant (Gemini)" /> |

### Fitur Utama Terkini (Codebase Auto-Scan)

1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal** dalam tata letak kartu Bento yang rapi serta adaptif.
2. **Suara Narator Film Gemini AI (`gemini-3.8-flash-tts`) + Pelafalan 'Allah' Jernih & Cadangan Offline** — Menyintesis narasi bergaya penceritaan film penuh perasaan untuk profil **Daniel (`Charon`)** & **Ruth (`Aoede`)** dengan artikulasi ejaan *'Allah'* Bahasa Indonesia yang tegas (`IndonesianPronunciationHelper`), serta fallback otomatis ke TTS Lokal `id-ID` saat offline.
3. **Musik Latar Sinematik Studio V2 (32 kHz Stereo Ensemble + Auto-Ducking)** — 6 kategori orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) dengan string ensemble hangat, piano/harp rubato, solo cello/flute, reverb aula sinema, dan peredupan suara otomatis saat narator berbicara.
4. **Unduh Audio Offline 1 Ketuk per Kitab di Latar Belakang (`BookAudioDownloadService`)** — Cukup pilih 1 kitab (mis. Kejadian, Mazmur, Matius, Yohanes) via Android Foreground Service (`dataSync`) + `WakeLock`, prefetch teks 4x paralel, serta 3x auto-retry.
5. **66 Kitab Alkitab (1.189 Pasal) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab Terjemahan Baru (TB) langsung tersedia offline di SQLite sejak pertama dibuka; pengguna cukup mengunduh **Audio Offline per Kitab**.
6. **Timer Tidur Latar Belakang, Pemutaran Media3 & Update APK Aman** — Timer 5–60 menit / *Akhir Pasal* dengan *fade-out* 5 detik dan tutup aplikasi otomatis (`SleepTimerMode`), kontrol layar kunci Media3, serta `reconcileOfflineAudioStorage` agar audio tidak hilang saat update menimpa APK.
7. **AI Bible Assistant & Material Design 3 (7 Layar Utama)** — Studi konteks ayat bersama Gemini AI (terpisah dari teks Alkitab resmi) di `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*, *Light Parchment*, dan *Material You*.

_Terakhir disinkronkan otomatis: **2026-12-04 08:41 UTC** • Lihat detail arsitektur di [`docs/FEATURES_SHOWCASE.md`](docs/FEATURES_SHOWCASE.md)._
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

## Unduh APK & Riwayat Pembaruan Terbaru

- **Unduh APK Siap Pasang:** Tersedia otomatis pada halaman **GitHub Releases** (`Gendev-Audio-Bible-*-release.apk` & `Gendev-Audio-Bible-*-debug.apk`) yang dibangun oleh `.github/workflows/android-release.yml`.
- **Pembaruan v1.1.0 (2026-12-04):**
  - **UI Modern & Ayat Acak Harian:** Tata letak Bento modern di Beranda lengkap dengan kartu **Ayat Acak Harian** (*Acak*, *Salin*, *Dengar Ayat*, *Baca Pasal*), kotak metrik penyimpanan seimbang di Pustaka Offline, dan penyempurnaan adaptif layar lebar.
  - **Suara Narator Film Gemini AI + Pelafalan "Allah" Jernih:** Integrasi `gemini-3.8-flash-tts` (`Charon` untuk Daniel & `Aoede` untuk Ruth) dengan arahan penghayatan penceritaan film dan cadangan otomatis TTS offline `id-ID`.
  - **Musik Latar Sinematik Studio V2:** Sintesis stereo 32 kHz dengan string ensemble hangat, piano/harp ekspresif, solo cello/flute, reverb aula sinema, dan *auto-ducking*.
  - **66 Kitab Alkitab Tertanam di APK:** Seluruh 1.189 pasal TB otomatis masuk ke Room SQLite tanpa perlu unduh teks manual.
- Lihat riwayat lengkap perubahan pada [`CHANGELOG.md`](CHANGELOG.md).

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
