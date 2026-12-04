# Changelog

All notable changes to **Gendev Audio Bible — Cinematic Edition** will be documented in this file.

## [1.1.0] - 2026-12-04

### Added
- **100% Full Offline Zero-Download Audio Architecture (`speakVerseAndAwait` + `playLiveChapter`):** Playback starts instantaneously (<100 ms) via real-time offline Indonesian `TextToSpeech` verse-by-verse narration paired with `PARTIAL_WAKE_LOCK` and `AudioManager` focus — eliminating slow audio downloads and chapter WAV synthesis waits.
- **6 Embedded Orchestral Background Scores in APK (`assets/music/score_*.ogg`):** Pre-rendered stereo Ogg Vorbis scores (`creation`, `worship`, `miracle`, `passion`, `victory`, `peace`; ~632 KB total) bundled inside the APK for zero-latency `ExoPlayer` looping and real-time auto-ducking.
- **Embedded 66 Books (1,189 Chapters / 31,084 Verses):** Bundled compressed `assets/bible_seed.json.gz` (TB) imported automatically into local Room SQLite on first launch.
- **Indonesian Vocal Clarity & Pronunciation (`IndonesianPronunciationHelper`):** Spoken-only normalization (`ALLAH` → `Allah`, `TUHAN` → `Tuhan`, `HALELUYA` → `Haleluya`, natural pause normalization for quotes/dashes/ellipses) while keeping stored SQLite Scripture verbatim.
- **Daily Random Verse (`DailyRandomVerseCard`):** Editorial card on `HomeScreen` featuring a deterministic daily Scripture verse from local SQLite, manual **Acak** shuffle, **Salin** clipboard copy, **Dengar Ayat**, and **Baca Pasal** actions.
- **Sleep Timer (`SleepTimerMode`):** 5–60 min / end-of-chapter fade-out & auto-close timer.

### Fixed & Changed
- **Zero-Download Voice Studio & Pustaka 66 Kitab:** Refocused `AiAudioStudioScreen` into *Studio Suara & Musik* (live voice selection, tempo, pitch, pause, narrator volume, embedded music themes, voice preview, and instant play) and `OfflineLibraryScreen` into *Pustaka 66 Kitab Offline* (full-text search + 1-tap Read/Listen for all 66 books).
- **Modernized Bento UI & Adaptive Layout:** Refined card hierarchy, `20.dp`/`22.dp` rounded surfaces, `widthIn` adaptive max widths, and `Icons.AutoMirrored.*` navigation/reader icons.

## [1.0.0] - 2026-12-03

### Added
- Complete Android application built with Kotlin, Jetpack Compose Material 3 / Material You, Room SQLite, Media3 ExoPlayer, and Firebase AI Logic.
- `AlkitabApiClient` supporting `sonnylazuardi/alkitab-api` GraphQL schema and resilient Alkitab Mobile SABDA (`alkitab.mobi`) parsing for 66 canonical books (1,189 chapters) in TB, TL, BIS, and FAYH translations.
- Resumable local SQLite (Room) synchronization supporting single chapter, full book, testament, and full Bible sync with deduplication and offline full-text search.
- AI Audio Studio with adult Indonesian male (Daniel) and female (Ruth) narrator profiles, voice preview, tempo/pitch/pause controls, Gemini AI narration direction, per-verse WAV synthesis, ordered WAV concatenation with millisecond timestamps, full-book batch audio download, Smart Offline Prefetch, and AI-curated offline packs.
- Procedural stereo WAV cinematic music synthesizer covering 6 original royalty-free categories (`Creation`, `Worship`, `Miracle`, `Passion`, `Victory`, `Peace`) with automatic ducking, independent volume sliders, and smooth fade-in/out.
- Media3 `MediaSessionService` (`BiblePlaybackService`) enabling background playback, lock-screen & notification media controls, and Bluetooth/headset controls.
- Gemini AI Bible Assistant (`gemini-4-hydrogen` with `gemini-3.5-flash-lite` failover) strictly separating official Bible text from AI reflections and commentary.
- Automated GitHub Actions CI/CD workflow (`.github/workflows/android-release.yml`) and complete project documentation.
