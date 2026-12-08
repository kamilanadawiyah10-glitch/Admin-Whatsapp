# 🤖 Bot Balas Otomatis WhatsApp + Panel Admin

Aplikasi untuk membalas chat WhatsApp secara otomatis. **Semua kalimat bisa diubah** lewat panel admin di browser.

## Fitur
- 👋 **Sambutan otomatis** saat orang pertama kali chat (dengan nama pengirim `{nama}`)
- 📋 **Menu bernomor**: pelanggan cukup balas `1`, `2`, `3`… (Pendaftaran, Program, Kemitraan, Pemesanan, Admin)
- 📂 **Submenu**: misalnya *Program* → Pelatihan, Akses Pasar, Bootcamp, Studi Banding, Co-Working Space, Basecamp Milenial
- 🔗 **Arahkan ke nomor lain** (misalnya nomor pemesanan) dengan link `https://wa.me/628xxxx`
- ⏰ **Jam layanan admin**: "Bicara dengan Admin" hanya dialihkan di jam yang kamu tentukan
- 🙋 **Alihkan ke admin**: menu khusus yang membuat bot berhenti, supaya kamu bisa membalas sendiri
- ❓ **FAQ berdasarkan kata kunci**: misalnya pesan berisi "harga" atau "biaya" → jawaban otomatis
- 🤫 **Bot otomatis diam** kalau kamu membalas manual dari HP (supaya tidak menyela)
- 🕗 **Jam operasional** (opsional): pesan khusus di luar jam kerja
- 💬 **Coba Bot**: uji semua balasan di browser **tanpa** menyambungkan WhatsApp
- 📜 Riwayat pesan terbaru

## 📲 Versi aplikasi Android (APK) — paling mudah

Download: **https://github.com/kamilanadawiyah10-glitch/Admin-Whatsapp/releases/download/apk-terbaru/BotBalasWA.apk**

1. Buka link di atas di Chrome HP → download → buka file `BotBalasWA.apk` → **Install**
   (jika diminta, izinkan "Instal aplikasi tidak dikenal" untuk Chrome).
2. Buka aplikasi **Bot Balas WA** → tab **Koneksi** → ikuti langkahnya:
   izinkan **akses notifikasi** dan **jangan batasi baterai**.
   - Android 13+: jika izin notifikasi tidak bisa diaktifkan, buka **Info aplikasi → ⋮ → Izinkan setelan terbatas**.
3. Atur kalimat di tab **Sambutan & Menu** / **FAQ** → **Simpan** → coba di tab **Coba Bot**.
4. Minta teman chat ke nomor WhatsApp Business kamu.

Cara kerja: aplikasi membaca notifikasi **WhatsApp Business** lalu membalas lewat tombol "Balas" di notifikasi.
Notifikasi WhatsApp Business harus menyala; chat yang sedang terbuka di layar tidak dibalas; hanya teks.
APK dibuat otomatis oleh GitHub Actions setiap ada perubahan (folder `android/` dan `public/`).

## Cara menjalankan (versi komputer / Termux)

> 📱 **Mau gratis di HP Android?** Ikuti **[PANDUAN-HP.md](PANDUAN-HP.md)**.

1. Install **Node.js 20 atau lebih baru**: https://nodejs.org
2. Download/clone folder ini, lalu buka terminal di dalamnya:
   ```bash
   npm install
   ```
3. **Coba dulu tanpa WhatsApp** (untuk mengatur kalimat):
   ```bash
   npm run uji
   ```
   Buka http://localhost:3000 → tab **Sambutan & Menu**, **FAQ**, lalu **Coba Bot**.
4. **Jalankan sungguhan**:
   ```bash
   npm start
   ```
   Buka http://localhost:3000 → tab **Koneksi** → scan QR dari WhatsApp
   (*Setelan → Perangkat tertaut → Tautkan perangkat*). QR juga muncul di terminal.
   Kalau bot dan WhatsApp ada di HP yang sama, pakai **Minta kode** (tanpa scan QR).

Bot hanya membalas **selama aplikasi ini menyala**. Supaya aktif 24 jam, jalankan di komputer/laptop
yang selalu nyala atau di VPS (misalnya dengan `pm2 start src/server.js --name bot-wa`).

### Opsi
| Variabel | Fungsi |
|---|---|
| `PORT=8080` | ganti port panel admin (bawaan 3000) |
| `ADMIN_PASSWORD=rahasia` | panel admin minta password (wajib jika dipasang di VPS/internet) |

## Kode yang bisa dipakai di kalimat
- `{nama}` → nama WhatsApp pengirim
- `{menu}` → daftar menu
- Format WhatsApp: `*tebal*`, `_miring_`, `~coret~`

## Urutan cara bot membalas
1. Chat baru (atau setelah lama tidak chat) → **pesan sambutan** (+ pesan di luar jam kerja jika aktif)
2. Pesan = kata menu (`menu`, `0`, …) → tampilkan menu
3. Sedang di dalam submenu & pesan = kode pilihan submenu → penjelasan pilihan itu
4. Pesan = kode menu (`1`, `2`, …) → balasan menu / daftar submenu / alihkan ke admin (jika di jam layanan admin)
5. Pesan mengandung kata kunci FAQ → jawaban FAQ
6. Selain itu → pesan "tidak dimengerti"

## Penyimpanan
- `data/config.json` — semua kalimat & pengaturan (bisa di-backup)
- `auth/` — sesi login WhatsApp (**jangan dibagikan**; hapus folder ini untuk ganti nomor)

## ⚠️ Catatan penting
Aplikasi ini memakai WhatsApp Web (library [Baileys](https://github.com/WhiskeySockets/Baileys)), bukan API resmi.
Untuk membalas pelanggan yang chat duluan biasanya aman, tetapi **jangan dipakai untuk kirim pesan massal/spam**
karena nomor bisa diblokir WhatsApp. Sebaiknya gunakan nomor WhatsApp Business khusus usaha.

## Tes
```bash
npm test
```
