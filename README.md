# KalkulatorQ

Kalkulator serbaguna lengkap untuk Android, aplikasi saudara
[DompetQ](https://github.com/armpxz/DompetQ).
Bekerja offline untuk semua perhitungan, tanpa akun, iklan, analitik, atau
pelacakan. Internet hanya dipakai memeriksa update di GitHub bila
notifikasi update dinyalakan.

## Fitur

- **Kalkulator** standar dan saintifik (DEG/RAD, sin/cos/tan dan inversnya,
  ln/log, akar, pangkat, faktorial, π, e, memori MC/MR/M+/M−, Ans,
  pratinjau hasil langsung, salin hasil, dukungan keyboard)
- **Konversi** 11 kategori satuan: panjang, berat, suhu, luas, volume,
  kecepatan, waktu, data, energi, tekanan, sudut
- **Persen**: diskon + pajak, persen dari angka, perubahan persen
- **Keuangan**: simulasi cicilan (efektif/flat), tabungan bunga majemuk,
  bagi tagihan
- **Kesehatan**: BMI dengan indikator skala dan rentang berat ideal
  (kg/cm atau lb/inci), BMR, TDEE dan kebutuhan kalori harian berdasarkan
  tingkat aktivitas, berat badan ideal, perkiraan lemak tubuh, kebutuhan
  air minum harian, zona detak jantung latihan, dan tanggal perkiraan
  lahir dari HPHT. Hasil kesehatan adalah perkiraan umum, bukan nasihat
  medis.
- **Lainnya** berisi alat lanjutan: grafik fungsi f(x), persamaan kuadrat dan linear,
  kalkulator pecahan, matriks 2×2 (determinan, invers, tambah, kali),
  statistik dasar (rata-rata, median, modus, simpangan baku), dan mode
  programmer (BIN/OCT/DEC/HEX, AND/OR/XOR/NOT, geser bit)
- Timer hitung mundur dengan notifikasi selesai, umur & selisih
  tanggal, dan kurs mata uang manual juga ada di **Lainnya**
- **Notifikasi** lengkap beserta izinnya: diminta saat pertama kali
  dibuka (boleh ditolak), pengingat minum air berkala (interval
  30/60/90/120 menit), pengingat kesehatan harian pada jam pilihan
  (default 08.00), notifikasi hasil perhitungan, notifikasi update
  versi baru dari GitHub, dan
  notifikasi timer selesai — masing-masing bisa dinyalakan/dimatikan di
  Pengaturan, ada jam tenang 22.00–07.00 untuk pengingat berkala
- **Riwayat** perhitungan tersimpan lokal; hasil bisa dipakai lagi,
  dihapus per item, atau dibersihkan
- **Pengaturan**: 9 tema (Terang, Gelap, Anime, Sakura, Cyberpunk,
  Samudra, Hutan, Senja, Galaksi), 6 bahasa (Indonesia, English, Melayu,
  Español, 中文, 日本語), pilihan mata uang (IDR, USD, EUR, GBP, JPY,
  SGD, MYR, CNY, AUD), Tentang, dan
  [Kebijakan Privasi](PRIVACY.md)

build with 💕 by Aliffatur

## Unduh

APK rilis terbaru ada di
[halaman Releases](https://github.com/armpxz/KalkulatorQ/releases).

## Build

Butuh JDK 17 dan Android SDK (platform + build-tools), lalu:

```bash
KS_PASS='kata-sandi-keystore-lokalmu' ./build.sh
```

Hasilnya `KalkulatorQ.apk` (package `com.kalkulatorq.app`, versi 1.1.2).
Build pertama membuat keystore lokal `keystore.jks` dengan kata sandi dari
`KS_PASS`; build berikutnya memakai keystore yang sama supaya APK baru
bisa menimpa versi lama. **Jangan unggah keystore atau kata sandinya ke
GitHub atau mana pun** — `.gitignore` sudah mengecualikannya.

Uji logika dan antarmuka:

```bash
node test/test-logic.js
node test/test-dom.js
```

## Lisensi

MIT — lihat [LICENSE](LICENSE).

## Play Store

Bahan listing, catatan Data safety, dan grafis fitur ada di folder
[`play-store/`](play-store/). Catatan jujur kesiapan Play Store:

- Target SDK saat ini 34 (tertinggi yang didukung SDK terpasang di
  lingkungan build ini); syarat Play terbaru untuk aplikasi baru adalah
  target API 36, jadi platform/build-tools 36 perlu dipasang dulu.
- File `.aab` untuk upload Play Store membutuhkan bundletool/Gradle;
  build saat ini menghasilkan APK bertanda tangan.
- Versi GitHub boleh memakai notifikasi update dari GitHub, tetapi versi
  yang diterbitkan di Play Store harus memakai mekanisme update Play
  Store, bukan unduh APK dari GitHub.
