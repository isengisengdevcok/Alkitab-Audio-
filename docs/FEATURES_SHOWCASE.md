# Gendev Audio Bible — AI Feature & Screenshot Showcase

> Diperbarui otomatis pada **2026-12-04 09:04 UTC** melalui mode **Codebase Auto-Scan**.

## Ringkasan Fitur Terkini

1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal** dalam tata letak kartu Bento yang rapi serta adaptif.
2. **Narator TTS Lokal Indonesia + Pelafalan Profesional & Mastering Vokal Jernih** — Menyintesis narasi 100% offline lewat Android `TextToSpeech` `id-ID` untuk profil **Daniel** & **Ruth** dengan normalisasi pelafalan ejaan *'Allah'*, *'Tuhan'*, serta jeda narasi alami (`IndonesianPronunciationHelper`) plus filter kejernihan vokal ~3 kHz (`WavAudioMerger`).
3. **Musik Latar Sinematik Studio V3 (Stereo Ensemble + Mutex Anti-Error + Auto-Ducking)** — 6 kategori orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) dengan validasi header WAV ketat, pemulihan error `ExoPlayer`, reverb aula sinema, serta peredupan otomatis saat narator berbicara.
4. **Unduh Audio Offline 1 Ketuk per Kitab di Latar Belakang (`BookAudioDownloadService`)** — Cukup pilih 1 kitab (mis. Kejadian, Mazmur, Matius, Yohanes) via Android Foreground Service (`dataSync`) + `WakeLock`, prefetch teks 4x paralel, serta 3x auto-retry.
5. **66 Kitab Alkitab (1.189 Pasal) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab Terjemahan Baru (TB) langsung tersedia offline di SQLite sejak pertama dibuka; pengguna cukup mengunduh **Audio Offline per Kitab**.
6. **Timer Tidur Latar Belakang, Pemutaran Media3 & Update APK Aman** — Timer 5–60 menit / *Akhir Pasal* dengan *fade-out* 5 detik dan tutup aplikasi otomatis (`SleepTimerMode`), kontrol layar kunci Media3, serta `reconcileOfflineAudioStorage` agar audio tidak hilang saat update menimpa APK.
7. **AI Bible Assistant & Material Design 3 (7 Layar Utama)** — Studi konteks ayat bersama Gemini AI (terpisah dari teks Alkitab resmi) di `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*, *Light Parchment*, dan *Material You*.

## Galeri Tangkapan Layar

- [`01_beranda_home.jpg`](screenshots/01_beranda_home.jpg)
- [`02_alkitab_reader.jpg`](screenshots/02_alkitab_reader.jpg)
- [`03_player_sleep_timer.jpg`](screenshots/03_player_sleep_timer.jpg)
- [`04_offline_per_book.jpg`](screenshots/04_offline_per_book.jpg)
- [`05_ai_audio_studio.jpg`](screenshots/05_ai_audio_studio.jpg)
- [`06_ai_assistant.jpg`](screenshots/06_ai_assistant.jpg)

## Inventaris Modul Android Aktif
- **Layar Compose (7):** `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen`
- **Modul Audio (7):** `BiblePlaybackService, BookAudioDownloadService, CinematicAudioController, CinematicMusicSynthesizer, IndonesianNarrationEngine, IndonesianPronunciationHelper, WavAudioMerger`
- **Modul Data & Penyimpanan (8):** `AlkitabApiClient, AppDatabase, AppPreferences, BibleDaos, BibleEntities, BibleRepository, BundledBibleSeedLoader, NetworkMonitor`
- **Modul AI (2):** `AppCheckConfig, GeminiBibleService`

## Foreground Services Terdaftar
- `.audio.BiblePlaybackService` (`foregroundServiceType="mediaPlayback"`)
- `.audio.BookAudioDownloadService` (`foregroundServiceType="dataSync"`)

## Riwayat Pembaruan Terbaru
- abe20f5 refactor: remove initialization from constructor (2026-12-04)
- 1748bec docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- c68b02a feat: optimize Indonesian audio clarity and synth (2026-12-04)
- 0a308c1 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- cd66d45 feat: release version 1.1.0 (2026-12-04)
- 19ec17f docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- d4167a9 feat(bible): implement daily verse retrieval logic (2026-12-04)
- b9fecf7 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
