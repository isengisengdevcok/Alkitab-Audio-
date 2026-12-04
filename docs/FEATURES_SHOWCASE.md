# Gendev Audio Bible — AI Feature & Screenshot Showcase

> Diperbarui otomatis pada **2026-12-04 08:32 UTC** melalui mode **Codebase Auto-Scan**.

## Ringkasan Fitur Terkini

1. **Unduh Audio Offline 1 Ketuk per Kitab di Latar Belakang (`BookAudioDownloadService`)** — Cukup pilih 1 kitab (mis. Kejadian, Mazmur, Matius, Yohanes) tanpa klik per pasal. Menggunakan Android Foreground Service (`dataSync`) + `WakeLock`, prefetch teks 4x paralel, suara TTS lokal prioritas utama, serta timeout 60 detik & 3x auto-retry agar cepat dan tidak mudah putus walau layar mati.
2. **Timer Tidur Latar Belakang & Tutup Aplikasi Otomatis (`SleepTimerMode`)** — Atur durasi 5–60 menit atau *Akhir Pasal* saat mendengarkan di latar belakang. Audio meredup halus (*fade-out* 5 detik terakhir), posisi ayat tersimpan otomatis, lalu layanan media dan aplikasi dapat ditutup otomatis.
3. **Update APK Aman Tanpa Menghapus Audio Offline** — Database SQLite Room non-destruktif, aturan `backup_rules` & `data_extraction_rules`, `versionCode` naik otomatis di CI, dan pemulihan indeks otomatis (`reconcileOfflineAudioStorage`) menjaga seluruh audio & teks offline tetap utuh saat memperbarui APK.
4. **66 Kitab Alkitab (1.189 Pasal) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab Terjemahan Baru (TB) sudah tertanam langsung ke SQLite saat peluncuran pertama tanpa perlu mengunduh teks manual; pengguna cukup mengunduh **Audio Offline per Kitab**.
5. **6 Kategori Musik Latar Sinematik Bebas Royalti + Auto-Ducking** — *Creation, Worship, Miracle, Passion, Victory, Peace* dengan volume narator & musik independen, fade-in/out mulus, serta peredupan otomatis saat narator berbicara.
6. **AI Audio Studio & AI Bible Assistant (Google Gemini via Firebase AI Logic)** — 2 narator Indonesia (*Daniel* & *Ruth*), arahan ekspresi sinematik, paket audio kurasi AI, serta tanya-jawab konteks ayat yang memisahkan teks Alkitab resmi dari refleksi AI.
7. **Antarmuka Material Design 3 / Material You (7 Layar Utama)** — Mencakup `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen` dengan tema *Luxury Dark Sanctuary*.

## Galeri Tangkapan Layar

- [`01_beranda_home.jpg`](screenshots/01_beranda_home.jpg)
- [`02_alkitab_reader.jpg`](screenshots/02_alkitab_reader.jpg)
- [`03_player_sleep_timer.jpg`](screenshots/03_player_sleep_timer.jpg)
- [`04_offline_per_book.jpg`](screenshots/04_offline_per_book.jpg)
- [`05_ai_audio_studio.jpg`](screenshots/05_ai_audio_studio.jpg)
- [`06_ai_assistant.jpg`](screenshots/06_ai_assistant.jpg)

## Inventaris Modul Android Aktif
- **Layar Compose (7):** `AiAssistantScreen, AiAudioStudioScreen, AudioPlayerScreen, BibleReaderScreen, HomeScreen, OfflineLibraryScreen, SettingsScreen`
- **Modul Audio (8):** `BiblePlaybackService, BookAudioDownloadService, CinematicAudioController, CinematicMusicSynthesizer, GeminiVoiceAudioEngine, IndonesianNarrationEngine, IndonesianPronunciationHelper, WavAudioMerger`
- **Modul Data & Penyimpanan (8):** `AlkitabApiClient, AppDatabase, AppPreferences, BibleDaos, BibleEntities, BibleRepository, BundledBibleSeedLoader, NetworkMonitor`
- **Modul AI (2):** `AppCheckConfig, GeminiBibleService`

## Foreground Services Terdaftar
- `.audio.BiblePlaybackService` (`foregroundServiceType="mediaPlayback"`)
- `.audio.BookAudioDownloadService` (`foregroundServiceType="dataSync"`)

## Riwayat Pembaruan Terbaru
- d4167a9 feat(bible): implement daily verse retrieval logic (2026-12-04)
- b9fecf7 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- 4b9686e feat(audio): upgrade cinematic engine and narration (2026-12-04)
- 37ba6ec feat(ci): add workflow for automatic signing secret setup (2026-12-04)
- dc5f242 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- c21d3e8 feat: implement batched Bible data seeding (2026-12-04)
- b94fbed docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- 13df332 feat: implement download service and persistence (2026-12-04)
