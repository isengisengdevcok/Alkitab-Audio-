# Panduan Build Android & Release APK

## Build Lokal
1. Pastikan JDK 17/21 dan Android SDK (API 36) terpasang.
2. Jalankan pengujian unit:
   ```bash
   gradle :app:testDebugUnitTest
   ```
3. Build Debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   Hasil APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Release Signing yang Aman
Jangan pernah memasukkan file `.jks` atau password ke Git. Untuk build rilis lokal:
```bash
export KEYSTORE_PATH=/lokasi/aman/my-upload-key.jks
export STORE_PASSWORD="password_keystore"
export KEY_PASSWORD="password_key"
gradle :app:assembleRelease
```
Untuk CI/CD GitHub Actions, simpan `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, dan `ANDROID_KEY_PASSWORD` di **GitHub Repository Secrets**.
