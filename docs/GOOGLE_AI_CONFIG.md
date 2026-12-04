# Konfigurasi Google AI (Firebase AI Logic & App Check)

## Arsitektur Tanpa Client API Key
Gendev Audio Bible mengakses model Google Gemini melalui **Firebase AI Logic (`Firebase.ai`)** yang diamankan dengan **Firebase App Check**:
- **Model Utama:** `gemini-4-hydrogen` (`ThinkingLevel.LOW`)
- **Model Failover Otomatis:** `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) dengan batas waktu terpisah (25 detik utama -> 35 detik fallback).
- **App Check Debug:** membaca token debug dari Intent extra `FIREBASE_APPCHECK_DEBUG_TOKEN` secara sinkron (`.commit()`) sebelum UI/ViewModel dibuat.
- **App Check Release:** menggunakan `RecaptchaAppCheckProviderFactory` dengan `recaptcha_site_key` pada `app/src/main/res/values/firebase_applet_config.xml`.

## Batasan Privasi & Integritas Alkitab
- AI hanya digunakan pada **AI Bible Assistant**, **Arahan Narasi Studio**, dan **Kurasi Paket Audio**.
- AI tidak pernah menulis ulang atau mengganti teks Alkitab resmi dari database lokal.
- Fitur baca dan putar audio offline tetap bekerja penuh meski tanpa koneksi internet.
