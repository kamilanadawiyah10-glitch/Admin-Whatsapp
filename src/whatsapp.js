// Koneksi ke WhatsApp (lewat WhatsApp Web / perangkat tertaut) memakai Baileys.
import fs from 'node:fs';
import path from 'node:path';
import pino from 'pino';
import QRCode from 'qrcode';
import makeWASocket, {
  Browsers,
  DisconnectReason,
  fetchLatestBaileysVersion,
  useMultiFileAuthState,
} from '@whiskeysockets/baileys';

const AUTH_DIR = path.resolve('auth');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function textOf(message) {
  const m = message || {};
  const inner = m.ephemeralMessage?.message || m.viewOnceMessage?.message || m;
  return (
    inner.conversation ||
    inner.extendedTextMessage?.text ||
    inner.imageMessage?.caption ||
    inner.videoMessage?.caption ||
    inner.documentMessage?.caption ||
    inner.buttonsResponseMessage?.selectedButtonId ||
    inner.listResponseMessage?.singleSelectReply?.selectedRowId ||
    inner.templateButtonReplyMessage?.selectedId ||
    ''
  );
}

export class WhatsApp {
  constructor({ engine, getConfig, log }) {
    this.engine = engine;
    this.getConfig = getConfig;
    this.log = log;
    this.status = { state: 'memulai', qr: null, nomor: null, pesan: '' };
    this.sentByBot = new Set();
    this.sock = null;
  }

  async start() {
    const { state, saveCreds } = await useMultiFileAuthState(AUTH_DIR);
    let version;
    try {
      ({ version } = await fetchLatestBaileysVersion());
    } catch {
      /* pakai versi bawaan */
    }

    const sock = makeWASocket({
      version,
      auth: state,
      logger: pino({ level: 'silent' }),
      browser: Browsers.ubuntu('Chrome'),
      markOnlineOnConnect: false,
      syncFullHistory: false,
    });
    this.sock = sock;

    sock.ev.on('creds.update', saveCreds);

    sock.ev.on('connection.update', async ({ connection, lastDisconnect, qr }) => {
      if (qr) {
        this.status = { state: 'menunggu_qr', qr: await QRCode.toDataURL(qr), nomor: null, pesan: 'Scan QR dengan WhatsApp' };
        console.log('\nScan QR ini dengan WhatsApp (Perangkat Tertaut > Tautkan Perangkat),');
        console.log('atau buka panel admin di browser:\n');
        console.log(await QRCode.toString(qr, { type: 'terminal', small: true }));
      }
      if (connection === 'open') {
        const nomor = sock.user?.id?.split(':')[0]?.split('@')[0] || null;
        this.status = { state: 'terhubung', qr: null, nomor, pesan: 'Bot aktif dan siap membalas' };
        console.log(`✅ Terhubung sebagai ${nomor}`);
      }
      if (connection === 'close') {
        const code = lastDisconnect?.error?.output?.statusCode;
        if (code === DisconnectReason.loggedOut) {
          console.log('Logout dari WhatsApp. Menyiapkan QR baru...');
          fs.rmSync(AUTH_DIR, { recursive: true, force: true });
        }
        this.status = { state: 'terputus', qr: null, nomor: null, pesan: 'Terputus, menyambung ulang...' };
        if (this.sock === sock) setTimeout(() => this.start().catch(console.error), 2000);
      }
    });

    sock.ev.on('messages.upsert', async ({ messages, type }) => {
      if (type !== 'notify') return;
      for (const msg of messages) {
        try {
          await this.onMessage(msg);
        } catch (e) {
          console.error('Gagal memproses pesan:', e);
        }
      }
    });
  }

  async onMessage(msg) {
    const jid = msg.key?.remoteJid;
    if (!jid || !msg.message) return;
    if (jid === 'status@broadcast' || jid.endsWith('@newsletter') || jid.endsWith('@broadcast')) return;
    if (msg.message.protocolMessage || msg.message.reactionMessage) return;

    const cfg = this.getConfig();
    if (jid.endsWith('@g.us') && cfg.bot.abaikanGrup) return;

    const text = textOf(msg.message);

    if (msg.key.fromMe) {
      // Pesan dari bot sendiri diabaikan; pesan yang diketik admin manual -> bot diam sementara
      if (this.sentByBot.delete(msg.key.id)) return;
      this.engine.pauseForAdmin(jid);
      this.log({ chat: jid, nama: 'Admin', dari: 'admin', teks: text, catatan: `Admin membalas manual → bot diam ${cfg.bot.jedaAdminMenit} menit` });
      return;
    }

    const nama = msg.pushName || '';
    const { replies, note } = this.engine.handle(jid, text, { nama });
    this.log({ chat: jid, nama, dari: 'pelanggan', teks: text || '[bukan teks]', catatan: note });

    if (!replies.length) return;
    await this.sock.readMessages([msg.key]).catch(() => {});
    for (const r of replies) {
      const delay = Math.max(0, Number(cfg.bot.jedaKetikDetik) || 0) * 1000;
      if (delay) {
        await this.sock.sendPresenceUpdate('composing', jid).catch(() => {});
        await sleep(delay);
      }
      const sent = await this.sock.sendMessage(jid, { text: r });
      if (sent?.key?.id) this.sentByBot.add(sent.key.id);
      this.log({ chat: jid, nama, dari: 'bot', teks: r });
    }
    await this.sock.sendPresenceUpdate('paused', jid).catch(() => {});
  }

  /** Sambung pakai kode 8 huruf (WhatsApp > Perangkat tertaut > Tautkan dengan nomor telepon). */
  async requestPairingCode(nomor) {
    let n = String(nomor || '').replace(/\D/g, '');
    if (n.startsWith('0')) n = '62' + n.slice(1);
    if (n.length < 9) throw new Error('Nomor tidak valid. Contoh: 6281234567890');
    if (this.status.state === 'terhubung') throw new Error('Sudah terhubung');
    if (!this.sock || this.status.state !== 'menunggu_qr') throw new Error('Tunggu sebentar sampai QR muncul, lalu coba lagi');
    const kode = await this.sock.requestPairingCode(n);
    return kode.length === 8 ? `${kode.slice(0, 4)}-${kode.slice(4)}` : kode;
  }

  async logout() {
    try {
      await this.sock?.logout();
    } catch {
      fs.rmSync(AUTH_DIR, { recursive: true, force: true });
      this.sock?.end?.(undefined);
    }
  }
}
