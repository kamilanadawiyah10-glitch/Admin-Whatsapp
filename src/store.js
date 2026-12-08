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
      'Halo {nama}! 👋\nSelamat datang di *Hub UMK*.\nTerima kasih sudah menghubungi kami 🙏\n\n{menu}',
    judulMenu: 'Silakan pilih layanan dengan membalas *angkanya* saja:',
    penutupMenu: 'Ketik *menu* atau *0* kapan saja untuk kembali ke daftar ini.',
    penutupSubmenu: 'Balas angka lain untuk pilihan lainnya, atau ketik *0* untuk kembali ke menu utama.',
    kataKunciMenu: ['menu', 'mulai', 'start', '0'],
    menu: [
      {
        id: id(),
        kode: '1',
        judul: 'Pendaftaran',
        tipe: 'balas',
        balasan:
          'Pendaftaran *Hub UMK* sedang *DIBUKA* ✨\n\n(Tulis penjelasan pendaftaran di sini: siapa yang bisa daftar, syarat, dan manfaatnya.)\n\nDaftar melalui link berikut:\n👉 https://link-pendaftaran-kamu\n\nKetik *0* untuk kembali ke menu utama.',
        sub: [],
      },
      {
        id: id(),
        kode: '2',
        judul: 'Program',
        tipe: 'submenu',
        balasan: 'Berikut program-program *Hub UMK* 🚀\nBalas *angkanya* untuk melihat penjelasan:',
        sub: [
          { id: id(), kode: '1', judul: 'Pelatihan', balasan: '*Pelatihan*\n\n(Tulis penjelasan program pelatihan di sini.)' },
          { id: id(), kode: '2', judul: 'Akses Pasar', balasan: '*Akses Pasar*\n\n(Tulis penjelasan program akses pasar di sini.)' },
          { id: id(), kode: '3', judul: 'Bootcamp', balasan: '*Bootcamp*\n\n(Tulis penjelasan program bootcamp di sini.)' },
          { id: id(), kode: '4', judul: 'Studi Banding', balasan: '*Studi Banding*\n\n(Tulis penjelasan program studi banding di sini.)' },
          { id: id(), kode: '5', judul: 'Co-Working Space', balasan: '*Co-Working Space*\n\n(Tulis penjelasan co-working space di sini: lokasi, fasilitas, jam buka.)' },
          { id: id(), kode: '6', judul: 'Basecamp Milenial', balasan: '*Basecamp Milenial*\n\n(Tulis penjelasan Basecamp Milenial di sini.)' },
        ],
      },
      {
        id: id(),
        kode: '3',
        judul: 'Kemitraan / Kerja Sama Bisnis',
        tipe: 'balas',
        balasan:
          '*Kemitraan & Kerja Sama Bisnis* 🤝\n\nLayanan ini untuk *perusahaan / instansi* yang ingin bermitra dengan Hub UMK (bukan untuk pendaftaran UMKM).\n\n(Tulis bentuk kerja sama yang tersedia di sini.)\n\nSilakan kirim proposal / profil perusahaan ke:\n📧 email@contoh.com\n\nKetik *0* untuk kembali ke menu utama.',
        sub: [],
      },
      {
        id: id(),
        kode: '4',
        judul: 'Pemesanan',
        tipe: 'balas',
        balasan:
          'Untuk *pemesanan*, silakan langsung hubungi nomor khusus pemesanan kami 🛒\n\n👉 https://wa.me/6281234567890\n(ketuk link di atas untuk langsung chat)\n\nKetik *0* untuk kembali ke menu utama.',
        sub: [],
      },
      {
        id: id(),
        kode: '5',
        judul: 'Bicara dengan Admin',
        tipe: 'admin',
        balasan: 'Baik {nama}, pesanmu sudah kami teruskan ke admin. Silakan tulis pertanyaanmu, admin akan segera membalas 🙏',
        sub: [],
      },
    ],
    faq: [
      {
        id: id(),
        pertanyaan: 'Cara daftar',
        kataKunci: ['daftar', 'mendaftar', 'pendaftaran', 'gabung', 'join', 'registrasi'],
        jawaban: 'Untuk info dan link pendaftaran, balas *1* ya {nama} 😊',
      },
      {
        id: id(),
        pertanyaan: 'Pesan / beli produk',
        kataKunci: ['pesan', 'order', 'beli', 'pemesanan', 'harga', 'harganya'],
        jawaban: 'Untuk pemesanan, silakan hubungi nomor pemesanan kami: https://wa.me/6281234567890 🛒',
      },
      {
        id: id(),
        pertanyaan: 'Lokasi / alamat',
        kataKunci: ['lokasi', 'lokasinya', 'alamat', 'alamatnya', 'dimana', 'di mana'],
        jawaban: 'Alamat kami: (tulis alamat lengkap di sini)\n📍 Google Maps: (link maps)',
      },
      {
        id: id(),
        pertanyaan: 'Ucapan terima kasih',
        kataKunci: ['terima kasih', 'makasih', 'thanks', 'thank you'],
        jawaban: 'Sama-sama {nama}! 😊',
      },
    ],
    tidakDimengerti: 'Maaf, aku belum mengerti maksudmu 🙏\n\n{menu}',
    jamAdmin: {
      aktif: true,
      mulai: '08:00',
      selesai: '16:00',
      hari: [1, 2, 3, 4, 5],
      pesan:
        'Mohon maaf {nama} 🙏 Admin hanya bisa dihubungi *Senin–Jumat pukul 08.00–16.00*.\nSilakan chat lagi di jam tersebut, atau pilih menu lain:\n\n{menu}',
    },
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
      tipe: ['admin', 'submenu'].includes(m.tipe) ? m.tipe : 'balas',
      balasan: String(m.balasan ?? ''),
      sub: (Array.isArray(m.sub) ? m.sub : [])
        .filter((x) => x && String(x.kode ?? '').trim())
        .map((x) => ({ id: x.id || id(), kode: String(x.kode).trim(), judul: String(x.judul ?? ''), balasan: String(x.balasan ?? '') })),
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
