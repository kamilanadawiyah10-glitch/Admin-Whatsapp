package id.hubumk.botwa;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PenjagaTest {
    @Test
    public void mengenaliPesanBotSendiri() {
        Penjaga p = new Penjaga();
        p.catatKirim("a", "Untuk info dan link pendaftaran, balas *1* ya Anda 😊", 1000);
        assertTrue(p.pesanBotSendiri("a", "Untuk info dan link pendaftaran, balas 1 ya Anda 😊", 2000));
        assertFalse(p.pesanBotSendiri("a", "mau daftar kak", 2000));
        assertFalse(p.pesanBotSendiri("b", "Untuk info dan link pendaftaran, balas 1 ya Anda 😊", 2000));
        assertFalse(p.pesanBotSendiri("a", "Untuk info dan link pendaftaran, balas 1 ya Anda 😊", 1000 + 31 * 60_000L));
    }

    @Test
    public void mengenaliBagianBalasanGabungan() {
        Penjaga p = new Penjaga();
        p.catatKirim("a", "Saat ini di luar jam operasional kami ya kak\n\nHalo Sari! Selamat datang di Hub UMK", 0);
        assertTrue(p.pesanBotSendiri("a", "Halo Sari! Selamat datang di Hub UMK", 10));
        assertFalse(p.pesanBotSendiri("a", "halo", 10));
    }

    @Test
    public void berhentiJikaTerlaluBanyakBalasan() {
        Penjaga p = new Penjaga();
        long t = 0;
        for (int i = 0; i < Penjaga.MAKS_PER_MENIT; i++) {
            assertTrue(p.bolehBalas("a", "x" + t, t));
            p.catatKirim("a", "balasan " + i, t);
            t += 1000;
        }
        assertFalse(p.bolehBalas("a", "x" + t, t));
        assertTrue(p.bolehBalas("b", "x", t));
        assertFalse(p.bolehBalas("a", "y", t + 2 * 60_000L));
        assertTrue(p.bolehBalas("a", "z", t + Penjaga.JEDA_BLOKIR + 1));
    }

    @Test
    public void berhentiJikaBalasanSamaBerulang() {
        Penjaga p = new Penjaga();
        for (int i = 0; i < Penjaga.MAKS_SAMA_PER_MENIT; i++) {
            assertTrue(p.bolehBalas("a", "Untuk info pendaftaran balas 1", i * 1000L));
            p.catatKirim("a", "Untuk info pendaftaran balas 1", i * 1000L);
        }
        assertFalse(p.bolehBalas("a", "Untuk info pendaftaran balas 1", 5000));
    }

    @Test
    public void testCepatNormalTidakDiblokir() {
        Penjaga p = new Penjaga();
        String[] balasan = {"sambutan", "pendaftaran", "daftar program", "tidak mengerti", "daftar program", "pelatihan", "bootcamp", "menu"};
        for (int i = 0; i < balasan.length; i++) {
            assertTrue(p.bolehBalas("a", balasan[i], i * 3000L));
            p.catatKirim("a", balasan[i], i * 3000L);
        }
    }
}
