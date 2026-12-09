// Otak bot: menentukan balasan untuk setiap pesan masuk.
// Tidak bergantung pada WhatsApp, jadi bisa dipakai juga oleh simulator.

export function normalize(text) {
  return String(text ?? '')
    .toLowerCase()
    .normalize('NFKD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/[^\p{L}\p{N}\s]/gu, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function renderList(pembuka, items, penutup) {
  const lines = [];
  if (pembuka) lines.push(pembuka, '');
  for (const m of items) lines.push(`*${m.kode}.* ${m.judul}`);
  if (penutup) lines.push('', penutup);
  return lines.join('\n').trim();
}

export function renderMenu(cfg) {
  return renderList(cfg.judulMenu, cfg.menu, cfg.penutupMenu);
}

function fill(template, cfg, ctx) {
  return String(template ?? '')
    .replace(/\{nama\}/gi, ctx.nama || 'Kak')
    .replace(/\{menu\}/gi, () => renderMenu(cfg))
    .trim();
}

function toMinutes(hhmm) {
  const [h, m] = String(hhmm || '0:0').split(':').map(Number);
  return (h || 0) * 60 + (m || 0);
}

export function isWithinHours(jk, date = new Date()) {
  if (!jk?.aktif) return true;
  if (!jk.hari.includes(date.getDay())) return false;
  const now = date.getHours() * 60 + date.getMinutes();
  const start = toMinutes(jk.mulai);
  const end = toMinutes(jk.selesai);
  return start <= end ? now >= start && now < end : now >= start || now < end;
}

// Cocokkan dengan kode (mis. "2") atau judul pilihan (mis. "Pelatihan")
function findPilihan(items, norm) {
  const list = items || [];
  return list.find((m) => normalize(m.kode) === norm) || list.find((m) => normalize(m.judul) === norm) || null;
}

function findFaq(cfg, norm) {
  const padded = ` ${norm} `;
  let best = null;
  let bestLen = 0;
  for (const f of cfg.faq) {
    for (const k of f.kataKunci) {
      const nk = normalize(k);
      if (nk && padded.includes(` ${nk} `) && nk.length > bestLen) {
        best = f;
        bestLen = nk.length;
      }
    }
  }
  return best;
}

export class Engine {
  constructor(getConfig) {
    this.getConfig = getConfig;
    this.sessions = new Map(); // chatId -> { lastSeen, pausedUntil }
  }

  session(chatId) {
    let s = this.sessions.get(chatId);
    if (!s) {
      s = { lastSeen: 0, pausedUntil: 0, posisi: null };
      this.sessions.set(chatId, s);
    }
    return s;
  }

  reset(chatId) {
    this.sessions.delete(chatId);
  }

  /** Admin membalas manual dari HP -> bot diam sementara di chat itu. */
  pauseForAdmin(chatId, now = Date.now()) {
    const cfg = this.getConfig();
    const s = this.session(chatId);
    s.pausedUntil = now + cfg.bot.jedaAdminMenit * 60_000;
    s.lastSeen = now;
  }

  /**
   * @returns {{ replies: string[], note?: string }}
   */
  handle(chatId, text, { nama = '', now = Date.now() } = {}) {
    const cfg = this.getConfig();
    if (!cfg.bot.aktif) return { replies: [], note: 'Bot sedang dimatikan' };

    const ctx = { nama };
    const s = this.session(chatId);
    const norm = normalize(text);
    const isMenuWord = norm && cfg.kataKunciMenu.some((k) => normalize(k) === norm);

    if (s.pausedUntil > now && !isMenuWord) {
      s.lastSeen = now;
      return { replies: [], note: 'Sedang ditangani admin, bot diam' };
    }
    s.pausedUntil = 0;

    const isNew = !s.lastSeen || now - s.lastSeen > cfg.bot.jedaSesiJam * 3_600_000;
    s.lastSeen = now;

    const replies = [];
    let note;

    if (isNew) {
      if (!isWithinHours(cfg.jamKerja, new Date(now)) && cfg.jamKerja.pesan) {
        replies.push(fill(cfg.jamKerja.pesan, cfg, ctx));
      }
      // Jika pesan pertama langsung "menu", cukup kirim sambutan (sudah berisi menu)
      if (cfg.sambutan) replies.push(fill(cfg.sambutan, cfg, ctx));
      note = 'Chat baru → sambutan';
      if (!norm || isMenuWord) return { replies, note };
    } else if (!norm) {
      return { replies: [], note: 'Bukan pesan teks, diabaikan' };
    }

    if (isMenuWord) {
      s.posisi = null;
      replies.push(renderMenu(cfg));
      return { replies, note: 'Kata kunci menu' };
    }

    // Sedang berada di dalam submenu? Cocokkan dulu dengan pilihan submenu.
    const induk = s.posisi && cfg.menu.find((m) => m.id === s.posisi && m.tipe === 'submenu');
    if (!induk) s.posisi = null;
    let sub = induk && findPilihan(induk.sub, norm);
    let subInduk = induk;
    if (sub) {
      const isi = [fill(sub.balasan, cfg, ctx), fill(cfg.penutupSubmenu, cfg, ctx)].filter(Boolean).join('\n\n');
      replies.push(isi);
      return { replies, note: `${subInduk.judul} → ${sub.kode}. ${sub.judul}` };
    }

    const item = findPilihan(cfg.menu, norm);
    if (item) {
      s.posisi = null;
      if (item.tipe === 'submenu') {
        s.posisi = item.id;
        replies.push(renderList(fill(item.balasan, cfg, ctx), item.sub, fill(cfg.penutupSubmenu, cfg, ctx)));
        return { replies, note: `Menu ${item.kode}: ${item.judul} (submenu)` };
      }
      if (item.tipe === 'admin' && !isWithinHours(cfg.jamAdmin, new Date(now))) {
        replies.push(fill(cfg.jamAdmin.pesan, cfg, ctx));
        return { replies, note: `Menu ${item.kode}: di luar jam layanan admin` };
      }
      if (item.balasan) replies.push(fill(item.balasan, cfg, ctx));
      if (item.tipe === 'admin') {
        this.pauseForAdmin(chatId, now);
        return { replies, note: `Menu ${item.kode} → dialihkan ke admin (bot diam ${cfg.bot.jedaAdminMenit} menit)` };
      }
      return { replies, note: `Menu ${item.kode}: ${item.judul}` };
    }

    // Judul pilihan submenu diketik langsung (mis. "pelatihan") dari mana saja
    for (const m of cfg.menu) {
      if (m.tipe !== 'submenu') continue;
      sub = (m.sub || []).find((x) => normalize(x.judul) === norm);
      if (sub) {
        subInduk = m;
        s.posisi = m.id;
        replies.push([fill(sub.balasan, cfg, ctx), fill(cfg.penutupSubmenu, cfg, ctx)].filter(Boolean).join('\n\n'));
        return { replies, note: `${subInduk.judul} → ${sub.kode}. ${sub.judul}` };
      }
    }

    const faq = findFaq(cfg, norm);
    if (faq) {
      replies.push(fill(faq.jawaban, cfg, ctx));
      return { replies, note: `FAQ: ${faq.pertanyaan}` };
    }

    if (isNew) return { replies, note };
    replies.push(fill(cfg.tidakDimengerti, cfg, ctx));
    return { replies, note: 'Tidak dimengerti → pesan default' };
  }
}
