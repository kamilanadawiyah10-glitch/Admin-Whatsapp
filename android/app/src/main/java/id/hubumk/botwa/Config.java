package id.hubumk.botwa;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.UUID;

/** Merapikan config: melengkapi kolom yang hilang dari bawaan dan memberi id pada menu baru. */
public final class Config {
    private Config() {}

    public static JSONObject normalize(JSONObject cfg, JSONObject def) throws JSONException {
        JSONObject c = cfg == null ? new JSONObject() : new JSONObject(cfg.toString());
        Iterator<String> it = def.keys();
        while (it.hasNext()) {
            String k = it.next();
            Object dv = def.get(k);
            if (!c.has(k) || c.isNull(k)) {
                c.put(k, dv instanceof JSONObject ? new JSONObject(dv.toString())
                        : dv instanceof JSONArray ? new JSONArray(dv.toString()) : dv);
            } else if (dv instanceof JSONObject && c.opt(k) instanceof JSONObject) {
                JSONObject cv = c.getJSONObject(k);
                Iterator<String> it2 = ((JSONObject) dv).keys();
                while (it2.hasNext()) {
                    String k2 = it2.next();
                    if (!cv.has(k2)) cv.put(k2, ((JSONObject) dv).get(k2));
                }
            }
        }
        JSONArray menu = c.optJSONArray("menu");
        for (int i = 0; menu != null && i < menu.length(); i++) {
            JSONObject m = menu.optJSONObject(i);
            if (m == null) continue;
            ensureId(m);
            if (!m.has("sub")) m.put("sub", new JSONArray());
            JSONArray sub = m.optJSONArray("sub");
            for (int j = 0; sub != null && j < sub.length(); j++) {
                JSONObject x = sub.optJSONObject(j);
                if (x != null) ensureId(x);
            }
        }
        JSONArray faq = c.optJSONArray("faq");
        for (int i = 0; faq != null && i < faq.length(); i++) {
            JSONObject f = faq.optJSONObject(i);
            if (f != null) ensureId(f);
        }
        return c;
    }

    private static void ensureId(JSONObject o) throws JSONException {
        if (o.optString("id", "").isEmpty()) o.put("id", UUID.randomUUID().toString().substring(0, 8));
    }
}
