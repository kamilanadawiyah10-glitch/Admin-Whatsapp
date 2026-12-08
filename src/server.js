import express from 'express';
import path from 'node:path';
import { Engine } from './engine.js';
import { loadConfig, saveConfig, defaultConfig } from './store.js';
import { WhatsApp } from './whatsapp.js';

const PORT = Number(process.env.PORT) || 3000;
const PASSWORD = process.env.ADMIN_PASSWORD || '';
const NO_WA = process.argv.includes('--tanpa-wa');

let config = loadConfig();
const getConfig = () => config;

const riwayat = [];
const log = (e) => {
  riwayat.push({ waktu: Date.now(), ...e });
  if (riwayat.length > 300) riwayat.shift();
};

const engine = new Engine(getConfig);
const simEngine = new Engine(getConfig);
const wa = new WhatsApp({ engine, getConfig, log });

const app = express();
app.use(express.json({ limit: '1mb' }));

if (PASSWORD) {
  app.use((req, res, next) => {
    const [, b64 = ''] = (req.headers.authorization || '').split(' ');
    const pass = Buffer.from(b64, 'base64').toString().split(':').slice(1).join(':');
    if (pass === PASSWORD) return next();
    res.set('WWW-Authenticate', 'Basic realm="Admin Bot WA"').status(401).send('Perlu password');
  });
}

app.use(express.static(path.resolve('public')));

app.get('/api/config', (req, res) => res.json(config));
app.put('/api/config', (req, res) => {
  config = saveConfig(req.body);
  res.json(config);
});
app.post('/api/config/reset', (req, res) => {
  config = saveConfig(defaultConfig());
  res.json(config);
});

app.get('/api/status', (req, res) =>
  res.json(NO_WA ? { state: 'mode_uji', pesan: 'Mode uji: WhatsApp tidak disambungkan' } : wa.status),
);
app.post('/api/kode', async (req, res) => {
  try {
    res.json({ kode: await wa.requestPairingCode(req.body?.nomor) });
  } catch (e) {
    res.status(400).json({ error: e.message });
  }
});
app.post('/api/logout', async (req, res) => {
  await wa.logout();
  res.json({ ok: true });
});
app.get('/api/riwayat', (req, res) => res.json(riwayat.slice(-150).reverse()));

app.post('/api/simulasi', (req, res) => {
  const { teks = '', nama = 'Pelanggan', reset = false, menitBerlalu = 0 } = req.body || {};
  if (reset) {
    simEngine.reset('sim');
    return res.json({ replies: [], note: 'Percakapan simulasi diulang dari awal' });
  }
  const s = simEngine.session('sim');
  if (menitBerlalu) {
    s.lastSeen -= menitBerlalu * 60_000;
    s.pausedUntil -= menitBerlalu * 60_000;
    if (!teks) return res.json({ replies: [] });
  }
  res.json(simEngine.handle('sim', teks, { nama }));
});

app.listen(PORT, () => {
  console.log(`\n🟢 Panel admin: http://localhost:${PORT}\n`);
  if (!NO_WA) wa.start().catch((e) => console.error('Gagal menyambung WhatsApp:', e));
});
