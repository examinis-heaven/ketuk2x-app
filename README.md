# Ketuk2x (`shortdroid`)

**Aplikasi Android ultra-ringan (~28 KB) untuk ketuk cepat 2x mematikan layar, menyalakan layar, dan memunculkan sakelar volume — tanpa iklan, tanpa internet, tanpa library eksternal.**

---

## Kenapa Ketuk2x Dibuat?

Banyak pengguna HP Android — terutama HP keluaran lama, seri entry-level, atau ROM tertentu — mengalami masalah yang sama setiap hari:

- **Tidak ada fitur bawaan ketuk 2x** (*Double Tap to Wake / Sleep*), sehingga semua harus lewat tombol fisik.
- **Ada fitur ketuk 2x, tapi cuma bisa mematikan layar** — saat layar sudah mati, diketuk berkali-kali tetap tidak mau menyala.
- **Tombol power atau volume mulai keras / rusak**, atau ingin mengawetkan tombol fisik supaya tidak cepat jebol.
- **Aplikasi sejenis di Play Store** sering berukuran belasan hingga puluhan MB, penuh iklan, berat di RAM, dan banyak yang gagal menyalakan layar di Android modern (Android 10–15) karena pembatasan sistem.

**Ketuk2x hadir sebagai solusi yang sederhana dan langsung bekerja:**
Satu aplikasi kecil berukuran **~28 KB** (lebih kecil dari satu foto WhatsApp!) yang bisa mematikan layar, menyalakan layar saat HP mati, sekaligus memunculkan sakelar volume hanya dengan ketuk cepat 2x.

---

## Fitur Utama

### 1. Ketuk 2x Matikan Layar
- Strip transparan tipis di **Status Bar Atas** (default), **Tepi Kanan**, atau **Tepi Kiri**.
- **Geser turun di status bar tetap membuka panel notifikasi** seperti biasa.
- Mematikan layar dengan `GLOBAL_ACTION_LOCK_SCREEN` (Android 9+) sehingga **sidik jari & face unlock tetap berfungsi normal** (fallback `DeviceAdmin` untuk Android 7–8).

### 2. Ketuk 2x Nyalakan Layar (2 Mode)
Kenapa HP tanpa fitur bawaan biasanya tidak bisa dinyalakan dengan ketukan? Karena saat layar mati total, sistem mematikan daya *touchscreen*. Ketuk2x menyediakan **2 solusi nyata**:

| Mode | Cara Kerja | Cocok Untuk |
| :--- | :--- | :--- |
| **Sensor Ketuk** *(Rekomendasi)* | Layar benar-benar mati penuh. Sensor **Accelerometer 200Hz** mendeteksi ketukan cepat 2x pada kaca/bodi HP dan membangunkan layar lewat API resmi Android (`turnScreenOn`), dilengkapi **Proteksi Saku (Proximity)** agar tidak menyala sendiri di kantong. | Semua jenis layar (IPS LCD & AMOLED), baterai tetap hemat karena sensor otomatis berhenti saat layar menyala. |
| **Layar Hitam** | Layar ditutup warna hitam pekat (`#000000`) dengan kecerahan minimum. Sentuhan asli 2x di mana saja langsung menyalakan layar kembali. | Layar **AMOLED** atau pengguna yang ingin respons sentuhan kapasitif asli. |

### 3. Ketuk 2x Sakelar Volume
- Ketuk cepat 2x di **Tepi Kanan** (dekat tombol volume fisik), **Tepi Kiri**, atau **Status Bar** untuk langsung memunculkan panel/sakelar volume bawaan Android.
- Area ketuk Volume dan Matikan Layar otomatis saling bertukar jika dipilih di posisi yang sama agar tidak pernah bentrok.

---

## Teruji Langsung Di Perangkat Nyata

| Perangkat | Android | Matikan Layar | Nyalakan (Sensor Ketuk) | Sakelar Volume |
| :--- | :--- | :---: | :---: | :---: |
| **TECNO LG7n** | Android 12 (HiOS) | ✅ | ✅ | ✅ |
| **Samsung SM-G610F (J7 Prime)** | Android 9 (One UI) | ✅ | ✅ | ✅ |

Kompatibel dengan **Android 7.0 (API 24)** hingga **Android 15 (API 35)**.

---

## Download & Cara Pasang

1. Unduh file APK dari halaman [**Releases (`v0.0.1`)**](../../releases/latest).
2. Install file `Ketuk2x-v0.0.1.apk` di HP Android Anda.
3. Buka aplikasi **Ketuk2x** lalu tekan **Aktifkan Layanan Aksesibilitas**:
   - **Android 10–12 / HiOS / MIUI**: pilih **Ketuk2x Matikan Layar** → aktifkan.
   - **Samsung (Android 9+)**: buka **Layanan yang diinstal** (*Installed services*) → **Ketuk2x Matikan Layar** → aktifkan.
   - **Android 13+**: jika tombol aksesibilitas terkunci (*Setelan dibatasi*), buka **Info Aplikasi Ketuk2x → ikon titik tiga (⋮) kanan atas → Izinkan setelan terbatas**, lalu aktifkan kembali.
4. Aktifkan sakelar **Ketuk 2x Nyalakan Layar** dan pilih mode **Sensor Ketuk** (atur sensitivitas ke **Sedang** atau **Tinggi** sesuai selera).
5. *(Opsional namun disarankan)*: kecualikan **Ketuk2x** dari optimasi baterai HP agar sensor ketuk tetap responsif saat layar lama mati.

---

## Kenapa Ukurannya Bisa ~28 KB?

- **100% Pure Java** + **Android Framework API** — tanpa AndroidX, tanpa Kotlin stdlib, tanpa Material Components, tanpa SDK iklan/analitik.
- UI dibangun secara programatis dengan komponen native Android + ikon vektor XML (`< 500 byte`).
- Dikompilasi langsung menggunakan toolchain resmi Android SDK (`aapt2`, `javac`, `d8 --release`, `zipalign`, `apksigner`).

---

## Build dari Source

Pastikan **JDK 11+** dan **Android SDK** (`ANDROID_HOME` dengan `platforms/android-35` & `build-tools/35.0.0`) sudah terpasang, lalu jalankan di PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

Hasil APK akan tersimpan di `dist/Ketuk2x-v0.0.1.apk`.
