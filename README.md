# Ketuk2x (`shortdroid`)

**Aplikasi Android ultra-ringan (~36 KB) untuk ketuk cepat 2x mematikan layar, menyalakan layar, dan memunculkan sakelar volume — mendukung 2 Mode Izin (Mengambang ramah bank & Aksesibilitas), 2 Gaya Tombol (Area Tepi & Tombol Khusus), deteksi bahasa otomatis, serta pembaruan otomatis lewat GitHub Releases.**

---

## Kenapa Ketuk2x Dibuat?

Banyak pengguna HP Android — terutama HP keluaran lama, seri entry-level, atau ROM tertentu — mengalami masalah yang sama setiap hari:

- **Tidak ada fitur bawaan ketuk 2x** (*Double Tap to Wake / Sleep*), sehingga semua harus lewat tombol fisik.
- **Ada fitur ketuk 2x, tapi cuma bisa mematikan layar** — saat layar sudah mati, diketuk berkali-kali tetap tidak mau menyala.
- **Tombol power atau volume mulai keras / rusak**, atau ingin mengawetkan tombol fisik supaya tidak cepat jebol.
- **Aplikasi sejenis di Play Store** sering berukuran belasan hingga puluhan MB, penuh iklan, berat di RAM, dan **mewajibkan Layanan Aksesibilitas** — akibatnya setiap kali mau buka aplikasi mobile banking (BCA, Livin' by Mandiri, BRImo, SeaBank, dll.) harus repot mematikan Aksesibilitas dulu.

**Ketuk2x `v0.0.6` hadir sebagai solusi yang bersih, ringan, dan bebas ribet:**
Satu aplikasi berukuran **~36 KB** dengan tampilan **fullscreen** yang memberi kebebasan memilih **Mode Mengambang (100% ramah aplikasi bank)** atau **Mode Aksesibilitas (sidik jari langsung aktif, tombol opsional Shutdown & Restart terpisah, & tampil di Layar Kunci)**, dilengkapi **Tombol Khusus melayang**, **deteksi bahasa sistem otomatis (Indonesia / Inggris)**, dan **pembaruan otomatis dari GitHub Releases**.

---

## Fitur Utama

### 1. 2 Mode Izin (Pilih Sesuai Kebutuhan)
- **Mode Mengambang (Ramah Bank)** *(Default)*: memakai *Tampil di Atas Aplikasi Lain* + *Device Admin (`force-lock`)*. 100% aman dibuka bersamaan dengan aplikasi mobile banking (BCA, Livin', BRImo, SeaBank, dll.) dan bebas *Setelan dibatasi* Android 13–15. Mematikan layar di Layar Kunci tetap bisa lewat sensor ketuk 200Hz.
- **Mode Aksesibilitas**: memakai `AccessibilityService` (`GLOBAL_ACTION_LOCK_SCREEN`). Sidik jari/face unlock langsung aktif setelah layar dimatikan, area/tombol tetap tampil di Layar Kunci, dan tidak perlu Device Admin.

### 2. 2 Gaya Tombol (Matikan Layar, Volume, & Opsional Shutdown / Restart)
- **Area Tepi**: strip transparan di **Tepi Kiri** / **Tepi Kanan** (ketuk cepat 2x), dilengkapi peta pratinjau HP real-time.
- **Tombol Khusus**: tombol kaca melayang (**Biru = Matikan Layar**, **Hijau = Volume**, dan opsional **Merah = Shutdown**, **Oranye = Restart**) yang bisa diaktifkan/disembunyikan secara terpisah, ditahan & digeser ke posisi mana saja, dan diketuk 1x untuk memicu aksi *(Shutdown & Restart membuka dialog Daya bawaan Android via Aksesibilitas)*.
- **Tampilan In-App Fullscreen**: layar pengaturan aplikasi otomatis tampil layar penuh (immersive) dengan area aman kamera/notch.

### 3. Pembaruan Otomatis via GitHub Releases
- Otomatis memeriksa versi terbaru dari GitHub Releases saat aplikasi dibuka, serta tombol **Cek Pembaruan** manual — unduh & pasang APK langsung dari dalam aplikasi.

### 2. Ketuk 2x Nyalakan Layar (2 Mode)
Kenapa HP tanpa fitur bawaan biasanya tidak bisa dinyalakan dengan ketukan? Karena saat layar mati total, sistem mematikan daya *touchscreen*. Ketuk2x menyediakan **2 solusi nyata**:

| Mode | Cara Kerja | Cocok Untuk |
| :--- | :--- | :--- |
| **Sensor Ketuk** *(Rekomendasi)* | Layar benar-benar mati penuh. Sensor **Accelerometer 200Hz** mendeteksi ketukan cepat 2x pada kaca/bodi HP dan membangunkan layar lewat API resmi Android (`turnScreenOn`), dilengkapi **Proteksi Saku (Proximity)** agar tidak menyala sendiri di kantong. | Semua jenis layar (IPS LCD & AMOLED), baterai tetap hemat karena sensor otomatis berhenti saat layar menyala. |
| **Layar Hitam** | Layar ditutup warna hitam pekat (`#000000`) dengan kecerahan minimum. Sentuhan asli 2x di mana saja langsung menyalakan layar kembali. | Layar **AMOLED** atau pengguna yang ingin respons sentuhan kapasitif asli. |

### 3. Ketuk 2x Sakelar Volume
- Ketuk cepat 2x di **Tepi Kanan** (default) atau **Tepi Kiri** untuk langsung memunculkan panel/sakelar volume bawaan Android.
- Area ketuk Volume dan Matikan Layar otomatis saling bertukar agar tidak pernah bentrok.

---

## Teruji Langsung Di Perangkat Nyata

| Perangkat | Android | Matikan Layar | Nyalakan (Sensor Ketuk) | Sakelar Volume |
| :--- | :--- | :---: | :---: | :---: |
| **Infinix X6528B** | Android 13 | ✅ | ✅ | ✅ |
| **TECNO LG7n** | Android 12 (HiOS) | ✅ | ✅ | ✅ |
| **Realme RMX2101** | Android 11 (Realme UI) | ✅ | ✅ | ✅ |
| **Samsung SM-G610F (J7 Prime)** | Android 9 (One UI) | ✅ | ✅ | ✅ |

Kompatibel dengan **Android 7.0 (API 24)** hingga **Android 15 (API 35)**.

---

## Download & Cara Pasang

1. Unduh file APK terbaru dari halaman [**Releases (`v0.0.6`)**](../../releases/latest).
2. Install file `Ketuk2x-v0.0.6.apk` di HP Android Anda.
3. Buka aplikasi **Ketuk2x**, lalu aktifkan 2 izin standar (tanpa Aksesibilitas):
   - Tekan **Izinkan Tampil di Atas Aplikasi** → aktifkan untuk **Ketuk2x**.
   - Tekan **Aktifkan Izin Kunci Layar (Device Admin)** → aktifkan *(opsional jika memakai Mode Layar Hitam)*.
4. Aktifkan sakelar **Ketuk 2x Nyalakan Layar** dan pilih mode **Sensor Ketuk** (atur sensitivitas ke **Sedang** atau **Tinggi** sesuai selera).
5. *(Opsional namun disarankan)*: kecualikan **Ketuk2x** dari optimasi baterai HP agar sensor ketuk tetap responsif saat layar lama mati.
6. *(Catatan uninstall)*: jika suatu saat ingin menghapus aplikasi, nonaktifkan izin **Admin Perangkat** terlebih dahulu di Pengaturan HP.

---

## Kenapa Ukurannya Bisa ~36 KB?

- **100% Pure Java** + **Android Framework API** — tanpa AndroidX, tanpa Kotlin stdlib, tanpa Material Components, tanpa SDK iklan/analitik.
- UI dibangun secara programatis dengan komponen native Android + ikon vektor XML (`< 500 byte`).
- Dikompilasi langsung menggunakan toolchain resmi Android SDK (`aapt2`, `javac`, `d8 --release`, `zipalign`, `apksigner`).

---

## Build dari Source

Pastikan **JDK 11+** dan **Android SDK** (`ANDROID_HOME` dengan `platforms/android-35` & `build-tools/35.0.0`) sudah terpasang, lalu jalankan di PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

Hasil APK akan tersimpan di `dist/Ketuk2x-v0.0.6.apk`.
