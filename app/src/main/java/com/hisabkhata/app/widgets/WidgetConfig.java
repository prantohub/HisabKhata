package com.hisabkhata.app.widgets;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One widget's own look and content settings, kept by its AppWidget ID (independent per widget). */
final class WidgetConfig {
    String theme = "system";      // system | light | dark
    String bg = "solid";          // solid | gradient | transparent
    String accent = "red";        // red | blue | green | purple
    int radius = 20;              // 0..28 dp, steps of 4
    String text = "medium";       // small | medium | large
    String layout = "standard";   // compact | standard | detailed
    int opacity = 100;            // 30..100 %
    String currency = "sym";      // sym (৳ 1,23,456) | tk (Tk 1,23,456) | intl (৳ 123,456) | plain (1,23,456)
    boolean decimals = false;
    final Set<String> hidden = new HashSet<>();   // item keys switched off
    /** Cash & Bank: chosen accounts in the chosen order; empty = all, in the app's order */
    final List<String> accOrder = new ArrayList<>();
    final Set<String> accOff = new HashSet<>();

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("hk_widget", Context.MODE_PRIVATE);
    }

    static WidgetConfig load(Context c, int id) {
        WidgetConfig w = new WidgetConfig();
        try {
            String s = sp(c).getString("cfg_" + id, null);
            if (s == null) return w;
            JSONObject o = new JSONObject(s);
            w.theme = o.optString("theme", w.theme);
            w.bg = o.optString("bg", w.bg);
            w.accent = o.optString("accent", w.accent);
            w.radius = Math.max(0, Math.min(28, o.optInt("radius", w.radius) / 4 * 4));
            w.text = o.optString("text", w.text);
            w.layout = o.optString("layout", w.layout);
            w.opacity = Math.max(30, Math.min(100, o.optInt("opacity", w.opacity)));
            w.currency = o.optString("currency", w.currency);
            w.decimals = o.optBoolean("decimals", false);
            JSONArray h = o.optJSONArray("hidden");
            if (h != null) for (int i = 0; i < h.length(); i++) w.hidden.add(h.optString(i));
            JSONArray a = o.optJSONArray("accOrder");
            if (a != null) for (int i = 0; i < a.length(); i++) w.accOrder.add(a.optString(i));
            JSONArray f = o.optJSONArray("accOff");
            if (f != null) for (int i = 0; i < f.length(); i++) w.accOff.add(f.optString(i));
        } catch (Exception ignored) {}
        return w;
    }

    void save(Context c, int id) {
        try {
            JSONObject o = new JSONObject()
                    .put("theme", theme).put("bg", bg).put("accent", accent).put("radius", radius)
                    .put("text", text).put("layout", layout).put("opacity", opacity)
                    .put("currency", currency).put("decimals", decimals)
                    .put("hidden", new JSONArray(hidden)).put("accOrder", new JSONArray(accOrder))
                    .put("accOff", new JSONArray(accOff));
            sp(c).edit().putString("cfg_" + id, o.toString()).apply();
        } catch (Exception ignored) {}
    }

    boolean on(String item) { return !hidden.contains(item); }

    float textScale() { return "small".equals(text) ? 0.88f : "large".equals(text) ? 1.15f : 1f; }

    /** Global switch: while on, no widget shows amounts. */
    static boolean hideAll(Context c) { return sp(c).getBoolean("hide_all", false); }
    static void setHideAll(Context c, boolean v) {
        SharedPreferences.Editor e = sp(c).edit().putBoolean("hide_all", v);
        if (v) for (String k : sp(c).getAll().keySet()) if (k.startsWith("show_")) e.remove(k);
        e.apply();
    }
}
