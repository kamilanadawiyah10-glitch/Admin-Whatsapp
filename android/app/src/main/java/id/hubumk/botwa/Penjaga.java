package id.hubumk.botwa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Pengaman supaya bot tidak pernah membalas pesannya sendiri atau terjebak membalas berulang-ulang.
 */
public class Penjaga {
    /** Maksimal balasan bot per chat dalam satu menit. */
    static final int MAKS_PER_MENIT = 12;
    /** Balasan yang persis sama dalam satu menit (tanda bot terjebak berulang). */
    static final int MAKS_SAMA_PER_MENIT = 3;
    /** Lama bot berhenti di chat itu jika batas terlampaui. */
    static final long JEDA_BLOKIR = 5 * 60_000L;
    /** Berapa lama teks yang sudah dikirim bot diingat. */
    static final long INGAT_TEKS = 30 * 60_000L;

    private static class Terkirim {
        final String teks;
        final long waktu;

        Terkirim(String teks, long waktu) {
            this.teks = teks;
            this.waktu = waktu;
        }
    }

    private final Map<String, Deque<Long>> waktuKirim = new HashMap<>();
    private final Map<String, List<Terkirim>> teksKirim = new HashMap<>();
    private final Map<String, Long> blokirSampai = new HashMap<>();

    /** true jika teks ini sama dengan balasan yang baru saja dikirim bot (berarti pesan bot sendiri). */
    public synchronized boolean pesanBotSendiri(String chat, String teks, long now) {
        String n = Engine.normalize(teks);
        if (n.isEmpty()) return false;
        List<Terkirim> list = teksKirim.get(chat);
        if (list == null) return false;
        for (Iterator<Terkirim> it = list.iterator(); it.hasNext(); ) {
            Terkirim t = it.next();
            if (now - t.waktu > INGAT_TEKS) {
                it.remove();
                continue;
            }
            if (t.teks.equals(n)) return true;
            // Notifikasi kadang memotong teks panjang
            if (n.length() >= 30 && t.teks.startsWith(n)) return true;
            // Balasan gabungan (beberapa bagian) kadang muncul per bagian
            if (n.length() >= 20 && t.teks.contains(n)) return true;
        }
        return false;
    }

    /** true jika bot masih boleh mengirim balasan ini ke chat ini (belum melewati batas). */
    public synchronized boolean bolehBalas(String chat, String teks, long now) {
        Long b = blokirSampai.get(chat);
        if (b != null && b > now) return false;
        int sama = 0;
        List<Terkirim> list = teksKirim.get(chat);
        String n = Engine.normalize(teks);
        if (list != null) for (Terkirim t : list) if (now - t.waktu <= 60_000L && t.teks.equals(n)) sama++;
        if (sama >= MAKS_SAMA_PER_MENIT) {
            blokirSampai.put(chat, now + JEDA_BLOKIR);
            return false;
        }
        Deque<Long> q = waktuKirim.get(chat);
        if (q == null) return true;
        while (!q.isEmpty() && now - q.peekFirst() > 60_000L) q.pollFirst();
        if (q.size() >= MAKS_PER_MENIT) {
            blokirSampai.put(chat, now + JEDA_BLOKIR);
            q.clear();
            return false;
        }
        return true;
    }

    public synchronized boolean diblokir(String chat, long now) {
        Long b = blokirSampai.get(chat);
        return b != null && b > now;
    }

    /** Catat balasan yang akan dikirim bot. */
    public synchronized void catatKirim(String chat, String teks, long now) {
        Deque<Long> q = waktuKirim.get(chat);
        if (q == null) {
            q = new ArrayDeque<>();
            waktuKirim.put(chat, q);
        }
        q.addLast(now);
        List<Terkirim> list = teksKirim.get(chat);
        if (list == null) {
            list = new ArrayList<>();
            teksKirim.put(chat, list);
        }
        list.add(new Terkirim(Engine.normalize(teks), now));
        // Bagian-bagian balasan juga diingat
        String[] bagianSemua = teks.split("\n\n");
        if (bagianSemua.length > 1) for (String bagian : bagianSemua) {
            String nb = Engine.normalize(bagian);
            if (nb.length() >= 20) list.add(new Terkirim(nb, now));
        }
        while (list.size() > 40) list.remove(0);
    }
}
