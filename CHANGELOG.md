# Changelog

All notable changes to **Gendev Audio Bible — Cinematic Edition** will be documented in this file.

## [1.1.0] - 2026-12-04

### Added
- **Embedded 66 Books (1,189 Chapters / 31,084 Verses):** Bundled compressed `assets/bible_seed.json.gz` (TB) imported automatically into local Room SQLite on first launch so users only need to download per-book audio.
- **Indonesian Vocal Clarity Mastering & Pronunciation (`IndonesianPronunciationHelper` + `WavAudioMerger`):** Spoken-only normalization (`ALLAH` → `Allah`, `TUHAN` → `Tuhan`, `HALELUYA` → `Haleluya`, natural pause normalization for quotes/dashes/ellipses) paired with a ~90 Hz high-pass rumble cleanup and ~3 kHz vocal presence clarity filter with soft-knee limiting while keeping stored SQLite Scripture verbatim.
- **Daily Random Verse (`DailyRandomVerseCard`):** New editorial card on `HomeScreen` featuring a deterministic daily Scripture verse from local SQLite, manual **Acak** shuffle, **Salin** clipboard copy, **Dengar Ayat**, and **Baca Pasal** actions.
- **Background Book Audio & Sleep Timer:** Foreground service (`BookAudioDownloadService`) for 1-tap full-book offline audio download and `SleepTimerMode` (5–60 min / end-of-chapter fade-out & auto-close).
- **Automated CI Release & Signing Workflows:** Dual Debug + Release APK builds in `.github/workflows/android-release.yml`, automated signing setup workflow (`.github/workflows/auto-setup-release-signing.yml`), and AI showcase updater (`.github/workflows/ai-docs-showcase.yml`).

### Fixed & Changed
- **Restored Local Indonesian TTS Engine (`IndonesianNarrationEngine`):** Switched primary narration back to reliable offline Android Indonesian `TextToSpeech` with offline high-quality voice prioritization for **Daniel** & **Ruth**, while retaining **Gemini AI** for optional narration/music direction & Scripture Q&A.
- **Studio V3 Background Music Stability (`CinematicMusicSynthesizer` + `CinematicAudioController`):** Resolved background music playback errors by adding `Mutex` serialization, serialized `prepareMusicJob` handling, strict RIFF/WAVE header + byte-length verification (`score_v3_*.wav` auto-wiping broken `score_v1_*`/`score_v2_*` files), and `ExoPlayer` `PlaybackException` self-recovery.
- **Modernized Bento UI & Adaptive Layout:** Refined card hierarchy, `20.dp`/`22.dp` rounded surfaces, balanced 3-metric storage tiles in `OfflineLibraryScreen`, `widthIn` adaptive max widths, and `Icons.AutoMirrored.*` navigation/reader icons.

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
