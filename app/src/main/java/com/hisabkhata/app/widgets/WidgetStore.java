package com.hisabkhata.app.widgets;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/**
 * App-private storage for the widgets: the latest figures from the app, and each widget's own
 * settings, kept by its AppWidget ID. No sign-in tokens are ever kept here.
 */
final class WidgetStore {
    private WidgetStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("hk_widget", Context.MODE_PRIVATE);
    }

    static void saveData(Context c, String json, String lang) {
        sp(c).edit().putString("data", json).putString("lang", lang).apply();
    }

    static JSONObject data(Context c) {
        try {
            String s = sp(c).getString("data", null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static String lang(Context c) { return sp(c).getString("lang", "en"); }

    /** Logout: forget the figures and hide every widget's amounts again. */
    static void clear(Context c) {
        SharedPreferences p = sp(c);
        SharedPreferences.Editor e = p.edit().remove("data");
        for (String k : p.getAll().keySet()) if (k.startsWith("show_")) e.remove(k);
        e.apply();
    }

    /** Amounts are hidden until the eye is tapped; a new widget always starts hidden. */
    static boolean shown(Context c, int id) { return sp(c).getBoolean("show_" + id, false); }
    static void toggleShown(Context c, int id) { sp(c).edit().putBoolean("show_" + id, !shown(c, id)).apply(); }

    static int getInt(Context c, int id, String key, int def) { return sp(c).getInt(key + "_" + id, def); }
    static void putInt(Context c, int id, String key, int v) { sp(c).edit().putInt(key + "_" + id, v).apply(); }

    /** A widget was removed: drop only its own settings. */
    static void forget(Context c, int id) {
        SharedPreferences p = sp(c);
        SharedPreferences.Editor e = p.edit();
        String end = "_" + id;
        for (String k : p.getAll().keySet()) if (k.endsWith(end)) e.remove(k);
        e.apply();
    }
}
