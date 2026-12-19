# PRESTASI MAMPET — Bass Chromatic Tuner v1.3

Aplikasi tuner bass kromatik Android dengan orientasi portrait, tema hitam-merah, aset visual PRESTASI MAMPET, pembacaan frekuensi, nama nada, selisih cent, dan perkiraan senar/fret.

## Fitur
- Pilihan bass 4, 5, dan 6 senar.
- Deteksi nada melalui mikrofon perangkat (izin mikrofon diminta saat mulai).
- Tampilan nada, frekuensi Hz, selisih cent, indikator senar/fret, dan jarum analog.
- Penanganan kondisi tanpa sinyal dan fallback sumber audio mikrofon.
- Orientasi portrait.

## Build melalui GitHub Actions
1. Ekstrak ZIP ini dan unggah **isi folder `BassChromaticTuner`** ke repository GitHub (file `settings.gradle.kts` harus berada di root repository).
2. Gunakan branch `main` atau `master`.
3. Buka tab **Actions**. Workflow **Build Android APK** akan berjalan otomatis setelah push; workflow juga dapat dijalankan lewat **Run workflow**.
4. Setelah selesai, buka hasil workflow dan unduh artifact `prestasi-mampet-bass-tuner-v1.3-apks`.
5. Di dalam artifact tersedia APK debug dan release. APK release pada workflow ini belum ditandatangani dengan kunci rilis pribadi.

## Build lokal
Memerlukan JDK 17, Android SDK Platform 35, Android Build Tools yang sesuai, dan Gradle 8.9. Dari root proyek jalankan:

```bash
gradle --no-daemon clean assembleDebug assembleRelease
```

Output: `app/build/outputs/apk/debug/app-debug.apk` dan `app/build/outputs/apk/release/app-release-unsigned.apk`.

## Catatan rilis dan pengujian
- `applicationId` saat ini `com.example.basschromatictuner`; ganti sebelum publikasi jika ingin ID aplikasi permanen yang berbeda. Jangan menggantinya setelah aplikasi dirilis ke pengguna karena Android akan menganggapnya aplikasi berbeda.
- Release APK yang unsigned tidak dapat dipublikasikan langsung ke Play Store. Untuk distribusi resmi, konfigurasi signing key milik pemilik aplikasi melalui GitHub Secrets dan signing config Gradle. Jangan commit keystore atau password ke repository.
- Akurasi tuner perlu diuji dengan bass fisik, terutama senar B0/E1, di lingkungan tenang. Deteksi nada dari mikrofon ponsel dipengaruhi kualitas mikrofon, noise, posisi perangkat, dan pemrosesan audio vendor.
- Jarum 60 FPS bukan jaminan; animasi mengikuti refresh rate dan beban perangkat.

## Teknologi
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Compile SDK 35 / Minimum SDK 23
- Java target 17
