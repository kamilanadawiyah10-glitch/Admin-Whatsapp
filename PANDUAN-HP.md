# 📱 Panduan Menjalankan Bot di HP Android (Gratis)

Semua yang dipakai di sini **gratis**. Hanya bisa di **Android** (iPhone tidak bisa).

> 💡 Paling bagus pakai **HP Android bekas** yang ditaruh di rumah sambil dicas terus.
> Tapi satu HP saja (HP yang juga dipakai untuk WhatsApp) juga bisa.

## 1. Install Termux
1. Buka **https://f-droid.org** di Chrome HP → download & install aplikasi F-Droid.
2. Di F-Droid, cari **Termux** → install.
   (Jangan pakai Termux dari Play Store, versinya sudah lama dan sering error.)

## 2. Siapkan Termux (cukup sekali)
Buka Termux, ketik baris berikut satu per satu, tekan Enter setiap selesai satu baris
(kalau ditanya `[Y/n]`, ketik `y` lalu Enter):
```
pkg update
pkg install nodejs git unzip
termux-setup-storage
```
`termux-setup-storage` akan meminta izin akses penyimpanan → **Izinkan**.

## 3. Ambil aplikasi bot
1. Di Chrome HP, buka repo **Admin-Whatsapp** di GitHub (login dulu, karena repo-nya private).
2. Pilih branch yang berisi aplikasi → tombol hijau **Code → Download ZIP**.
3. Kembali ke Termux, ketik:
```
cp ~/storage/downloads/Admin-Whatsapp-*.zip ~/bot.zip
unzip bot.zip
mv Admin-Whatsapp-* bot
cd bot
npm install
```
(Tunggu sampai selesai, bisa beberapa menit.)

## 4. Jalankan bot
```
termux-wake-lock
npm start
```
- `termux-wake-lock` menjaga supaya HP tidak mematikan Termux saat layar mati.
- Biarkan Termux tetap terbuka (boleh ditinggal ke aplikasi lain, **jangan ditutup/di-swipe**).

## 5. Atur kalimat & sambungkan WhatsApp
1. Buka Chrome → **http://localhost:3000**
2. Atur kalimat di tab **Sambutan & Menu** dan **FAQ** → **Simpan** → coba di tab **Coba Bot**.
3. Tab **Koneksi**:
   - **Kalau WhatsApp bot ada di HP lain** → scan QR.
   - **Kalau WhatsApp bot ada di HP yang sama** → isi nomor di bagian *Pakai kode* → **Minta kode** →
     buka WhatsApp → *Perangkat tertaut → Tautkan perangkat → Tautkan dengan nomor telepon saja* →
     masukkan kodenya.
4. Selesai ✅ Minta teman chat ke nomor itu untuk mencoba.

## Supaya bot tidak mati sendiri
- **Setelan HP → Aplikasi → Termux → Baterai → "Tidak dibatasi" / "Unrestricted"**.
- Di HP Xiaomi/Oppo/Vivo/Realme: aktifkan juga **Autostart** untuk Termux dan "kunci" Termux di daftar aplikasi terbaru.
- Usahakan HP sering dicas.

## Menyalakan lagi (misalnya setelah HP restart)
Buka Termux, lalu:
```
cd bot
termux-wake-lock
npm start
```
Tidak perlu scan/kode lagi; login WhatsApp tersimpan.

## Kalau ada masalah
| Masalah | Solusi |
|---|---|
| `npm: command not found` | ulangi `pkg install nodejs` |
| Bot berhenti membalas | cek Termux masih terbuka; jalankan lagi `npm start` |
| Mau ganti nomor bot | tab Koneksi → *Putuskan / ganti nomor* |
| Kode "Tunggu sebentar sampai QR muncul" | tunggu ±10 detik lalu tekan *Minta kode* lagi |
