# FelScan — Smart QR & Barcode

Aplikasi Android native (**Kotlin + Jetpack Compose**) berdesain **Liquid Glass** yang bekerja **100% offline** tanpa login untuk memindai, mengurai (Smart Parser), membuat satuan (13 format QR & Barcode), serta membuat batch kode PNG & ZIP.

## Build APK Mandiri di GitHub (GitHub Actions)

Repositori ini sudah dilengkapi workflow otomatis di `.github/workflows/build-apk.yml`.

### 1. Push ke GitHub
Hubungkan dan push proyek ini ke repositori GitHub Anda (gunakan tombol **GitHub** di AI Studio).

### 2. Jalankan Build APK di GitHub
Setiap `push` / `pull_request` ke branch `main` atau `master` akan otomatis menjalankan unit test dan menghasilkan APK Debug. Anda juga bisa menjalankannya kapan saja secara manual:
1. Buka repositori Anda di **GitHub** -> tab **Actions**.
2. Pilih workflow **Build FelScan APK**.
3. Klik **Run workflow** -> **Run workflow**.
4. Setelah selesai (centang hijau), buka run tersebut dan unduh artifact **FelScan-Debug-APK** (`FelScan-debug.apk`).

### 3. Build Release APK (Opsional untuk Play Store / Rilis)
Jika ingin GitHub ikut mem-build `FelScan-release.apk` yang ditandatangani dengan upload key Anda sendiri:
1. Buat keystore upload (alias `upload`) lalu encode ke base64 (`base64 -w 0 my-upload-key.jks`).
2. Di GitHub repo Anda, buka **Settings -> Secrets and variables -> Actions -> New repository secret**, lalu tambahkan:
   - `RELEASE_KEYSTORE_BASE64`: isi file keystore dalam format base64
   - `STORE_PASSWORD`: password keystore
   - `KEY_PASSWORD`: password alias `upload`
3. Jalankan ulang workflow (atau centang opsi **Build Release APK juga** saat **Run workflow**) untuk mendapatkan artifact **FelScan-Release-APK**.

## Build Lokal (Android Studio / Terminal)

```bash
chmod +x gradlew
base64 -d debug.keystore.base64 > debug.keystore
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Hasil APK lokal berada di `app/build/outputs/apk/debug/app-debug.apk`.
