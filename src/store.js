// Penyimpanan pengaturan bot (data/config.json)
import fs from 'node:fs';
import path from 'node:path';

const DATA_DIR = path.resolve('data');
const FILE = path.join(DATA_DIR, 'config.json');

let uid = 0; // id unik untuk menu/FAQ
const id = () => `${Date.now().toString(36)}${(uid++).toString(36)}`;

// Isi bawaan ada di public/default-config.json (dipakai juga oleh aplikasi Android)
const DEFAULT = JSON.parse(fs.readFileSync(path.resolve(import.meta.dirname, '../public/default-config.json'), 'utf8'));

export function defaultConfig() {
  return normalizeConfig(structuredClone(DEFAULT));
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
  const c = merge(DEFAULT, cfg);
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
