# Data safety — KalkulatorQ (bahan isian Play Console)

- Apakah aplikasi mengumpulkan atau membagikan data pengguna yang
  diwajibkan? **Tidak.** KalkulatorQ tidak mengumpulkan data pribadi.
- Data yang tersimpan: riwayat perhitungan dan pengaturan (tema, bahasa,
  mata uang, notifikasi) hanya tersimpan lokal di perangkat pengguna.
- Data kesehatan yang dimasukkan (berat, tinggi, umur, lingkar tubuh,
  tanggal haid terakhir) hanya dipakai untuk perhitungan di perangkat,
  tidak dikirim ke server mana pun dan tidak dibagikan.
- Jaringan: aplikasi memeriksa release terbaru di GitHub
  (api.github.com) untuk notifikasi update versi GitHub. Tidak ada data
  pribadi yang dikirim dalam pemeriksaan itu. Catatan: versi yang
  diterbitkan di Play Store harus memakai mekanisme update Play Store,
  bukan unduh APK dari GitHub, dan pemeriksaan ini sebaiknya dimatikan
  pada build Play Store.
- Iklan: tidak ada. Analitik/pelacakan: tidak ada. Akun: tidak ada.
- Izin: POST_NOTIFICATIONS (pengingat air/kesehatan, update, timer —
  diminta saat pertama dibuka, bisa ditolak dan diatur di Pengaturan),
  INTERNET (cek update GitHub), RECEIVE_BOOT_COMPLETED (jadwalkan ulang
  pengingat setelah reboot). Tidak ada izin lokasi, kontak, kamera,
  mikrofon, atau penyimpanan.
- Penghapusan data: menghapus data aplikasi atau mencopot aplikasi
  menghapus riwayat dan pengaturan lokal.
- Kebijakan privasi: PRIVACY.md di repo ini.
- Target usia: umum/semua umur; tidak ditujukan khusus untuk anak.
- Rating konten: alat hitung, tanpa konten kekerasan/dewasa/judi.
