package id.hubumk.botwa;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Membaca notifikasi WhatsApp Business yang masuk, lalu membalas lewat tombol "Balas" di notifikasi.
 */
public class BotService extends NotificationListenerService {
    private static final String TAG = "BotBalasWA";
    static final String WA_BISNIS = "com.whatsapp.w4b";
    static final String WA_BIASA = "com.whatsapp";
    /** Pesan yang lebih lama dari ini (saat bot baru menyala) tidak dibalas. */
    private static final long BATAS_PESAN_LAMA = 10 * 60_000L;

    static volatile boolean terhubung = false;
    /** Untuk diagnosa di tab Koneksi. */
    static volatile long notifTerakhir = 0;
    static volatile String alasanTerakhir = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** Waktu pesan terakhir yang sudah diproses per chat, supaya tidak membalas dua kali. */
    private final Map<String, Long> terakhir = new HashMap<>();
    /** Pengaman: tidak membalas pesan bot sendiri & tidak membalas berulang-ulang. */
    static final Penjaga penjaga = new Penjaga();
    private long terakhirInfoMati = 0;

    private static class Pesan {
        String teks;
        long waktu;
        String pengirim; // null = pesan dari diri sendiri
    }

    @Override
    public void onListenerConnected() {
        terhubung = true;
    }

    @Override
    public void onListenerDisconnected() {
        terhubung = false;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        terhubung = true;
        try {
            proses(sbn);
        } catch (Throwable t) {
            Log.e(TAG, "Gagal memproses notifikasi", t);
            alasanTerakhir = "error: " + t;
            Bot.get(this).addLog("", "", "admin", String.valueOf(t), "ERROR saat membaca notifikasi");
        }
    }

    private void proses(StatusBarNotification sbn) {
        Bot bot = Bot.get(this);
        JSONObject cfg = bot.config();
        JSONObject b = cfg.optJSONObject("bot");
        if (b == null) return;
        boolean aktif = b.optBoolean("aktif", true);

        String pkg = sbn.getPackageName();
        boolean bisnis = WA_BISNIS.equals(pkg);
        if (!bisnis && !(WA_BIASA.equals(pkg) && b.optBoolean("balasWaBiasa", false))) return;
        notifTerakhir = System.currentTimeMillis();

        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
            alasanTerakhir = "notifikasi ringkasan (dilewati)";
            return;
        }
        Notification.Action balas = cariTombolBalas(n);
        if (balas == null) { // bukan notifikasi chat
            alasanTerakhir = "notifikasi tanpa tombol Balas (dilewati)";
            return;
        }
        if (!aktif) {
            long now0 = System.currentTimeMillis();
            if (now0 - terakhirInfoMati > 60_000L) {
                terakhirInfoMati = now0;
                bot.addLog("", "", "admin", "Ada chat masuk, tapi tidak dibalas.",
                        "Bot sedang DIMATIKAN. Nyalakan di tab Pengaturan → Bot aktif → Simpan");
            }
            return;
        }

        Bundle ex = n.extras;
        CharSequence judul = ex.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence judulPercakapan = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        boolean grup = judulPercakapan != null;
        if (Build.VERSION.SDK_INT >= 28) grup = grup || ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false);
        if (grup && b.optBoolean("abaikanGrup", true)) {
            alasanTerakhir = "chat grup (diabaikan)";
            return;
        }

        String id = null;
        if (Build.VERSION.SDK_INT >= 26) id = n.getShortcutId();
        if (id == null || id.isEmpty()) id = judul == null ? null : judul.toString();
        if (id == null || id.isEmpty()) return;
        final String chatId = (bisnis ? "" : "wa:") + id;

        List<String> sendiri = namaSendiri(ex);
        List<Pesan> semua = bacaPesan(ex, n, judul, sendiri);
        long now = System.currentTimeMillis();
        Long tLama = terakhir.get(chatId);
        long batas = tLama != null ? tLama : now - BATAS_PESAN_LAMA;

        List<Pesan> baru = new ArrayList<>();
        long maks = batas;
        for (Pesan p : semua) {
            if (p.waktu > batas) {
                baru.add(p);
                maks = Math.max(maks, p.waktu);
            }
        }
        if (baru.isEmpty()) {
            alasanTerakhir = "tidak ada pesan baru di notifikasi";
            return;
        }
        terakhir.put(chatId, maks);
        alasanTerakhir = "diproses (" + baru.size() + " pesan)";

        List<String> balasan = new ArrayList<>();
        String nama = judul == null ? "" : judul.toString();
        for (Pesan p : baru) {
            if (p.pengirim == null) { // pesan dari nomor ini sendiri ("Anda")
                bot.addLog(chatId, "Anda", "admin", p.teks, "Diabaikan: pesan dari nomor ini sendiri");
                continue;
            }
            if (penjaga.pesanBotSendiri(chatId, p.teks, now)) { // balasan bot yang muncul lagi
                bot.addLog(chatId, p.pengirim, "admin", p.teks, "Diabaikan: ini balasan bot sendiri");
                continue;
            }
            nama = p.pengirim;
            Engine.Result r = bot.handle(chatId, p.teks, nama, now);
            String hasil = r.replies.isEmpty() ? " · tidak ada balasan" : "";
            bot.addLog(chatId, nama, "pelanggan", p.teks, r.note + hasil + " [pengirim: " + nama + ", diri: " + sendiri + "]");
            balasan.addAll(r.replies);
        }
        if (balasan.isEmpty()) return;

        final String teks = Bot.join(balasan);
        if (!penjaga.bolehBalas(chatId, now)) {
            bot.addLog(chatId, nama, "bot", teks,
                    "TIDAK dikirim: terlalu banyak balasan dalam 1 menit, bot berhenti 10 menit di chat ini (pengaman)");
            return;
        }
        penjaga.catatKirim(chatId, teks, now);
        final String namaAkhir = nama;
        long jeda = (long) (Math.max(0, b.optDouble("jedaKetikDetik", 1)) * 1000);
        handler.postDelayed(() -> kirim(balas, teks, chatId, namaAkhir), jeda);
    }

    private void kirim(Notification.Action balas, String teks, String chatId, String nama) {
        Bot bot = Bot.get(this);
        try {
            RemoteInput[] inputs = balas.getRemoteInputs();
            Intent intent = new Intent();
            Bundle hasil = new Bundle();
            for (RemoteInput ri : inputs) hasil.putCharSequence(ri.getResultKey(), teks);
            RemoteInput.addResultsToIntent(inputs, intent, hasil);
            balas.actionIntent.send(this, 0, intent);
            bot.addLog(chatId, nama, "bot", teks, null);
        } catch (PendingIntent.CanceledException e) {
            bot.addLog(chatId, nama, "bot", teks, "GAGAL terkirim (notifikasi sudah ditutup)");
        } catch (Throwable t) {
            bot.addLog(chatId, nama, "bot", teks, "GAGAL terkirim: " + t.getMessage());
        }
    }

    private static Notification.Action cariTombolBalas(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) {
            RemoteInput[] ri = a.getRemoteInputs();
            if (ri != null && ri.length > 0 && a.actionIntent != null) return a;
        }
        return null;
    }

    /** Nama-nama yang berarti "diri sendiri" di notifikasi (misalnya "Anda" / "You"). */
    private static List<String> namaSendiri(Bundle ex) {
        List<String> out = new ArrayList<>();
        CharSequence self = ex.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME);
        if (self != null) out.add(self.toString().trim());
        if (Build.VERSION.SDK_INT >= 28) {
            Parcelable p = ex.getParcelable(Notification.EXTRA_MESSAGING_PERSON);
            if (p instanceof android.app.Person) {
                CharSequence nm = ((android.app.Person) p).getName();
                if (nm != null) out.add(nm.toString().trim());
                String key = ((android.app.Person) p).getKey();
                if (key != null) out.add("key:" + key);
            }
        }
        return out;
    }

    private static boolean adalahDiriSendiri(List<String> sendiri, CharSequence nama, String key) {
        if (nama != null && sendiri.contains(nama.toString().trim())) return true;
        return key != null && sendiri.contains("key:" + key);
    }

    private static List<Pesan> bacaPesan(Bundle ex, Notification n, CharSequence judul, List<String> sendiri) {
        List<Pesan> out = new ArrayList<>();
        Parcelable[] arr = ex.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (arr != null) {
            for (Parcelable p : arr) {
                if (!(p instanceof Bundle)) continue;
                Bundle m = (Bundle) p;
                CharSequence teks = m.getCharSequence("text");
                if (teks == null) continue;
                Pesan ps = new Pesan();
                ps.teks = teks.toString();
                ps.waktu = m.getLong("time");
                CharSequence pengirim = m.getCharSequence("sender");
                String key = null;
                if (Build.VERSION.SDK_INT >= 28) {
                    Parcelable person = m.getParcelable("sender_person");
                    if (person instanceof android.app.Person) {
                        key = ((android.app.Person) person).getKey();
                        if (pengirim == null) pengirim = ((android.app.Person) person).getName();
                    }
                }
                if (adalahDiriSendiri(sendiri, pengirim, key)) pengirim = null;
                ps.pengirim = pengirim == null ? null : pengirim.toString();
                out.add(ps);
            }
        }
        if (out.isEmpty()) {
            CharSequence teks = ex.getCharSequence(Notification.EXTRA_TEXT);
            if (teks != null) {
                Pesan ps = new Pesan();
                ps.teks = teks.toString();
                ps.waktu = n.when;
                ps.pengirim = judul == null ? "" : judul.toString();
                out.add(ps);
            }
        }
        return out;
    }
}
