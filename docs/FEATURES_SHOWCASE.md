# Gendev Audio Bible — AI Feature & Screenshot Showcase

> Diperbarui otomatis pada **2026-12-04 08:43 UTC** melalui mode **Codebase Auto-Scan**.

## Ringkasan Fitur Terkini

1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal** dalam tata letak kartu Bento yang rapi serta adaptif.
2. **Suara Narator Film Gemini AI (`gemini-3.8-flash-tts`) + Pelafalan 'Allah' Jernih & Cadangan Offline** — Menyintesis narasi bergaya penceritaan film penuh perasaan untuk profil **Daniel (`Charon`)** & **Ruth (`Aoede`)** dengan artikulasi ejaan *'Allah'* Bahasa Indonesia yang tegas (`IndonesianPronunciationHelper`), serta fallback otomatis ke TTS Lokal `id-ID` saat offline.
3. **Musik Latar Sinematik Studio V2 (32 kHz Stereo Ensemble + Auto-Ducking)** — 6 kategori orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) dengan string ensemble hangat, piano/harp rubato, solo cello/flute, reverb aula sinema, dan peredupan suara otomatis saat narator berbicara.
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
- **Modul Audio (8):** `BiblePlaybackService, BookAudioDownloadService, CinematicAudioController, CinematicMusicSynthesizer, GeminiVoiceAudioEngine, IndonesianNarrationEngine, IndonesianPronunciationHelper, WavAudioMerger`
- **Modul Data & Penyimpanan (8):** `AlkitabApiClient, AppDatabase, AppPreferences, BibleDaos, BibleEntities, BibleRepository, BundledBibleSeedLoader, NetworkMonitor`
- **Modul AI (2):** `AppCheckConfig, GeminiBibleService`

## Foreground Services Terdaftar
- `.audio.BiblePlaybackService` (`foregroundServiceType="mediaPlayback"`)
- `.audio.BookAudioDownloadService` (`foregroundServiceType="dataSync"`)

## Riwayat Pembaruan Terbaru
- cd66d45 feat: release version 1.1.0 (2026-12-04)
- 19ec17f docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- d4167a9 feat(bible): implement daily verse retrieval logic (2026-12-04)
- b9fecf7 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- 4b9686e feat(audio): upgrade cinematic engine and narration (2026-12-04)
- 37ba6ec feat(ci): add workflow for automatic signing secret setup (2026-12-04)
- dc5f242 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- c21d3e8 feat: implement batched Bible data seeding (2026-12-04)
