# Changelog

All notable changes to **Gendev Audio Bible — Cinematic Edition** will be documented in this file.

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
