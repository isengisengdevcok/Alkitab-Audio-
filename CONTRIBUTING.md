# Contributing to Gendev Audio Bible

Terima kasih atas minat Anda untuk berkontribusi!

## Panduan Kontribusi
1. Fork repositori ini dan buat branch baru dari `main` (`git checkout -b feat/nama-fitur`).
2. Pastikan kode Kotlin mengikuti standar Jetpack Compose & Material Design 3 tanpa menanam API key atau kredensial rahasia.
3. Jangan pernah memodifikasi atau menyertakan file teks Alkitab berhak cipta secara statis di dalam repositori.
4. Jalankan unit test sebelum membuka Pull Request:
   ```bash
   gradle :app:testDebugUnitTest
   gradle :app:assembleDebug
   ```
5. Buka Pull Request dengan deskripsi jelas mengenai perubahan dan hasil pengujian.
