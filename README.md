# FelScan 2.0 — Smart QR & Barcode

**FelScan** adalah aplikasi Android native (**Kotlin + Jetpack Compose + Material 3 Liquid Glass**) yang berjalan **100% offline** tanpa akun/login untuk memindai, mengurai (Smart Parser), membuat kode tunggal & massal, serta mengelola riwayat pemindaian secara lokal.

---

## Fitur Utama FelScan 2.0

1. **Scanner Tunggal & Galeri (13 Format)**
   - Kamera real-time via **CameraX + ML Kit Barcode Scanning** dengan auto-fokus, tap-to-focus, flashlight, dan Android Photo Picker tanpa izin penyimpanan luas.
   - Mendukung QR Code, Aztec, Data Matrix, PDF417, EAN-13, EAN-8, UPC-A, UPC-E, Code 128, Code 39, Code 93, Codabar, dan ITF.
2. **Smart Parser Otomatis**
   - Mendeteksi delimiter (`|`, `,`, `;`, tab, baris baru) serta mengekstrak field terstruktur, mendukung salin parsial/penuh, pilihan delimiter salin, dan berbagi teks.
3. **Continuous Scan (Mode Berurutan)**
   - Pemindaian banyak QR/Barcode secara berkesinambungan dengan jeda duplikat yang dapat dikonfigurasi, daftar hasil live, pause/resume, simpan ke riwayat, serta ekspor TXT & CSV.
4. **Batch Scanner Multi-Kode (Kamera & Gambar)**
   - Deteksi banyak QR/Barcode sekaligus dalam satu frame kamera dengan overlay bounding box live, atau pindai multi-gambar dari galeri (hingga 25 foto per batch) dengan kebijakan duplikat (*Hapus Duplikat* / *Simpan Semua*) dan ekspor TXT, CSV, & JSON (Downloads atau SAF).
5. **Generator Satuan & Batch Generator**
   - Buat QR Code & Barcode (termasuk validasi checksum EAN/UPC/ITF, resolusi PNG 512–2048 px, margin quiet zone, koreksi error QR L/M/Q/H, warna kode & latar, serta deteksi kontras rendah).
   - Impor baris dari teks, input manual, file TXT/CSV, lalu unduh atau bagikan PNG satuan maupun arsip ZIP.
6. **Manajemen Riwayat SQLite (Room) & Backup Lokal**
   - Pencarian cepat, filter gabungan (tipe, format spesifik, sumber scan, rentang tanggal, favorit, folder), pengurutan, catatan pribadi, folder berwarna, seleksi massal, paginasi SQL, retensi/pembersihan otomatis, serta backup & restore JSON tervalidasi + ekspor CSV/TXT.
7. **Liquid Glass Theme Engine**
   - 6 tema bawaan (*Light Glass*, *Dark Glass*, *Emerald Glass*, *Ocean Glass*, *Lavender Glass*, *Rose Glass*), tombol cepat ganti tema terang/gelap di bilah atas, kustomisasi warna, transparansi kaca, intensitas blur, radius sudut, skala teks, dan opsi *Reduced Motion*.

---

## Privasi & Keamanan

- **100% Offline & Tanpa Login**: Tidak ada analitik, pelacakan, atau pengiriman konten hasil scan ke server eksternal.
- **Izin Minimal**: Hanya meminta `CAMERA` (saat menggunakan kamera pemindai) dan `VIBRATE` (untuk umpan balik getar opsional). Pemilihan gambar memakai **Android Photo Picker** dan ekspor/backup memakai **MediaStore Downloads / Storage Access Framework (SAF)** tanpa izin penyimpanan menyeluruh.
- **Konfirmasi Tautan Eksternal**: Tautan `http://` / `https://` dari hasil scan tidak pernah dibuka otomatis; pengguna selalu diminta konfirmasi dialog sebelum membuka browser.

---

## Versi Android yang Didukung

| Konfigurasi | Nilai |
|---|---|
| `applicationId` | `com.aistudio.felscan.qxmpzk` |
| Versi Rilis | `2.0.0` (`versionCode = 2`) |
| Minimum Android | Android 7.0 Nougat (**API 24**) |
| Target & Compile SDK | Android **API 37** |

> Catatan efek kaca: Backdrop blur berbasis `Modifier.blur` (`RenderEffect`) aktif otomatis pada Android 12+ (API 31+) dan menggunakan fallback translusen bersih pada Android 7–11.

---

## Build Lokal (Android Studio / Terminal)

### 1. Uji Unit & Build APK Debug

```bash
chmod +x gradlew
base64 -d debug.keystore.base64 > debug.keystore
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

Output APK Debug berada di:
`app/build/outputs/apk/debug/app-debug.apk`

### 2. Install ke Perangkat via ADB

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 3. Build Release APK & App Bundle (AAB)

Build release menggunakan environment variable agar kredensial keystore tidak pernah disimpan di kode sumber:

```bash
export KEYSTORE_PATH=/path/ke/my-upload-key.jks
export STORE_PASSWORD="password_keystore_anda"
export KEY_PASSWORD="password_key_anda"

./gradlew :app:assembleRelease :app:bundleRelease --no-daemon
```

Output rilis:
- APK Release: `app/build/outputs/apk/release/app-release.apk`
- Android App Bundle (Play Store): `app/build/outputs/bundle/release/app-release.aab`

---

## Build Mandiri di GitHub Actions

Repositori ini menyediakan workflow otomatis pada `.github/workflows/build-apk.yml`:
1. Push ke branch `main`/`master` atau buka tab **Actions -> Build FelScan APK -> Run workflow** untuk menjalankan unit & Robolectric test lalu menghasilkan artifact **FelScan-Debug-APK** (`FelScan-debug.apk`).
2. Jika Anda ingin menghasilkan **FelScan-Release-APK** & **FelScan-Release-AAB** di GitHub Actions, tambahkan repository secrets berikut pada **Settings -> Secrets and variables -> Actions**:
   - `RELEASE_KEYSTORE_BASE64`: isi file `.jks` (alias `upload`) dalam format Base64 (`base64 -w 0 my-upload-key.jks`)
   - `STORE_PASSWORD`: password keystore
   - `KEY_PASSWORD`: password alias `upload`

---

## Keterbatasan yang Diketahui

- Kamera langsung (`CameraX` + pratinjau sensor), getar perangkat, nada bip, flashlight fisik, dan performa render `PreviewView` bergantung pada perangkat Android nyata dan tidak dapat diverifikasi langsung di lingkungan build tanpa perangkat/emulator fisik.
- `isMinifyEnabled` saat ini `false` secara default di `buildTypes.release` untuk menjaga kompatibilitas build cepat; aturan keep ProGuard/R8 untuk Room, ML Kit, ZXing, dan model sudah disiapkan di `app/proguard-rules.pro` apabila minifikasi diaktifkan.
- Penulisan file langsung ke folder `Downloads/FelScan` menggunakan `MediaStore` untuk Android 10+ (API 29+) dan direktori khusus aplikasi/SAF untuk Android 7–9.
