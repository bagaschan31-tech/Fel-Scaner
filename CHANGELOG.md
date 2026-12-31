# Changelog — FelScan

## [2.0.0] - 2026-12-31

### Ditambahkan
- **Continuous Scan (Fase 2)**: Pemindaian berurutan tanpa menutup kamera dengan cooldown duplikat adaptif, panel hasil live, pause/resume, penyimpanan sesi ke riwayat, serta ekspor TXT & CSV.
- **Batch Scanner Multi-Kode (Fase 3)**: Pemindaian banyak QR/Barcode secara bersamaan dari kamera real-time (dengan overlay bounding box) dan dari 1 atau hingga 25 gambar galeri, lengkap dengan kebijakan duplikat dan ekspor TXT, CSV, & JSON.
- **Manajemen Riwayat SQLite Room & Backup Lokal (Fase 4)**: Pencarian, filter multi-kriteria (tipe, format, sumber, tanggal, favorit, folder), catatan pribadi, folder berwarna, aksi massal, paginasi SQL, kebijakan retensi, serta backup/restore JSON dengan deteksi konflik.
- **Custom Liquid Glass Theme Engine (Fase 4)**: 6 tema bawaan, kustomisasi warna primer/aksen/latar, transparansi kaca, intensitas blur, radius sudut, skala teks, dan mode *Reduced Motion*.
- **Finalisasi UI/UX, Gerak, Aksesibilitas & Rilis 2.0 (Fase 5)**:
  - Penyempurnaan hirarki Dashboard (*Hero Scan Card*, grid mode *Continuous* & *Batch*, pintasan Generator, daftar *Scan Terakhir*, dan pintasan langsung ke *Riwayat*).
  - Tombol cepat ganti mode Terang/Gelap pada bilah atas (`FelScanTopBar`).
  - Sinkronisasi penuh animasi navigasi, indikator loading, dan reticle kamera dengan preferensi `Reduced Motion` dan `ANIMATOR_DURATION_SCALE`.
  - Optimalisasi performa `HistoryItemCard` (mengganti nested `LazyRow` menjadi `FlowRow`) serta pencegahan race-condition lifecycle pada `CameraBarcodeScanner`.
  - Peringatan kontras rendah non-blocking pada Generator Kode.
  - Pembaruan `versionCode = 2`, `versionName = "2.0.0"`, aturan ProGuard/R8, serta dukungan packaging Release AAB di GitHub Actions.
