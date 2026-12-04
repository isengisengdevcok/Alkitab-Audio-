# Arsitektur Aplikasi — Gendev Audio Bible

## Lapisan Arsitektur (MVVM + Clean Modular)

```text
UI Layer (Jetpack Compose Material 3)
  ├── HomeScreen, BibleReaderScreen, AudioPlayerScreen
  ├── AiAudioStudioScreen, OfflineLibraryScreen, AiAssistantScreen, SettingsScreen
  └── GendevAudioBibleApp (Adaptive NavigationBar / NavigationRail + MiniAudioPlayerBar)
          │
ViewModel Layer
  └── GendevBibleViewModel (StateFlow / Coroutines)
          │
   ┌──────┼──────────────────────┬─────────────────────────┐
   ▼      ▼                      ▼                         ▼
Data / Sync Layer        Audio Engine Layer         AI & Security Layer
- BibleRepository        - BiblePlaybackService     - AppCheckConfig
- AlkitabApiClient         (Media3 MediaSession)    - GeminiBibleService
- Room SQLite (DAOs)     - CinematicAudioController   (Firebase.ai + failover)
- DataStore Prefs        - IndonesianNarrationEngine
                         - WavAudioMerger
                         - CinematicMusicSynthesizer
```

## Mesin Audio Dual-Track
1. **Track Narasi (`Media3 ExoPlayer` dalam `BiblePlaybackService`):**
   - Mengelola `AudioFocus` utama, WakeLock lokal, tombol headset/Bluetooth, dan kontrol layar kunci.
   - Membaca berkas `.wav` pasal yang disimpan lokal di `filesDir/audio_chapters/`.
2. **Track Musik Latar (`ExoPlayer` tersinkronisasi):**
   - Memutar skor stereo WAV orisinal bebas royalti dari `filesDir/music_scores/` dengan loop mulus.
   - Menerapkan **Audio Ducking** otomatis (meredupkan musik ke ~34% saat posisi pemutaran berada di dalam rentang timestamp ayat yang dibacakan, dan menaikkan kembali secara halus pada jeda antarayat).
