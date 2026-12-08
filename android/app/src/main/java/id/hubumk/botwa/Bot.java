package id.hubumk.botwa;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Penyimpanan pengaturan, sesi chat, dan riwayat. Dipakai bersama oleh layar & layanan bot. */
public final class Bot {
    private static final String TAG = "BotBalasWA";
    private static Bot instance;

    public static synchronized Bot get(Context ctx) {
        if (instance == null) instance = new Bot(ctx.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private final JSONObject defaults;
    private JSONObject config;
    private JSONArray log;
    final Engine engine;
    final Engine sim;

    private Bot(Context ctx) {
        this.ctx = ctx;
        JSONObject def;
        try {
            def = new JSONObject(readStream(ctx.getAssets().open("default-config.json")));
        } catch (Exception e) {
            throw new RuntimeException("default-config.json tidak ditemukan", e);
        }
        defaults = def;
        JSONObject c;
        try {
            c = Config.normalize(new JSONObject(readFile("config.json")), defaults);
        } catch (Exception e) {
            c = null;
        }
        if (c == null) {
            try {
                c = Config.normalize(defaults, defaults);
                writeFile("config.json", c.toString(2));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        config = c;
        try {
            log = new JSONArray(readFile("riwayat.json"));
        } catch (Exception e) {
            log = new JSONArray();
        }
        engine = new Engine(this::config);
        sim = new Engine(this::config);
        try {
            engine.sessionsFromJson(new JSONObject(readFile("sesi.json")));
        } catch (Exception ignored) {
        }
    }

    public synchronized JSONObject config() {
        return config;
    }

    public synchronized JSONObject save(JSONObject c) throws Exception {
        config = Config.normalize(c, defaults);
        writeFile("config.json", config.toString(2));
        return config;
    }

    public synchronized JSONObject reset() throws Exception {
        return save(new JSONObject(defaults.toString()));
    }

    /** Proses pesan sungguhan dari WhatsApp (sesi disimpan supaya tidak hilang saat HP restart). */
    public synchronized Engine.Result handle(String chatId, String text, String nama, long now) {
        Engine.Result r = engine.handle(chatId, text, nama, now);
        try {
            writeFile("sesi.json", engine.sessionsToJson(now).toString());
        } catch (Exception e) {
            Log.w(TAG, "Gagal menyimpan sesi", e);
        }
        return r;
    }

    public synchronized void addLog(String chat, String nama, String dari, String teks, String catatan) {
        try {
            JSONObject o = new JSONObject();
            o.put("waktu", System.currentTimeMillis());
            o.put("chat", chat == null ? "" : chat);
            o.put("nama", nama == null ? "" : nama);
            o.put("dari", dari);
            o.put("teks", teks == null ? "" : teks);
            if (catatan != null && !catatan.isEmpty()) o.put("catatan", catatan);
            log.put(o);
            while (log.length() > 150) log.remove(0);
            writeFile("riwayat.json", log.toString());
        } catch (Exception e) {
            Log.w(TAG, "Gagal menyimpan riwayat", e);
        }
    }

    public synchronized JSONArray riwayatTerbaru() {
        JSONArray out = new JSONArray();
        for (int i = log.length() - 1; i >= 0; i--) out.put(log.opt(i));
        return out;
    }

    public static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(p);
        }
        return sb.toString();
    }

    // ---------- File ----------

    private String readFile(String name) throws Exception {
        File f = new File(ctx.getFilesDir(), name);
        if (!f.exists()) throw new Exception("tidak ada");
        try (InputStream in = new java.io.FileInputStream(f)) {
            return readStream(in);
        }
    }

    private void writeFile(String name, String content) throws Exception {
        File tmp = new File(ctx.getFilesDir(), name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(new File(ctx.getFilesDir(), name))) throw new Exception("Gagal menyimpan " + name);
    }

    private static String readStream(InputStream in) throws Exception {
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
