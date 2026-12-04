# Security Policy

## Keamanan API & Kredensial
- Aplikasi ini menggunakan **Firebase AI Logic** dengan **Firebase App Check** (`DebugAppCheckProviderFactory` untuk debug, `RecaptchaAppCheckProviderFactory` untuk release).
- **Tidak ada Google Gemini API key** yang ditanam di source code, repositori GitHub, ataupun APK.
- Keystore rilis (`*.jks`), password signing, dan berkas `.env` lokal tidak pernah dikomit ke Git dan dikelola melalui **GitHub Secrets** untuk CI/CD.
- Aplikasi tidak mencetak kredensial ke logcat dan tidak mengirim data pribadi pengguna tanpa persetujuan.

## Melaporkan Kerentanan
Jika Anda menemukan celah keamanan, harap laporkan secara privat melalui GitHub Security Advisories pada repositori ini agar dapat segera ditangani sebelum dipublikasikan.
