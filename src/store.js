// Penyimpanan pengaturan bot (data/config.json)
import fs from 'node:fs';
import path from 'node:path';

const DATA_DIR = path.resolve('data');
const FILE = path.join(DATA_DIR, 'config.json');

let uid = 0;
const id = () => `${Date.now().toString(36)}${(uid++).toString(36)}`;

export function defaultConfig() {
  return {
    bot: {
      aktif: true,
      abaikanGrup: true,
      jedaSesiJam: 12,
      jedaAdminMenit: 30,
      jedaKetikDetik: 1,
    },
    sambutan:
      'Halo {nama}! 👋\nSelamat datang di *Nama Usaha Kamu*.\nTerima kasih sudah menghubungi kami 🙏\n\n{menu}',
    judulMenu: 'Silakan pilih menu dengan membalas *angkanya* saja:',
    penutupMenu: 'Ketik *menu* kapan saja untuk kembali ke daftar ini.',
    kataKunciMenu: ['menu', 'mulai', 'start', '0'],
    menu: [
      {
        id: id(),
        kode: '1',
        judul: 'Info Pendaftaran',
        tipe: 'balas',
        balasan:
          'Pendaftaran sedang *DIBUKA* ✨\n\nCara daftar:\n1. Isi formulir: (link formulir)\n2. Lakukan pembayaran\n3. Kirim bukti bayar ke nomor ini\n\nSetelah itu kamu akan dimasukkan ke grup kelas. 😊',
      },
      {
        id: id(),
        kode: '2',
        judul: 'Biaya & Paket',
        tipe: 'balas',
        balasan: 'Berikut pilihan paket kami:\n\n• Paket A — Rp xxx\n• Paket B — Rp xxx\n\nPembayaran via transfer bank / e-wallet.',
      },
      {
        id: id(),
        kode: '3',
        judul: 'Jadwal',
        tipe: 'balas',
        balasan: 'Jadwal kelas:\n• Senin & Rabu, 19.00–20.30\n• Sabtu, 09.00–10.30',
      },
      {
        id: id(),
        kode: '4',
        judul: 'Bicara dengan Admin',
        tipe: 'admin',
        balasan: 'Baik {nama}, pesanmu sudah kami teruskan ke admin. Mohon tunggu sebentar ya 🙏',
      },
    ],
    faq: [
      {
        id: id(),
        pertanyaan: 'Berapa harganya?',
        kataKunci: ['harga', 'harganya', 'biaya', 'biayanya', 'price', 'pricelist'],
        jawaban: 'Biaya mulai dari Rp xxx. Ketik *2* untuk melihat semua paket ya.',
      },
      {
        id: id(),
        pertanyaan: 'Lokasinya di mana?',
        kataKunci: ['lokasi', 'lokasinya', 'alamat', 'alamatnya', 'dimana', 'di mana'],
        jawaban: 'Kelas kami berlangsung *online* lewat Zoom, jadi bisa ikut dari mana saja 🌏',
      },
      {
        id: id(),
        pertanyaan: 'Ucapan terima kasih',
        kataKunci: ['terima kasih', 'makasih', 'thanks', 'thank you'],
        jawaban: 'Sama-sama {nama}! 😊',
      },
    ],
    tidakDimengerti: 'Maaf, aku belum mengerti maksudmu 🙏\n\n{menu}',
    jamKerja: {
      aktif: false,
      mulai: '08:00',
      selesai: '17:00',
      hari: [1, 2, 3, 4, 5, 6],
      pesan: 'Saat ini di luar jam operasional (Senin–Sabtu, 08.00–17.00). Admin akan membalas di jam kerja, tapi kamu tetap bisa memakai menu otomatis di bawah ini.',
    },
  };
}

// Gabungkan config tersimpan dengan default supaya kolom baru selalu ada.
function merge(def, val) {
  if (Array.isArray(def)) return Array.isArray(val) ? val : def;
  if (def && typeof def === 'object') {
    const out = {};
    for (const k of Object.keys(def)) out[k] = merge(def[k], val?.[k]);
    return out;
  }
  return val === undefined || val === null ? def : val;
}

export function normalizeConfig(cfg) {
  const c = merge(defaultConfig(), cfg);
  c.menu = c.menu
    .filter((m) => m && String(m.kode ?? '').trim())
    .map((m) => ({
      id: m.id || id(),
      kode: String(m.kode).trim(),
      judul: String(m.judul ?? ''),
      tipe: m.tipe === 'admin' ? 'admin' : 'balas',
      balasan: String(m.balasan ?? ''),
    }));
  c.faq = c.faq
    .filter((f) => f)
    .map((f) => ({
      id: f.id || id(),
      pertanyaan: String(f.pertanyaan ?? ''),
      kataKunci: (Array.isArray(f.kataKunci) ? f.kataKunci : String(f.kataKunci ?? '').split(','))
        .map((k) => String(k).trim())
        .filter(Boolean),
      jawaban: String(f.jawaban ?? ''),
    }));
  c.kataKunciMenu = c.kataKunciMenu.map((k) => String(k).trim()).filter(Boolean);
  return c;
}

export function loadConfig() {
  try {
    return normalizeConfig(JSON.parse(fs.readFileSync(FILE, 'utf8')));
  } catch {
    const c = defaultConfig();
    saveConfig(c);
    return c;
  }
}

export function saveConfig(cfg) {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  const c = normalizeConfig(cfg);
  fs.writeFileSync(FILE, JSON.stringify(c, null, 2));
  return c;
}
