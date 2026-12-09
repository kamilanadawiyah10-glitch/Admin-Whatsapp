package id.hubumk.botwa;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Otak bot: menentukan balasan untuk setiap pesan masuk.
 * Logikanya sama dengan src/engine.js (versi Termux/komputer).
 */
public class Engine {

    public interface ConfigSource {
        JSONObject get();
    }

    public static class Session {
        long lastSeen;
        long pausedUntil;
        String posisi;
    }

    public static class Result {
        public final List<String> replies = new ArrayList<>();
        public String note = "";
    }

    private final ConfigSource configSource;
    final Map<String, Session> sessions = new HashMap<>();

    public Engine(ConfigSource configSource) {
        this.configSource = configSource;
    }

    // ---------- Bantuan teks ----------

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}\\s]");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static String normalize(String text) {
        if (text == null) return "";
        String s = text.toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFKD);
        s = DIACRITICS.matcher(s).replaceAll("");
        s = NON_WORD.matcher(s).replaceAll(" ");
        s = SPACES.matcher(s).replaceAll(" ");
        return s.trim();
    }

    private static String str(JSONObject o, String key) {
        return o == null ? "" : o.optString(key, "");
    }

    private static String renderList(String pembuka, JSONArray items, String penutup) {
        StringBuilder sb = new StringBuilder();
        if (!pembuka.isEmpty()) sb.append(pembuka).append("\n\n");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject m = items.optJSONObject(i);
            if (m == null) continue;
            sb.append('*').append(str(m, "kode")).append(".* ").append(str(m, "judul")).append('\n');
        }
        if (!penutup.isEmpty()) sb.append('\n').append(penutup);
        return sb.toString().trim();
    }

    public static String renderMenu(JSONObject cfg) {
        return renderList(str(cfg, "judulMenu"), cfg.optJSONArray("menu"), str(cfg, "penutupMenu"));
    }

    private static final Pattern NAMA = Pattern.compile("\\{nama\\}", Pattern.CASE_INSENSITIVE);
    private static final Pattern MENU = Pattern.compile("\\{menu\\}", Pattern.CASE_INSENSITIVE);

    private static String fill(String template, JSONObject cfg, String nama) {
        String s = template == null ? "" : template;
        String n = (nama == null || nama.trim().isEmpty()) ? "Kak" : nama.trim();
        s = NAMA.matcher(s).replaceAll(Matcher.quoteReplacement(n));
        if (MENU.matcher(s).find()) s = MENU.matcher(s).replaceAll(Matcher.quoteReplacement(renderMenu(cfg)));
        return s.trim();
    }

    private static int toMinutes(String hhmm) {
        try {
            String[] p = hhmm.split(":");
            return Integer.parseInt(p[0].trim()) * 60 + (p.length > 1 ? Integer.parseInt(p[1].trim()) : 0);
        } catch (Exception e) {
            return 0;
        }
    }

    /** true jika jadwal tidak aktif, atau waktu sekarang berada di dalam jadwal. */
    public static boolean isWithinHours(JSONObject jk, long now) {
        if (jk == null || !jk.optBoolean("aktif", false)) return true;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int day = c.get(Calendar.DAY_OF_WEEK) - 1; // 0 = Minggu, sama seperti JavaScript
        JSONArray hari = jk.optJSONArray("hari");
        boolean hariOk = false;
        for (int i = 0; hari != null && i < hari.length(); i++) if (hari.optInt(i, -1) == day) hariOk = true;
        if (!hariOk) return false;
        int menit = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int start = toMinutes(jk.optString("mulai", "0:0"));
        int end = toMinutes(jk.optString("selesai", "0:0"));
        return start <= end ? (menit >= start && menit < end) : (menit >= start || menit < end);
    }

    /** Cocokkan dengan kode (mis. "2") atau judul pilihan (mis. "Pelatihan"). */
    private static JSONObject findByKode(JSONArray items, String norm) {
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject m = items.optJSONObject(i);
            if (m != null && normalize(str(m, "kode")).equals(norm)) return m;
        }
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject m = items.optJSONObject(i);
            if (m != null && !str(m, "judul").isEmpty() && normalize(str(m, "judul")).equals(norm)) return m;
        }
        return null;
    }

    private String jawabSub(Session s, JSONObject induk, JSONObject sub, JSONObject cfg, String nama, Result r) {
        s.posisi = str(induk, "id");
        String isi = fill(str(sub, "balasan"), cfg, nama);
        String penutup = fill(str(cfg, "penutupSubmenu"), cfg, nama);
        r.replies.add(penutup.isEmpty() ? isi : (isi.isEmpty() ? penutup : isi + "\n\n" + penutup));
        r.note = str(induk, "judul") + " → " + str(sub, "kode") + ". " + str(sub, "judul");
        return null;
    }

    private static JSONObject findFaq(JSONObject cfg, String norm) {
        String padded = " " + norm + " ";
        JSONObject best = null;
        int bestLen = 0;
        JSONArray faq = cfg.optJSONArray("faq");
        for (int i = 0; faq != null && i < faq.length(); i++) {
            JSONObject f = faq.optJSONObject(i);
            if (f == null) continue;
            JSONArray kk = f.optJSONArray("kataKunci");
            for (int j = 0; kk != null && j < kk.length(); j++) {
                String nk = normalize(kk.optString(j));
                if (!nk.isEmpty() && padded.contains(" " + nk + " ") && nk.length() > bestLen) {
                    best = f;
                    bestLen = nk.length();
                }
            }
        }
        return best;
    }

    // ---------- Sesi ----------

    public Session session(String chatId) {
        Session s = sessions.get(chatId);
        if (s == null) {
            s = new Session();
            sessions.put(chatId, s);
        }
        return s;
    }

    public void reset(String chatId) {
        sessions.remove(chatId);
    }

    public void pauseForAdmin(String chatId, long now) {
        JSONObject cfg = configSource.get();
        Session s = session(chatId);
        s.pausedUntil = now + (long) (cfg.optJSONObject("bot").optDouble("jedaAdminMenit", 30) * 60_000);
        s.lastSeen = now;
    }

    // ---------- Inti ----------

    public Result handle(String chatId, String text, String nama, long now) {
        JSONObject cfg = configSource.get();
        JSONObject bot = cfg.optJSONObject("bot");
        Result r = new Result();
        if (bot == null || !bot.optBoolean("aktif", true)) {
            r.note = "Bot sedang dimatikan";
            return r;
        }

        Session s = session(chatId);
        String norm = normalize(text);
        boolean isMenuWord = false;
        JSONArray kkm = cfg.optJSONArray("kataKunciMenu");
        for (int i = 0; !norm.isEmpty() && kkm != null && i < kkm.length(); i++) {
            if (normalize(kkm.optString(i)).equals(norm)) isMenuWord = true;
        }

        if (s.pausedUntil > now && !isMenuWord) {
            s.lastSeen = now;
            r.note = "Sedang ditangani admin, bot diam";
            return r;
        }
        s.pausedUntil = 0;

        boolean isNew = s.lastSeen == 0 || now - s.lastSeen > (long) (bot.optDouble("jedaSesiJam", 12) * 3_600_000);
        s.lastSeen = now;

        if (isNew) {
            s.posisi = null;
            JSONObject jk = cfg.optJSONObject("jamKerja");
            if (!isWithinHours(jk, now) && !str(jk, "pesan").isEmpty()) r.replies.add(fill(str(jk, "pesan"), cfg, nama));
            if (!str(cfg, "sambutan").isEmpty()) r.replies.add(fill(str(cfg, "sambutan"), cfg, nama));
            r.note = "Chat baru → sambutan";
            if (norm.isEmpty() || isMenuWord) return r;
        } else if (norm.isEmpty()) {
            r.note = "Bukan pesan teks, diabaikan";
            return r;
        }

        if (isMenuWord) {
            s.posisi = null;
            r.replies.add(renderMenu(cfg));
            r.note = "Kata kunci menu";
            return r;
        }

        JSONArray menu = cfg.optJSONArray("menu");

        // Sedang di dalam submenu? Cocokkan dulu dengan pilihan submenu.
        JSONObject induk = null;
        for (int i = 0; s.posisi != null && menu != null && i < menu.length(); i++) {
            JSONObject m = menu.optJSONObject(i);
            if (m != null && s.posisi.equals(str(m, "id")) && "submenu".equals(str(m, "tipe"))) induk = m;
        }
        if (induk == null) s.posisi = null;
        JSONObject sub = induk == null ? null : findByKode(induk.optJSONArray("sub"), norm);
        if (sub != null) {
            jawabSub(s, induk, sub, cfg, nama, r);
            return r;
        }

        JSONObject item = findByKode(menu, norm);
        if (item != null) {
            s.posisi = null;
            String tipe = str(item, "tipe");
            String label = "Menu " + str(item, "kode") + ": " + str(item, "judul");
            if ("submenu".equals(tipe)) {
                s.posisi = str(item, "id");
                r.replies.add(renderList(fill(str(item, "balasan"), cfg, nama), item.optJSONArray("sub"),
                        fill(str(cfg, "penutupSubmenu"), cfg, nama)));
                r.note = label + " (submenu)";
                return r;
            }
            if ("admin".equals(tipe) && !isWithinHours(cfg.optJSONObject("jamAdmin"), now)) {
                r.replies.add(fill(str(cfg.optJSONObject("jamAdmin"), "pesan"), cfg, nama));
                r.note = "Menu " + str(item, "kode") + ": di luar jam layanan admin";
                return r;
            }
            if (!str(item, "balasan").isEmpty()) r.replies.add(fill(str(item, "balasan"), cfg, nama));
            if ("admin".equals(tipe)) {
                pauseForAdmin(chatId, now);
                r.note = "Menu " + str(item, "kode") + " → dialihkan ke admin (bot diam "
                        + bot.optInt("jedaAdminMenit", 30) + " menit)";
                return r;
            }
            r.note = label;
            return r;
        }

        // Judul pilihan submenu diketik langsung (mis. "pelatihan") dari mana saja
        for (int i = 0; menu != null && i < menu.length(); i++) {
            JSONObject m = menu.optJSONObject(i);
            if (m == null || !"submenu".equals(str(m, "tipe"))) continue;
            JSONArray subs = m.optJSONArray("sub");
            for (int j = 0; subs != null && j < subs.length(); j++) {
                JSONObject x = subs.optJSONObject(j);
                if (x != null && !str(x, "judul").isEmpty() && normalize(str(x, "judul")).equals(norm)) {
                    jawabSub(s, m, x, cfg, nama, r);
                    return r;
                }
            }
        }

        JSONObject faq = findFaq(cfg, norm);
        if (faq != null) {
            r.replies.add(fill(str(faq, "jawaban"), cfg, nama));
            r.note = "FAQ: " + str(faq, "pertanyaan");
            return r;
        }

        if (isNew) return r;
        r.replies.add(fill(str(cfg, "tidakDimengerti"), cfg, nama));
        r.note = "Tidak dimengerti → pesan default";
        return r;
    }

    // ---------- Simpan / muat sesi ----------

    public JSONObject sessionsToJson(long now) {
        JSONObject o = new JSONObject();
        try {
            for (Map.Entry<String, Session> e : sessions.entrySet()) {
                Session s = e.getValue();
                if (now - s.lastSeen > 30L * 24 * 3_600_000) continue; // buang yang > 30 hari
                JSONObject j = new JSONObject();
                j.put("lastSeen", s.lastSeen);
                j.put("pausedUntil", s.pausedUntil);
                if (s.posisi != null) j.put("posisi", s.posisi);
                o.put(e.getKey(), j);
            }
        } catch (JSONException ignored) {
        }
        return o;
    }

    public void sessionsFromJson(JSONObject o) {
        sessions.clear();
        if (o == null) return;
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject j = o.optJSONObject(k);
            if (j == null) continue;
            Session s = new Session();
            s.lastSeen = j.optLong("lastSeen");
            s.pausedUntil = j.optLong("pausedUntil");
            s.posisi = j.has("posisi") ? j.optString("posisi") : null;
            sessions.put(k, s);
        }
    }
}
