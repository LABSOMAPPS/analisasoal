# Aplikasi Android "Analisa Soal"

Aplikasi Android untuk web Labsoma PPS (https://labsomapps.github.io/analisasoal/).
Aplikasi membuka halaman web tersebut di dalam aplikasi, jadi setiap kali index.html di GitHub
diperbarui, aplikasi di HP ikut terbaru tanpa perlu dipasang ulang.

## Fitur
- Logo dan nama **Analisa Soal**, layar pembuka (splash) dengan logo.
- **Tombol kembali seperti aplikasi Android biasa**:
  1. menutup jendela / popup yang sedang terbuka,
  2. menutup menu Cetak atau sidebar,
  3. kembali ke menu yang dibuka sebelumnya (mis. Rekap Kelas → Catatan → Rekap Fan),
  4. kembali ke Dashboard,
  5. di Dashboard: muncul "Tekan sekali lagi untuk keluar".
- **Notifikasi**:
  - ada data nilai baru (fan / abjad / santri bertambah atau nilai berubah),
  - pesan berhasil / gagal simpan saat aplikasi sedang ditinggal (di latar belakang),
  - pemberitahuan bila Code.gs perlu diperbarui,
  - unduhan selesai.
- **Cetak** semua form (Rekap Fan, Ringkasan 3 Soal Terendah, Catatan, dll.) lewat layanan cetak
  Android: bisa langsung ke printer atau **Simpan sebagai PDF**. Kertas A4 tegak/mendatar otomatis.
- Unduhan file tersimpan di folder **Download** HP.
- Halaman "Tidak ada koneksi internet" dengan tombol **Coba Lagi**.
- Tautan luar (WhatsApp, Google Sheets, email) dibuka di aplikasinya masing-masing.

## Membuat file APK lewat GitHub (tanpa Android Studio)
Folder ini (`android/`) dan file `.github/workflows/android-apk.yml` diletakkan di repo
**LABSOMAPPS/analisasoal**. Setiap kali ada perubahan di folder `android/`, GitHub otomatis membuat APK:
- **Actions → Build APK Analisa Soal**: tunggu tanda ✅ (sekitar 5 menit).
- APK siap diunduh di **Releases**: https://github.com/LABSOMAPPS/analisasoal/releases/latest
  (bisa dibuka langsung dari HP), juga di bagian **Artifacts** pada halaman run.
- Build manual: **Actions → Build APK Analisa Soal → Run workflow**.
- Nomor versi naik otomatis (1.0.1, 1.0.2, …) dan APK baru bisa dipasang menimpa yang lama.

## Membuat file APK (Android Studio)
1. Buka **Android Studio** → **File → Open** → pilih folder `AnalisaSoal` ini.
2. Tunggu proses **Gradle Sync** selesai (pertama kali butuh internet, beberapa menit).
   Bila diminta memasang SDK Platform 35 / Build Tools, klik **Install**.
3. Untuk mencoba: sambungkan HP (aktifkan *USB debugging*) lalu klik tombol ▶ **Run**.
4. Untuk file APK: menu **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
   Setelah selesai klik **locate**; filenya ada di `app/build/outputs/apk/debug/app-debug.apk`.
   Kirim file itu ke HP (WhatsApp / kabel) lalu pasang (izinkan "Instal dari sumber tidak dikenal").

### APK rilis (untuk dibagikan luas / Play Store)
**Build → Generate Signed App Bundle / APK** → pilih APK → **Create new…** untuk membuat kunci
(simpan file kunci dan kata sandinya baik-baik, dibutuhkan untuk setiap pembaruan) → pilih **release**.
Untuk Play Store pilih **Android App Bundle**.

## Mengubah pengaturan
| Yang diubah | Tempat |
|---|---|
| Alamat web | `app/src/main/java/.../MainActivity.kt` → `APP_URL` |
| Nama aplikasi | `app/src/main/res/values/strings.xml` → `app_name` |
| Warna | `app/src/main/res/values/colors.xml` |
| Versi aplikasi | otomatis dari nomor build GitHub Actions |
| Ikon | gambar `ic_launcher*.png` di folder `app/src/main/res/mipmap-*` |
| Perilaku tombol kembali / notifikasi | `app/src/main/assets/bridge.js` |

## Gambar
Folder `android-gambar/` (di zip):
- `logo-analisa-soal-1024.png`: logo besar
- `logo-dengan-nama.png`: logo dengan nama aplikasi
- `ikon-play-store-512.png`: ikon 512×512 untuk Google Play
