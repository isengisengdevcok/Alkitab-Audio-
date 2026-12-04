# Gendev Audio Bible — AI Feature & Screenshot Showcase

> Diperbarui otomatis pada **2026-12-04 09:31 UTC** melalui mode **Codebase Auto-Scan**.

## Ringkasan Fitur Terkini

1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal**, plus strip 6 tema musik pengiring tertanam.
2. **100% Full Offline Tanpa Download — Pemutaran TTS Lokal Instan (`speakVerseAndAwait` + `playLiveChapter`)** — Narasi bahasa Indonesia langsung dibacakan real-time ayat demi ayat (<100 ms tanpa mengunduh atau membuat berkas WAV) untuk suara **Daniel** & **Ruth** dengan pelafalan profesional (*'Allah'*, *'Tuhan'*) via `IndonesianPronunciationHelper`.
3. **6 Musik Pengiring Sinematik Tertanam Langsung di APK (`assets/music/score_*.ogg`)** — 6 orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) tertanam permanen (~632 KB total) dan diputar instan via `ExoPlayer` lengkap dengan *auto-ducking* otomatis.
4. **Setelan Suara Live & Pratinjau Real-Time (`AiAudioStudioScreen`)** — Atur profil suara (Daniel/Ruth), gaya narasi, tempo, intonasi, jeda antarayat, volume, dan suasana musik latar langsung tanpa antrean proses file.
5. **66 Kitab Alkitab (1.189 Pasal TB) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — Seluruh teks Alkitab + pencarian ayat offline + navigasi baca/dengar 1 ketuk langsung siap dipakai sejak pemasangan APK.
6. **Timer Tidur Latar Belakang, WakeLock & Kontrol Audio Focus (`CinematicAudioController`)** — Timer 5–60 menit / *Akhir Pasal* dengan *fade-out* 5 detik dan opsi tutup aplikasi otomatis (`SleepTimerMode`) untuk pemutaran nyaman walau layar mati.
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
- 03dbba4 feat(audio): implement zero-download offline TTS (2026-12-04)
- e9fb996 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- abe20f5 refactor: remove initialization from constructor (2026-12-04)
- 1748bec docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- c68b02a feat: optimize Indonesian audio clarity and synth (2026-12-04)
- 0a308c1 docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
- cd66d45 feat: release version 1.1.0 (2026-12-04)
- 19ec17f docs(ai): auto-update APK feature showcase & screenshots [skip ci] (2026-12-04)
