# HTML TO APK PRO

Aplikasi Android untuk mengelola project HTML, CSS, dan JavaScript, lalu mengubahnya menjadi APK melalui pipeline Gradle yang nyata.

## Isi project

- `app/` — aplikasi HTML TO APK PRO (Kotlin, Material, desain Liquid Glass hitam).
- `app/src/main/assets/android_template/` — template Gradle Android yang di-generate untuk setiap build (WebView wrapper).
- `server/build_server.py` — build server opsional (Python stdlib) yang menjalankan Gradle dan mengirim log asli.
- `gradlew` — launcher Gradle.

## 1. Menjalankan aplikasi di Android Studio

1. Buka folder `HtmlToApkPro` di Android Studio (Hedgehog 2023.1.1 atau lebih baru).
2. Jika `gradle/wrapper/gradle-wrapper.jar` belum ada, jalankan di terminal:
   ```
   gradle wrapper --gradle-version 8.5
   ```
   Android Studio juga bisa membuatnya otomatis saat sync.
3. Sync Gradle, lalu Run ke perangkat Android 8.0 (API 26) atau lebih baru.

Atau lewat terminal:
```
./gradlew assembleDebug
```
APK aplikasi ada di `app/build/outputs/apk/debug/app-debug.apk`.

## 2. Alur pemakaian aplikasi

- **Home**: ringkasan project, APK berhasil, riwayat build, dan aksi cepat.
- **Projects**: buka editor, preview, rename, duplicate, export ZIP, atau hapus.
- **Builder**: isi App Name, Package Name, Version, orientasi, warna status bar dan navigation bar, splash, internet, fullscreen, dan offline. Tekan **Build APK**.
- **Tools**: formatter kode, analisis project dan build, template project, dan daftar asset.
- **Settings**: nilai default, Build Server URL, dan pengelolaan penyimpanan.

Editor menyimpan otomatis setelah jeda pengetikan. Preview menampilkan project secara langsung, dengan mode Mobile/Desktop, Refresh, Fullscreen, dan Console.

## 3. Membuat APK

Ada dua cara.

### A. Tanpa server (source ZIP)

Kosongkan Build Server URL. Build akan menghasilkan project Gradle Android lengkap (`<nama>-source.zip`). Buka ZIP itu di Android Studio lalu pilih Build > Build APK. Cara ini tidak memerlukan server.

### B. Dengan build server (APK otomatis)

Di komputer yang akan menjadi server:

1. Pasang JDK 17, Android SDK (set `ANDROID_HOME`), dan Gradle 8.5 atau lebih baru.
2. Jalankan:
   ```
   python3 server/build_server.py
   ```
   Server berjalan di port 8080 (ubah dengan `PORT=9000`).
3. Di aplikasi, isi Build Server URL, misalnya `http://192.168.1.10:8080`. Untuk emulator Android gunakan `http://10.0.2.2:8080`.

Aplikasi akan mengunggah source, memantau log Gradle, lalu mengunduh APK debug saat build berhasil. Progress dihitung dari task Gradle yang benar-benar berjalan.

## 4. Catatan teknis

- Browser atau aplikasi Android biasa tidak bisa mengubah HTML menjadi APK sendiri. Konversi membutuhkan toolchain Android (JDK, Android SDK, Gradle). Karena itu pipeline build dijalankan oleh Gradle.
- APK yang dihasilkan memakai debug signing. Untuk Play Store, tambahkan konfigurasi keystore pada `app/build.gradle.kts` template.
- Ikon kustom dan AI Code Assistant belum tersedia pada versi ini.

## 5. Build APK otomatis dari HP (tanpa PC, tanpa server)

Build berjalan di server GitHub. Anda cukup mengunduh hasilnya.

### Membangun APK aplikasi HTML TO APK PRO
1. Buat akun di github.com lalu buat repository baru (misalnya `htmltoapk`).
2. Di Termux:
   ```
   pkg install git unzip
   termux-setup-storage
   unzip ~/storage/downloads/HtmlToApkPro.zip -d ~/proyek
   cd ~/proyek/HtmlToApkPro
   git init && git add . && git commit -m "awal"
   git branch -M main
   git remote add origin https://github.com/USERNAME/htmltoapk.git
   git push -u origin main
   ```
   Saat diminta password, gunakan Personal Access Token GitHub (izin `repo` dan `workflow`).
3. Buka repository di browser HP, pilih tab **Actions**, lalu tunggu workflow "Build HTML TO APK PRO" selesai.
4. Buka run tersebut, lalu unduh **HtmlToApkPro-debug** di bagian Artifacts.

### Mengonversi project web ke APK
1. Di aplikasi HTML TO APK PRO, buat project, lalu buka Builder. Kosongkan Build Server URL dan tekan Build APK.
2. Tekan Download Source ZIP, lalu simpan.
3. Upload ZIP tersebut ke folder `incoming/` di repository (lewat browser atau `git add`).
4. Workflow "Konversi Source ZIP ke APK" berjalan otomatis. Unduh **APK-hasil-konversi** dari tab Actions.

Catatan: akun GitHub gratis memberi kuota build per bulan. Repository publik biasanya lebih longgar. Jika build gagal, buka log di tab Actions dan kirimkan bagian error-nya.
