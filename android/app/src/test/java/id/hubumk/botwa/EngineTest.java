package id.hubumk.botwa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Calendar;

public class EngineTest {
    private JSONObject cfg;
    private Engine e;

    static long at(int y, int mo, int d, int h, int mi) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, mo - 1, d, h, mi);
        return c.getTimeInMillis();
    }

    // Selasa 8 Desember 2026 pukul 10.00 (di dalam jam admin)
    static final long T0 = at(2026, 12, 8, 10, 0);

    static JSONObject defaults() throws Exception {
        File f = new File("../../public/default-config.json");
        if (!f.exists()) f = new File("public/default-config.json");
        String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        return Config.normalize(new JSONObject(json), new JSONObject(json));
    }

    @Before
    public void setUp() throws Exception {
        cfg = defaults();
        e = new Engine(() -> cfg);
    }

    private String reply(String chat, String text, long now) {
        Engine.Result r = e.handle(chat, text, "Sari", now);
        return r.replies.isEmpty() ? "" : r.replies.get(r.replies.size() - 1);
    }

    private static void match(String s, String part) {
        assertTrue("Diharapkan berisi \"" + part + "\" tapi: " + s, s.contains(part));
    }

    @Test
    public void sambutanBerisiNamaDanMenu() {
        Engine.Result r = e.handle("a", "halo", "Sari", T0);
        assertEquals(1, r.replies.size());
        match(r.replies.get(0), "Halo Sari");
        match(r.replies.get(0), "*2.* Program");
    }

    @Test
    public void pesanPertamaLangsungBertanya() {
        Engine.Result r = e.handle("a", "Berapa harganya kak?", "", T0);
        assertEquals(2, r.replies.size());
        match(r.replies.get(1), "nomor pemesanan");
    }

    @Test
    public void submenuProgram() {
        e.handle("a", "halo", "", T0);
        match(reply("a", "2", T0 + 1), "*6.* Basecamp Milenial");
        match(reply("a", "3", T0 + 2), "Bootcamp");
        match(reply("a", "6", T0 + 3), "Basecamp Milenial");
        match(reply("a", "0", T0 + 4), "Pendaftaran");
        match(reply("a", "3", T0 + 5), "Kemitraan");
    }

    @Test
    public void faqDanTidakDimengerti() {
        e.handle("a", "halo", "", T0);
        match(reply("a", "Terima kasih!!", T0 + 1), "Sama-sama Sari");
        match(reply("a", "asdfgh", T0 + 2), "belum mengerti");
        match(reply("a", "kelas pricelistnya", T0 + 3), "belum mengerti");
    }

    @Test
    public void adminDiJamLayanan() {
        e.handle("a", "halo", "", T0);
        match(reply("a", "5", T0 + 1000), "teruskan ke admin");
        assertEquals("", reply("a", "halo?", T0 + 60_000));
        match(reply("a", "menu", T0 + 120_000), "Pendaftaran");
    }

    @Test
    public void adminDiLuarJamLayanan() {
        long sabtu = at(2026, 12, 12, 10, 0);
        e.handle("a", "halo", "", sabtu);
        match(reply("a", "5", sabtu + 1), "Admin hanya bisa dihubungi");
        match(reply("a", "ok", sabtu + 2), "belum mengerti");
    }

    @Test
    public void sambutUlangSetelahLama() {
        e.handle("a", "halo", "", T0);
        match(reply("a", "halo lagi", T0 + 13L * 3_600_000), "Halo Sari");
    }

    @Test
    public void botMati() throws Exception {
        cfg.getJSONObject("bot").put("aktif", false);
        assertEquals(0, e.handle("a", "halo", "", T0).replies.size());
    }

    @Test
    public void sesiBisaDisimpanDanDimuat() {
        e.handle("a", "halo", "", T0);
        e.handle("a", "2", "", T0 + 1);
        JSONObject saved = e.sessionsToJson(T0 + 2);
        Engine e2 = new Engine(() -> cfg);
        e2.sessionsFromJson(saved);
        Engine.Result r = e2.handle("a", "1", "", T0 + 3);
        match(r.replies.get(0), "Pelatihan");
    }

    @Test
    public void menuBaruMendapatId() throws Exception {
        JSONObject c = new JSONObject("{\"menu\":[{\"kode\":\"9\",\"judul\":\"X\",\"tipe\":\"submenu\",\"sub\":[{\"kode\":\"1\"}]}]}");
        JSONObject n = Config.normalize(c, defaults());
        assertTrue(!n.getJSONArray("menu").getJSONObject(0).optString("id").isEmpty());
        assertTrue(!n.getJSONArray("menu").getJSONObject(0).getJSONArray("sub").getJSONObject(0).optString("id").isEmpty());
        assertTrue(n.has("jamAdmin"));
    }

    @Test
    public void normalize() {
        assertEquals("halo kak", Engine.normalize("  Halo, KAK!!  "));
    }

    @Test
    public void mengetikJudulPilihan() {
        e.handle("a", "halo", "", T0);
        match(reply("a", "Program", T0 + 1), "Basecamp Milenial");
        match(reply("a", "pelatihan", T0 + 2), "program pelatihan");
        match(reply("a", "0", T0 + 3), "Pendaftaran");
        match(reply("a", "Bootcamp", T0 + 4), "bootcamp");
        match(reply("a", "1", T0 + 5), "pelatihan");
    }
}
