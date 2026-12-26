package com.hisabkhata.app.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import com.hisabkhata.app.MainActivity;
import com.hisabkhata.app.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Shared base of the six Hisab Khata home screen widgets. The figures come from the app
 * (worked out by its own accounting code) and are kept in app-private storage; widgets only draw them.
 * Each widget has its own settings (WidgetConfig), kept by its AppWidget ID.
 */
public abstract class WidgetBase extends AppWidgetProvider {
    public static final String EXTRA_OPEN = "hk_widget_open";
    static final String TAG = "HKWidget";
    static final String A_EYE = "com.hisabkhata.app.widget.EYE";
    static final String A_REFRESH = "com.hisabkhata.app.widget.REFRESH";
    static final String A_CYCLE = "com.hisabkhata.app.widget.CYCLE";

    @SuppressWarnings("unchecked")
    static final Class<? extends WidgetBase>[] ALL = new Class[]{
            BalanceWidget.class, FlowWidget.class, DueWidget.class,
            QuickWidget.class, MonthlyWidget.class, CashBankWidget.class};

    // ---- what each widget supplies ----
    abstract String titleKey();
    abstract void body(W w);
    boolean showsMoney() { return true; }
    String chip(W w) { return null; }
    void cycle(Context c, int id) {}
    /** where tapping the widget goes in the app */
    abstract String openTarget();
    /** items the user can switch on or off: {key, label key} */
    abstract String[][] items();
    /** the "date filter" this widget has, for the settings screen: {pref key, label keys...} or null */
    String[] filter() { return null; }

    // ---- from the app ----
    /** New figures from the app: keep them and redraw every widget. */
    public static void store(Context c, String json) {
        String lang = "en";
        try { lang = new JSONObject(json).optString("lang", "en"); } catch (Exception ignored) {}
        WidgetStore.saveData(c, json, lang);
        updateAll(c);
    }

    /** Logout: forget the figures and hide the amounts again. */
    public static void clearAll(Context c) {
        WidgetStore.clear(c);
        updateAll(c);
    }

    public static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (Class<? extends WidgetBase> k : ALL) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
            if (ids == null || ids.length == 0) continue;
            WidgetBase w = make(k);
            if (w != null) for (int id : ids) w.render(c, m, id);
        }
    }

    static WidgetBase make(Class<? extends WidgetBase> k) {
        try { return k.getDeclaredConstructor().newInstance(); } catch (Exception e) { return null; }
    }

    /** The widget class placed with this ID (null if it is not one of ours). */
    static WidgetBase forId(Context c, int id) {
        try {
            ComponentName p = AppWidgetManager.getInstance(c).getAppWidgetInfo(id).provider;
            for (Class<? extends WidgetBase> k : ALL) if (k.getName().equals(p.getClassName())) return make(k);
        } catch (Exception ignored) {}
        return null;
    }

    static void update(Context c, int id) {
        WidgetBase w = forId(c, id);
        if (w != null) w.render(c, AppWidgetManager.getInstance(c), id);
    }

    // ---- AppWidgetProvider ----
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) render(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        render(c, m, id);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) WidgetStore.forget(c, id);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (A_EYE.equals(a) || A_CYCLE.equals(a) || A_REFRESH.equals(a)) {
            int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return;
            if (A_EYE.equals(a)) WidgetStore.toggleShown(c, id);
            else if (A_CYCLE.equals(a)) cycle(c, id);
            else MainActivity.pokeWidgets();
            render(c, AppWidgetManager.getInstance(c), id);
            return;
        }
        super.onReceive(c, i);
    }

    // ---- drawing ----
    void render(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (w <= 0) w = 250;
        if (h <= 0) h = 110;
        try {
            m.updateAppWidget(id, build(c, id, w, h, WidgetConfig.load(c, id)));
        } catch (Exception e) {
            Log.w(TAG, "update failed for " + getClass().getSimpleName() + " " + id, e);
        }
    }

    RemoteViews build(Context c, int id, float wDp, float hDp, WidgetConfig cfg) {
        int realRows = hDp < 90 ? 1 : hDp < 160 ? 2 : hDp < 230 ? 3 : 4;
        int rows = "compact".equals(cfg.layout) ? Math.min(realRows, 2) : realRows;
        W w = new W(c, id, wDp >= 180 ? 4 : 2, rows, getClass(), cfg);
        w.data = WidgetStore.data(c);
        w.lang = w.data != null ? w.data.optString("lang", WidgetStore.lang(c)) : WidgetStore.lang(c);
        boolean hideAll = WidgetConfig.hideAll(c);
        w.shown = !hideAll && WidgetStore.shown(c, id);
        RemoteViews r = w.root;
        w.background();

        r.setTextViewText(R.id.htitle, WidgetText.get(w.lang, titleKey()));
        w.paint(r, R.id.htitle, "setTextColor", W.TEXT2);
        w.size(r, R.id.htitle, 12);
        r.setOnClickPendingIntent(R.id.root, w.open(openTarget(), 0));
        boolean small = w.rows == 1;
        r.setViewVisibility(R.id.hicon, small ? View.GONE : View.VISIBLE);
        boolean money = showsMoney() && w.data != null && w.data.optBoolean("adm");
        if (money && !hideAll) {
            r.setViewVisibility(R.id.heye, View.VISIBLE);
            r.setImageViewResource(R.id.heye, w.shown ? R.drawable.ic_w_eye : R.drawable.ic_w_eye_off);
            r.setContentDescription(R.id.heye, w.shown ? "Hide amounts" : "Show amounts");
            r.setOnClickPendingIntent(R.id.heye, w.action(A_EYE));
            w.paint(r, R.id.heye, "setColorFilter", W.TEXT2);
        } else r.setViewVisibility(R.id.heye, View.GONE);
        if (money && !small) {
            r.setViewVisibility(R.id.hrefresh, View.VISIBLE);
            r.setOnClickPendingIntent(R.id.hrefresh, w.action(A_REFRESH));
            w.paint(r, R.id.hrefresh, "setColorFilter", W.TEXT2);
        } else r.setViewVisibility(R.id.hrefresh, View.GONE);
        if (w.cols == 4 && realRows >= 2) {
            r.setViewVisibility(R.id.hgear, View.VISIBLE);
            r.setOnClickPendingIntent(R.id.hgear, w.settings());
            w.paint(r, R.id.hgear, "setColorFilter", W.TEXT2);
        } else r.setViewVisibility(R.id.hgear, View.GONE);

        String ch = money ? chip(w) : null;
        if (ch != null && !small) {
            r.setViewVisibility(R.id.hchip, View.VISIBLE);
            r.setTextViewText(R.id.hchip, ch + "  ›");
            r.setOnClickPendingIntent(R.id.hchip, w.action(A_CYCLE));
            w.paint(r, R.id.hchip, "setTextColor", w.accent());
            w.size(r, R.id.hchip, 11);
        } else r.setViewVisibility(R.id.hchip, View.GONE);

        if (!showsMoney()) body(w);
        else if (w.data == null) w.msg(WidgetText.get(w.lang, "empty"));
        else if (!w.data.optBoolean("adm")) w.msg(WidgetText.get(w.lang, "adminonly"));
        else body(w);

        long ts = w.data == null ? 0 : w.data.optLong("ts", 0);
        int footRows = "detailed".equals(cfg.layout) ? 2 : "compact".equals(cfg.layout) ? 9 : 3;
        if (money && ts > 0 && w.rows >= footRows) {
            r.setViewVisibility(R.id.foot, View.VISIBLE);
            String t = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(ts));
            if (System.currentTimeMillis() - ts > 20 * 3600_000L)
                t = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(ts));
            String biz = w.data.optString("biz", "");
            r.setTextViewText(R.id.foot, (biz.isEmpty() ? "" : biz + " · ") + String.format(WidgetText.get(w.lang, "updated"), t));
            w.paint(r, R.id.foot, "setTextColor", W.TEXT3);
            w.size(r, R.id.foot, 10);
        } else r.setViewVisibility(R.id.foot, View.GONE);
        return r;
    }

    // ---- helpers ----
    /** Money in the widget's chosen format. Indian grouping: 21,69,419; international: 2,169,419. */
    static String money(double v, WidgetConfig cfg) {
        boolean neg = v < (cfg.decimals ? -0.005 : -0.5);
        double a = Math.abs(v);
        long whole = cfg.decimals ? (long) Math.floor(a + 1e-9) : Math.round(a);
        String s = Long.toString(whole);
        if ("intl".equals(cfg.currency)) {
            s = String.format(Locale.US, "%,d", whole);
        } else if (s.length() > 3) {
            String last = s.substring(s.length() - 3), rest = s.substring(0, s.length() - 3);
            StringBuilder b = new StringBuilder();
            while (rest.length() > 2) { b.insert(0, "," + rest.substring(rest.length() - 2)); rest = rest.substring(0, rest.length() - 2); }
            s = rest + b + "," + last;
        }
        if (cfg.decimals) s += String.format(Locale.US, ".%02d", Math.round((a - whole) * 100) % 100);
        String sym = "tk".equals(cfg.currency) ? "Tk " : "plain".equals(cfg.currency) ? "" : "৳ ";
        return (neg ? "-" : "") + sym + s;
    }

    static String json(String reg, String rep) {
        try { return new JSONObject().put("reg", reg).put("rep", rep).toString(); } catch (Exception e) { return "{}"; }
    }

    static String path(String... p) {
        try { return new JSONObject().put("p", new JSONArray(p)).toString(); } catch (Exception e) { return "{}"; }
    }

    static boolean night(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** A colour with its light and dark value, and the resource that follows the phone's theme. */
    static final class Col {
        final int res, light, dark;
        Col(int res, int light, int dark) { this.res = res; this.light = light; this.dark = dark; }
    }

    /** One widget being drawn at one size. */
    static final class W {
        static final Col BG = new Col(R.color.w_bg, 0xFFFFFFFF, 0xFF1B1D22);
        static final Col TEXT = new Col(R.color.w_text, 0xFF14161A, 0xFFF2F3F5);
        static final Col TEXT2 = new Col(R.color.w_text2, 0xFF5F6570, 0xFFA9AFB9);
        static final Col TEXT3 = new Col(R.color.w_text3, 0xFF8A909A, 0xFF7D838D);
        static final Col GREEN = new Col(R.color.w_green, 0xFF12915A, 0xFF3DD68C);
        static final Col RED = new Col(R.color.w_red, 0xFFD0342C, 0xFFFF6B6B);
        static final Col BLUE = new Col(R.color.w_blue, 0xFF2563C9, 0xFF6EA2FF);
        static final Col PURPLE = new Col(R.color.w_purple, 0xFF7A45D1, 0xFFB18CFF);
        static final Col ORANGE = new Col(R.color.w_orange, 0xFFD9730D, 0xFFFFA65C);
        static final Col ACC_RED = new Col(R.color.w_acc_red, 0xFFB3122E, 0xFFFF6B81);
        static final Col ACC_BLUE = new Col(R.color.w_acc_blue, 0xFF2563C9, 0xFF6EA2FF);
        static final Col ACC_GREEN = new Col(R.color.w_acc_green, 0xFF12915A, 0xFF3DD68C);
        static final Col ACC_PURPLE = new Col(R.color.w_acc_purple, 0xFF7A45D1, 0xFFB18CFF);

        final Context c;
        final int id, cols, rows;
        final Class<?> cls;
        final RemoteViews root;
        final WidgetConfig cfg;
        final boolean dark, live;
        JSONObject data;
        String lang = "en";
        boolean shown;
        private int seq = 1;

        W(Context c, int id, int cols, int rows, Class<?> cls, WidgetConfig cfg) {
            this.c = c; this.id = id; this.cols = cols; this.rows = rows; this.cls = cls; this.cfg = cfg;
            root = new RemoteViews(c.getPackageName(), R.layout.w_root);
            // the launcher re-applies a new update onto the widget already on screen when the layout is the same,
            // so the old content must be cleared first, or every refresh adds another copy
            root.removeAllViews(R.id.body);
            root.setViewVisibility(R.id.head, View.VISIBLE);
            boolean sys = "system".equals(cfg.theme);
            dark = "dark".equals(cfg.theme) || (sys && night(c));
            // Android 12+: colours given as resources follow the phone's light/dark switch by themselves
            live = sys && Build.VERSION.SDK_INT >= 31;
        }

        String t(String k) { return WidgetText.get(lang, k); }
        String amt(double v) { return shown ? money(v, cfg) : ("plain".equals(cfg.currency) ? "••••••" : ("tk".equals(cfg.currency) ? "Tk " : "৳ ") + "••••••"); }
        boolean on(String item) { return cfg.on(item); }

        Col accent() {
            switch (cfg.accent) {
                case "blue": return ACC_BLUE;
                case "green": return ACC_GREEN;
                case "purple": return ACC_PURPLE;
                default: return ACC_RED;
            }
        }

        int color(Col k) { return dark ? k.dark : k.light; }

        void paint(RemoteViews rv, int view, String method, Col k) {
            if (live) rv.setColor(view, method, k.res);
            else rv.setInt(view, method, color(k));
        }

        void size(RemoteViews rv, int view, float sp) {
            rv.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_SP, sp * cfg.textScale());
        }

        /** background: colour, gradient, transparency and corner radius */
        void background() {
            int r = Math.max(0, Math.min(28, cfg.radius / 4 * 4));
            int base = c.getResources().getIdentifier("w_bgr_" + r, "drawable", c.getPackageName());
            int grad = c.getResources().getIdentifier("w_bggr_" + r, "drawable", c.getPackageName());
            if (base != 0) root.setImageViewResource(R.id.bgbase, base);
            if (grad != 0) root.setImageViewResource(R.id.bggrad, grad);
            paint(root, R.id.bgbase, "setColorFilter", BG);
            int alpha = Math.round(255f * cfg.opacity / 100f);
            boolean transparent = "transparent".equals(cfg.bg);
            root.setInt(R.id.bgbase, "setImageAlpha", transparent ? 0 : alpha);
            if ("gradient".equals(cfg.bg)) {
                root.setViewVisibility(R.id.bggrad, View.VISIBLE);
                paint(root, R.id.bggrad, "setColorFilter", accent());
                root.setInt(R.id.bggrad, "setImageAlpha", alpha);
            } else root.setViewVisibility(R.id.bggrad, View.GONE);
        }

        PendingIntent action(String a) {
            Intent i = new Intent(c, cls).setAction(a)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .setData(Uri.parse("hkw://" + a + "/" + id));
            return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        PendingIntent open(String target, int n) {
            Intent i = new Intent(c, MainActivity.class).setAction("com.hisabkhata.app.widget.OPEN")
                    .putExtra(EXTRA_OPEN, target)
                    .setData(Uri.parse("hkw://open/" + id + "/" + n + "/" + Objects.hashCode(target)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            return PendingIntent.getActivity(c, id * 31 + n, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        PendingIntent settings() {
            Intent i = new Intent(c, WidgetConfigActivity.class)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(WidgetConfigActivity.EXTRA_FROM_WIDGET, true)
                    .setData(Uri.parse("hkw://settings/" + id))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return PendingIntent.getActivity(c, id * 31 + 30, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        RemoteViews view(int layout) { return new RemoteViews(c.getPackageName(), layout); }

        void msg(String text) {
            RemoteViews m = view(R.layout.w_msg);
            m.setTextViewText(R.id.msg, text);
            paint(m, R.id.msg, "setTextColor", TEXT2);
            size(m, R.id.msg, 12);
            root.addView(R.id.body, m);
        }

        /** big figure with a label */
        void hero(String label, double v, String sub, Col subColor) {
            RemoteViews h = view(rows == 1 ? R.layout.w_hero_s : R.layout.w_hero);
            h.setTextViewText(R.id.lbl, label);
            h.setTextViewText(R.id.val, amt(v));
            paint(h, R.id.lbl, "setTextColor", TEXT3);
            paint(h, R.id.val, "setTextColor", TEXT);
            size(h, R.id.lbl, 11);
            if (sub != null && rows > 1) {
                h.setViewVisibility(R.id.sub, View.VISIBLE);
                h.setTextViewText(R.id.sub, sub);
                paint(h, R.id.sub, "setTextColor", subColor != null ? subColor : TEXT3);
                size(h, R.id.sub, 11);
            }
            root.addView(R.id.body, h);
        }

        /** label ........ amount */
        void row(String label, double v, Col dot, Col valColor) {
            RemoteViews h = view(R.layout.w_row);
            h.setTextViewText(R.id.lbl, label);
            h.setTextViewText(R.id.val, amt(v));
            paint(h, R.id.lbl, "setTextColor", TEXT2);
            paint(h, R.id.val, "setTextColor", valColor != null && shown ? valColor : TEXT);
            size(h, R.id.lbl, 12);
            size(h, R.id.val, 13);
            if (dot != null) paint(h, R.id.dot, "setColorFilter", dot);
            else h.setViewVisibility(R.id.dot, View.GONE);
            root.addView(R.id.body, h);
        }

        void rowText(String text) {
            RemoteViews h = view(R.layout.w_row);
            h.setTextViewText(R.id.lbl, text);
            paint(h, R.id.lbl, "setTextColor", TEXT3);
            size(h, R.id.lbl, 11);
            h.setViewVisibility(R.id.val, View.GONE);
            h.setViewVisibility(R.id.dot, View.GONE);
            root.addView(R.id.body, h);
        }

        static final class Tile {
            final String label, sub, target; final double v; final Col color, subColor;
            Tile(String label, double v, Col color, String sub, Col subColor, String target) {
                this.label = label; this.v = v; this.color = color; this.sub = sub; this.subColor = subColor; this.target = target;
            }
        }

        /** a row of small cards side by side */
        void tiles(List<Tile> list) {
            if (list.isEmpty()) return;
            RemoteViews box = view(R.layout.w_hbox);
            for (Tile t : list) {
                RemoteViews h = view(R.layout.w_tile);
                h.setTextViewText(R.id.lbl, t.label);
                h.setTextViewText(R.id.val, amt(t.v));
                paint(h, R.id.lbl, "setTextColor", TEXT2);
                paint(h, R.id.val, "setTextColor", t.color != null && shown ? t.color : TEXT);
                size(h, R.id.lbl, 11);
                if (t.color != null) paint(h, R.id.dot, "setColorFilter", t.color);
                else h.setViewVisibility(R.id.dot, View.GONE);
                if (t.sub != null && rows >= 2) {
                    h.setViewVisibility(R.id.sub, View.VISIBLE);
                    h.setTextViewText(R.id.sub, t.sub);
                    paint(h, R.id.sub, "setTextColor", t.subColor != null ? t.subColor : TEXT3);
                    size(h, R.id.sub, 10);
                }
                if (t.target != null) h.setOnClickPendingIntent(R.id.tile, open(t.target, seq++));
                box.addView(R.id.box, h);
            }
            root.addView(R.id.body, box);
        }

        void chart(Bitmap b) {
            RemoteViews h = view(R.layout.w_chart);
            h.setImageViewBitmap(R.id.img, b);
            root.addView(R.id.body, h);
        }

        List<Tile> list() { return new ArrayList<>(); }
    }
}
