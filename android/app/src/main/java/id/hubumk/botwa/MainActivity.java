package id.hubumk.botwa;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;

import org.json.JSONObject;

/** Layar utama: menampilkan panel admin (public/index.html) di dalam aplikasi. */
public class MainActivity extends Activity {
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF075E54);
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        web.setWebChromeClient(new WebChromeClient()); // supaya dialog konfirmasi muncul
        web.addJavascriptInterface(new Jembatan(this), "Android");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (izinNotifikasi(this) && !BotService.terhubung) sambungUlang(this);
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true); // tidak menutup aplikasi
    }

    /** Paksa Android menyambungkan ulang layanan pembaca notifikasi (sering putus setelah update). */
    static void sambungUlang(Context c) {
        ComponentName cn = new ComponentName(c, BotService.class);
        PackageManager pm = c.getPackageManager();
        try {
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        } catch (Throwable ignored) {
        }
        try {
            NotificationListenerService.requestRebind(cn);
        } catch (Throwable ignored) {
        }
    }

    static boolean izinNotifikasi(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(c.getPackageName() + "/");
    }

    static boolean terpasang(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Menjawab permintaan dari panel admin (pengganti server pada versi komputer). */
    static class Jembatan {
        private final Activity act;

        Jembatan(Activity act) {
            this.act = act;
        }

        @JavascriptInterface
        public String call(String url, String method, String body) {
            try {
                return route(url, method, body == null || body.isEmpty() ? new JSONObject() : new JSONObject(body)).toString();
            } catch (Throwable t) {
                JSONObject err = new JSONObject();
                try {
                    err.put("error", String.valueOf(t.getMessage()));
                } catch (Exception ignored) {
                }
                return err.toString();
            }
        }

        private Object route(String url, String method, JSONObject body) throws Exception {
            Bot bot = Bot.get(act);
            switch (url) {
                case "/api/config":
                    return "PUT".equals(method) ? bot.save(body) : bot.config();
                case "/api/config/reset":
                    return bot.reset();
                case "/api/riwayat":
                    return bot.riwayatTerbaru();
                case "/api/status": {
                    JSONObject s = new JSONObject();
                    s.put("state", "android");
                    s.put("izin", izinNotifikasi(act));
                    s.put("terhubung", BotService.terhubung);
                    s.put("notifTerakhir", BotService.notifTerakhir);
                    s.put("alasanTerakhir", BotService.alasanTerakhir);
                    s.put("aktif", bot.config().optJSONObject("bot").optBoolean("aktif", true));
                    s.put("waBisnis", terpasang(act, BotService.WA_BISNIS));
                    PowerManager pm = (PowerManager) act.getSystemService(Context.POWER_SERVICE);
                    s.put("baterai", pm != null && pm.isIgnoringBatteryOptimizations(act.getPackageName()));
                    return s;
                }
                case "/api/simulasi": {
                    synchronized (bot) {
                        if (body.optBoolean("reset")) {
                            bot.sim.reset("sim");
                            return hasil(new Engine.Result(), "Percakapan simulasi diulang dari awal");
                        }
                        double menit = body.optDouble("menitBerlalu", 0);
                        String teks = body.optString("teks", "");
                        if (menit > 0) {
                            Engine.Session s = bot.sim.session("sim");
                            s.lastSeen -= (long) (menit * 60_000);
                            s.pausedUntil -= (long) (menit * 60_000);
                            if (teks.isEmpty()) return hasil(new Engine.Result(), null);
                        }
                        Engine.Result r = bot.sim.handle("sim", teks, body.optString("nama", "Pelanggan"), System.currentTimeMillis());
                        return hasil(r, r.note);
                    }
                }
                case "/api/android/izin":
                    buka(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                    return ok();
                case "/api/android/info":
                    buka(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + act.getPackageName())));
                    return ok();
                case "/api/android/baterai":
                    try {
                        buka(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + act.getPackageName())));
                    } catch (Exception e) {
                        buka(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    }
                    return ok();
                default:
                    throw new Exception("Tidak tersedia di aplikasi Android: " + url);
            }
        }

        private void buka(Intent i) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        }

        private static JSONObject ok() throws Exception {
            return new JSONObject().put("ok", true);
        }

        private static JSONObject hasil(Engine.Result r, String note) throws Exception {
            JSONObject o = new JSONObject();
            o.put("replies", new org.json.JSONArray(r.replies));
            if (note != null) o.put("note", note);
            return o;
        }
    }
}
