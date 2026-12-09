import test from 'node:test';
import assert from 'node:assert/strict';
import { Engine, normalize } from '../src/engine.js';
import { defaultConfig } from '../src/store.js';

const setup = (mod = (c) => c) => {
  const cfg = mod(defaultConfig());
  return new Engine(() => cfg);
};
const T0 = new Date('2026-12-08T10:00:00').getTime();

test('chat pertama mendapat sambutan berisi nama dan menu', () => {
  const e = setup();
  const r = e.handle('a', 'halo', { nama: 'Sari', now: T0 });
  assert.equal(r.replies.length, 1);
  assert.match(r.replies[0], /Halo Sari/);
  assert.match(r.replies[0], /\*1\.\* Pendaftaran/);
  assert.match(r.replies[0], /\*2\.\* Program/);
});

test('chat pertama yang langsung bertanya: sambutan + jawaban FAQ', () => {
  const r = setup().handle('a', 'Berapa harganya kak?', { now: T0 });
  assert.equal(r.replies.length, 2);
  assert.match(r.replies[1], /nomor pemesanan/);
});

test('pilih menu, FAQ, tidak dimengerti', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  assert.match(e.handle('a', ' 1 ', { now: T0 + 1000 }).replies[0], /link-pendaftaran/);
  assert.match(e.handle('a', 'Terima kasih!!', { nama: 'Sari', now: T0 + 2000 }).replies[0], /Sama-sama Sari/);
  assert.match(e.handle('a', 'asdfgh', { now: T0 + 3000 }).replies[0], /belum mengerti/);
  assert.match(e.handle('a', 'MENU', { now: T0 + 4000 }).replies[0], /pilih layanan/);
});

test('kata kunci harus kata utuh', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  assert.match(e.handle('a', 'kelas pricelistnya', { now: T0 + 1 }).replies[0], /belum mengerti/);
});

test('alihkan ke admin membuat bot diam, "menu" memanggil lagi', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  const r = e.handle('a', '5', { nama: 'Sari', now: T0 + 1000 });
  assert.match(r.replies[0], /teruskan ke admin/);
  assert.equal(e.handle('a', 'halo?', { now: T0 + 60_000 }).replies.length, 0);
  assert.equal(e.handle('a', 'menu', { now: T0 + 120_000 }).replies.length, 1);
});

test('admin membalas manual -> bot diam sampai jeda habis', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  e.pauseForAdmin('a', T0 + 1000);
  assert.equal(e.handle('a', 'ok', { now: T0 + 5 * 60_000 }).replies.length, 0);
  assert.equal(e.handle('a', 'ok', { now: T0 + 40 * 60_000 }).replies.length, 1);
});

test('sambut ulang setelah lama tidak chat', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  const r = e.handle('a', 'halo lagi', { nama: 'Sari', now: T0 + 13 * 3_600_000 });
  assert.match(r.replies[0], /Halo Sari/);
});

test('pesan di luar jam operasional', () => {
  const e = setup((c) => ((c.jamKerja.aktif = true), c));
  const malam = new Date('2026-12-08T22:00:00').getTime();
  const r = e.handle('a', 'halo', { now: malam });
  assert.equal(r.replies.length, 2);
  assert.match(r.replies[0], /di luar jam operasional/);
  const siang = setup((c) => ((c.jamKerja.aktif = true), c)).handle('b', 'halo', { now: T0 });
  assert.equal(siang.replies.length, 1);
});

test('bot dimatikan tidak membalas', () => {
  const e = setup((c) => ((c.bot.aktif = false), c));
  assert.equal(e.handle('a', 'halo', { now: T0 }).replies.length, 0);
});

test('normalize', () => {
  assert.equal(normalize('  Halo, KAK!!  '), 'halo kak');
});

test('submenu Program: pilih 2 lalu 3 = Bootcamp, 0 kembali, lalu 3 = Kemitraan', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  const daftar = e.handle('a', '2', { now: T0 + 1 }).replies[0];
  assert.match(daftar, /\*6\.\* Basecamp Milenial/);
  assert.match(e.handle('a', '3', { now: T0 + 2 }).replies[0], /Bootcamp/);
  assert.match(e.handle('a', '6', { now: T0 + 3 }).replies[0], /Basecamp Milenial/);
  assert.match(e.handle('a', '0', { now: T0 + 4 }).replies[0], /Pendaftaran/);
  assert.match(e.handle('a', '3', { now: T0 + 5 }).replies[0], /Kemitraan/);
});

test('pemesanan mengarahkan ke nomor pemesanan', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  assert.match(e.handle('a', '4', { now: T0 + 1 }).replies[0], /wa\.me\//);
});

test('bicara dengan admin di luar jam layanan admin: tidak dialihkan', () => {
  const e = setup();
  const sabtu = new Date('2026-12-12T10:00:00').getTime();
  e.handle('a', 'halo', { now: sabtu });
  const r = e.handle('a', '5', { nama: 'Sari', now: sabtu + 1 });
  assert.match(r.replies[0], /Admin hanya bisa dihubungi/);
  assert.match(e.handle('a', 'ok', { now: sabtu + 2 }).replies[0], /belum mengerti/);
  const malam = new Date('2026-12-08T19:00:00').getTime();
  assert.match(setup().handle('b', '5', { now: malam }).replies[1], /Admin hanya/);
});

test('mengetik judul pilihan juga bisa (mis. "Pelatihan", "program")', () => {
  const e = setup();
  e.handle('a', 'halo', { now: T0 });
  assert.match(e.handle('a', 'Program', { now: T0 + 1 }).replies[0], /Basecamp Milenial/);
  assert.match(e.handle('a', 'pelatihan', { now: T0 + 2 }).replies[0], /program pelatihan/);
  assert.match(e.handle('a', '0', { now: T0 + 3 }).replies[0], /Pendaftaran/);
  assert.match(e.handle('a', 'Bootcamp', { now: T0 + 4 }).replies[0], /bootcamp/);
  assert.match(e.handle('a', '1', { now: T0 + 5 }).replies[0], /pelatihan/);
});
