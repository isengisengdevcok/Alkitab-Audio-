# Gendev Audio Bible — Cinematic Edition

> **Deskripsi Repositori GitHub (disarankan):**
> `Gendev Audio Bible — A 100% full-offline cinematic Indonesian Audio Bible app for Android featuring all 66 books embedded in SQLite, instant local id-ID TTS narration, 6 embedded orchestral background music tracks, Media3 sleep timer, and Google Gemini study assistant.`
>
> **Topics GitHub (disarankan):**
> `android`, `kotlin`, `jetpack-compose`, `material3`, `media3`, `exoplayer`, `room-sqlite`, `audio-bible`, `offline-tts`, `gemini-ai`, `firebase-ai-logic`, `offline-first`

---

## Ringkasan

**Gendev Audio Bible — Cinematic Edition (v1.1.0)** adalah aplikasi Audio Alkitab berbahasa Indonesia bergaya sinematik untuk Android dengan tema **Luxury Dark Sanctuary** (Material Design 3 & Material You), **100% Full Offline tanpa perlu mengunduh audio atau kitab**: 66 kitab (1.189 pasal) Alkitab *Terjemahan Baru (TB)* tertanam langsung di SQLite lokal, kartu **Ayat Acak Harian**, pembacaan **TTS Lokal Indonesia (`id-ID`) real-time** dengan pelafalan profesional, **6 musik pengiring orkestra (`.ogg`) yang tertanam langsung di APK** dengan *auto-ducking*, kontrol Media3 + timer tidur, serta asisten studi ayat **Google Gemini AI** (opsional saat online).

---

## Tangkapan Layar & Fitur Utama

<!-- AI-FEATURES-START -->
<!-- Generated automatically by scripts/update_ai_showcase.py (Codebase Auto-Scan) on 2026-12-04 09:31 UTC -->

### Tangkapan Layar & Pratinjau Fitur APK

| 1. Beranda & Ayat Acak Harian | 2. Pembaca Alkitab (66 Kitab TB) | 3. Audio Player & Timer Tidur |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01_beranda_home.jpg" width="240" alt="1. Beranda & Ayat Acak Harian" /> | <img src="docs/screenshots/02_alkitab_reader.jpg" width="240" alt="2. Pembaca Alkitab (66 Kitab TB)" /> | <img src="docs/screenshots/03_player_sleep_timer.jpg" width="240" alt="3. Audio Player & Timer Tidur" /> |

| 4. Pustaka 66 Kitab Offline | 5. Studio Suara TTS Lokal & Musik Tertanam | 6. AI Bible Assistant (Gemini) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04_offline_per_book.jpg" width="240" alt="4. Pustaka 66 Kitab Offline" /> | <img src="docs/screenshots/05_ai_audio_studio.jpg" width="240" alt="5. Studio Suara TTS Lokal & Musik Tertanam" /> | <img src="docs/screenshots/06_ai_assistant.jpg" width="240" alt="6. AI Bible Assistant (Gemini)" /> |

### Fitur Utama Terkini (Codebase Auto-Scan)

1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal**, plus strip 6 tema musik pengiring tertanam.
2. **100% Full Offline Tanpa Download — Pemutaran TTS Lokal Instan (`speakVerseAndAwait` + `playLiveChapter`)** — Narasi bahasa Indonesia langsung dibacakan real-time ayat demi ayat (<100 ms tanpa mengunduh atau membuat berkas WAV) untuk suara **Daniel** & **Ruth** dengan pelafalan profesional (*'Allah'*, *'Tuhan'*) via `IndonesianPronunciationHelper`.
3. **6 Musik Pengiring Sinematik Tertanam Langsung di APK (`assets/music/score_*.ogg`)** — 6 orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) tertanam permanen (~632 KB total) dan diputar instan via `ExoPlayer` lengkap dengan *auto-ducking* otomatis.
4. **Setelan Suara Live & Pratinjau Real-Time (`AiAudioStudioScreen`)** — Atur profil suara (Daniel/Ruth), gaya narasi, tempo, intonasi, jeda antarayat, volume, dan suasana musik latar langsung tanpa antrean proses file.
5. **66 Kitab Alkitab (1.189 Pasal TB) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab + pencarian ayat offline + navigasi baca/dengar 1 ketuk langsung siap dipakai sejak pemasangan APK.
6. **Timer Tidur Latar Belakang, WakeLock & Kontrol Audio Focus (`CinematicAudioController`)** — Timer 5–60 menit / *Akhir Pasal* dengan *fade-out* 5 detik dan opsi tutup aplikasi otomatis (`SleepTimerMode`) untuk pemutaran nyaman walau layar mati.
7. **AI Bible Assistant & Material Design 3 (7 Layar Utama)** — Studi konteks ayat bersama Gemini AI (terpisah dari teks Alkitab resmi) di `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*, *Light Parchment*, dan *Material You*.

_Terakhir disinkronkan otomatis: **2026-12-04 09:31 UTC** • Lihat detail arsitektur di [`docs/FEATURES_SHOWCASE.md`](docs/FEATURES_SHOWCASE.md)._
<!-- AI-FEATURES-END -->

---

## Catatan Transparansi Arsitektur & Batasan

- **Native Android (Kotlin + Jetpack Compose) vs Tauri v2:** Lingkungan build AI Studio Android menargetkan toolchain Native Android Gradle (`Kotlin`, `Jetpack Compose`, `Room SQLite`, `Media3 ExoPlayer`, `Firebase AI Logic`). Seluruh fitur inti diimplementasikan penuh secara Native Android agar cepat, stabil di latar belakang, dan langsung dapat di-build menjadi APK.
- **66 Kitab Alkitab & 6 Musik Pengiring Tertanam Permanen di APK:** Seluruh 66 kitab (1.189 pasal, 31.084 ayat) *Terjemahan Baru (TB)* tertanam sebagai `app/src/main/assets/bible_seed.json.gz` (diimpor otomatis ke Room SQLite pada peluncuran pertama dengan atribusi © **Lembaga Alkitab Indonesia 1974** / SABDA), dan ke-6 tema musik orkestra (`score_creation.ogg`, `score_worship.ogg`, `score_miracle.ogg`, `score_passion.ogg`, `score_victory.ogg`, `score_peace.ogg`, total ~632 KB) tertanam langsung di `app/src/main/assets/music/`.
- **Pemutaran TTS Lokal Real-Time Instan (Tanpa Download Audio):** Pemutaran pasal kini dibacakan langsung secara *real-time* ayat demi ayat melalui mesin **Android `TextToSpeech` (`id-ID`)** (`speakVerseAndAwait`) dengan pelafalan profesional (*Allah*, *Tuhan*, jeda tanda baca alami via `IndonesianPronunciationHelper`), sehingga langsung berbunyi (<100 ms) tanpa perlu mengunduh berkas WAV atau menunggu sintesis batch, sekaligus memutar musik pengiring tertanam melalui `ExoPlayer` dengan *auto-ducking*.

---

## Update APK Tanpa Menghapus Data Pengguna

Agar pembaruan APK berikutnya menimpa instalasi lama secara langsung (*in-place update*) dan **menjaga seluruh preferensi, setelan suara, serta riwayat bacaan**:
1. **Di sisi aplikasi (sudah aktif otomatis):** Room SQLite non-destruktif, `backup_rules.xml` & `data_extraction_rules.xml` melindungi database & preferensi DataStore, serta `versionCode` naik otomatis di setiap build GitHub Actions.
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
  - **100% Full Offline Tanpa Download Audio:** Menghapus kewajiban unduh/render file audio per kitab; pembacaan pasal langsung berjalan seketika lewat **Android TTS Lokal (`id-ID`)** real-time ayat demi ayat (`speakVerseAndAwait` + `playLiveChapter`) dengan pelafalan profesional (*Allah*, *Tuhan*, jeda alami).
  - **6 Musik Pengiring Tertanam Langsung di APK:** Seluruh musik latar (`score_creation.ogg` – `score_peace.ogg`) dibundel permanen di `assets/music/` (~632 KB total) dan diputar instan lewat `ExoPlayer` dengan *auto-ducking* tanpa render runtime.
  - **UI Modern, Setelan Suara Live & Ayat Acak Harian:** Tata letak Bento modern di Beranda lengkap dengan **Ayat Acak Harian**, strip 6 tema musik instan, **Studio Suara & Musik** live (Daniel/Ruth, tempo, intonasi, jeda, volume), dan **Pustaka 66 Kitab** full offline.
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
