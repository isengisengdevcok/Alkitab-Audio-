# Changelog

All notable changes to **Gendev Audio Bible — Cinematic Edition** will be documented in this file.

## [1.1.0] - 2026-12-04

### Added
- **Embedded 66 Books (1,189 Chapters / 31,084 Verses):** Bundled compressed `assets/bible_seed.json.gz` (TB) imported automatically into local Room SQLite on first launch so users only need to download per-book audio.
- **Gemini AI Film Voice (`GeminiVoiceAudioEngine`):** Expressive film-storytelling audio narration powered by `gemini-3.8-flash-tts` (with automatic `gemini-3.8-flash-lite-tts` failover) via `Firebase.ai` for **Daniel (`Charon`)** and **Ruth (`Aoede`)**, with automatic offline Android `TextToSpeech` fallback per verse/chapter.
- **Indonesian Divine Title Articulation (`IndonesianPronunciationHelper`):** Spoken-only normalization (`ALLAH` → `Allah`, `TUHAN` → `Tuhan`) and clear `"Al-lah"` syllable articulation cues while keeping stored SQLite Scripture verbatim.
- **Daily Random Verse (`DailyRandomVerseCard`):** New editorial card on `HomeScreen` featuring a deterministic daily Scripture verse from local SQLite, manual **Acak** shuffle, **Salin** clipboard copy, **Dengar Ayat**, and **Baca Pasal** actions.
- **Background Book Audio & Sleep Timer:** Foreground service (`BookAudioDownloadService`) for 1-tap full-book offline audio download and `SleepTimerMode` (5–60 min / end-of-chapter fade-out & auto-close).
- **Automated CI Release & Signing Workflows:** Dual Debug + Release APK builds in `.github/workflows/android-release.yml`, automated signing setup workflow (`.github/workflows/auto-setup-release-signing.yml`), and AI showcase updater (`.github/workflows/ai-docs-showcase.yml`).

### Changed
- **Studio V2 Cinematic Music Synthesizer:** Upgraded `CinematicMusicSynthesizer` to 32 kHz stereo rendering with warm string ensemble, rubato felt piano/harp arpeggios, solo cello/flute melodies, scoring-stage stereo hall reverb, and smoother auto-ducking.
- **Modernized Bento UI & Adaptive Layout:** Refined card hierarchy, `20.dp`/`22.dp` rounded surfaces, balanced 3-metric storage tiles in `OfflineLibraryScreen`, active Gemini voice indicators in `AiAudioStudioScreen`, `widthIn` adaptive max widths, and `Icons.AutoMirrored.*` navigation/reader icons.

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
