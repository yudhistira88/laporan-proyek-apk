# LaporPro — Aplikasi Pelaporan Proyek Kontraktor ke Owner

Aplikasi Android untuk mencatat dan membagikan laporan progres proyek **Harian, Mingguan, dan Bulanan** dari Kontraktor ke Owner, lengkap dengan ringkasan biaya, dokumentasi foto, ekspor PDF, dan sinkronisasi cloud.

## Link Download APK (GitHub `yudhistira88/laporan-proyek-apk`)

- **Link Download Langsung (Versi Terbaru):**
  https://github.com/yudhistira88/laporan-proyek-apk/releases/latest/download/LaporPro-debug.apk
- **Semua Versi / Releases:**
  https://github.com/yudhistira88/laporan-proyek-apk/releases
- **Riwayat Build & Artifact (GitHub Actions):**
  https://github.com/yudhistira88/laporan-proyek-apk/actions/workflows/build-apk.yml

## Cara Mengaktifkan Workflow Build APK di GitHub

File workflow disimpan di `ci/build-apk.yml` agar push dari AI Studio tidak terblokir izin `workflows` pada GitHub App. Setelah berhasil push ke `yudhistira88/laporan-proyek-apk`:

1. Buka file `ci/build-apk.yml` di GitHub (`https://github.com/yudhistira88/laporan-proyek-apk/blob/main/ci/build-apk.yml`).
2. Klik ikon **Edit (pensil)** di kanan atas file.
3. Ubah nama/path file di kolom atas dari `ci/build-apk.yml` menjadi `.github/workflows/build-apk.yml`.
4. Klik **Commit changes** — GitHub Actions akan langsung berjalan dan merilis `LaporPro-debug.apk` ke menu **Releases**.
