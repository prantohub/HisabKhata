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
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import androidx.core.content.ContextCompat;

import com.hisabkhata.app.MainActivity;
import com.hisabkhata.app.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Shared base of the six Hisab Khata home screen widgets. The figures come from the app
 * (worked out by its own accounting code) and are kept in app-private storage; widgets only draw them.
 */
public abstract class WidgetBase extends AppWidgetProvider {
    public static final String EXTRA_OPEN = "hk_widget_open";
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
            try {
                WidgetBase w = k.getDeclaredConstructor().newInstance();
                for (int id : ids) w.render(c, m, id);
            } catch (Exception ignored) {}
        }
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
        super.onReceive(c, i);
        String a = i.getAction();
        int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (a == null || id == AppWidgetManager.INVALID_APPWIDGET_ID) return;
        if (A_EYE.equals(a)) WidgetStore.toggleShown(c, id);
        else if (A_CYCLE.equals(a)) cycle(c, id);
        else if (A_REFRESH.equals(a)) MainActivity.pokeWidgets();
        else return;
        render(c, AppWidgetManager.getInstance(c), id);
    }

    // ---- drawing ----
    void render(Context c, AppWidgetManager m, int id) {
        RemoteViews rv;
        if (Build.VERSION.SDK_INT >= 31) {
            Map<SizeF, RemoteViews> map = new HashMap<>();
            float[] ws = {110f, 180f}, hs = {40f, 100f, 160f, 230f};
            for (float w : ws) for (float h : hs) map.put(new SizeF(w, h), build(c, id, w, h));
            rv = new RemoteViews(map);
        } else {
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
            int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
            rv = build(c, id, w, h);
        }
        try { m.updateAppWidget(id, rv); } catch (Exception ignored) {}
    }

    RemoteViews build(Context c, int id, float wDp, float hDp) {
        W w = new W(c, id, wDp >= 180 ? 4 : 2, hDp < 90 ? 1 : hDp < 160 ? 2 : hDp < 230 ? 3 : 4, getClass());
        w.data = WidgetStore.data(c);
        w.lang = w.data != null ? w.data.optString("lang", WidgetStore.lang(c)) : WidgetStore.lang(c);
        w.shown = WidgetStore.shown(c, id);
        RemoteViews r = w.root;
        r.setTextViewText(R.id.htitle, WidgetText.get(w.lang, titleKey()));
        r.setOnClickPendingIntent(R.id.root, w.open(openTarget(), 0));
        boolean small = w.rows == 1;
        r.setViewVisibility(R.id.hicon, small ? View.GONE : View.VISIBLE);
        boolean money = showsMoney() && w.data != null && w.data.optBoolean("adm");
        if (money) {
            r.setViewVisibility(R.id.heye, View.VISIBLE);
            r.setImageViewResource(R.id.heye, w.shown ? R.drawable.ic_w_eye : R.drawable.ic_w_eye_off);
            r.setContentDescription(R.id.heye, w.shown ? "Hide amounts" : "Show amounts");
            r.setOnClickPendingIntent(R.id.heye, w.action(A_EYE));
            r.setViewVisibility(R.id.hrefresh, small ? View.GONE : View.VISIBLE);
            r.setOnClickPendingIntent(R.id.hrefresh, w.action(A_REFRESH));
        } else {
            r.setViewVisibility(R.id.heye, View.GONE);
            r.setViewVisibility(R.id.hrefresh, View.GONE);
        }
        String ch = money ? chip(w) : null;
        if (ch != null && !small) {
            r.setViewVisibility(R.id.hchip, View.VISIBLE);
            r.setTextViewText(R.id.hchip, ch + "  ›");
            r.setOnClickPendingIntent(R.id.hchip, w.action(A_CYCLE));
        } else r.setViewVisibility(R.id.hchip, View.GONE);

        if (!showsMoney()) body(w);
        else if (w.data == null) w.msg(WidgetText.get(w.lang, "empty"));
        else if (!w.data.optBoolean("adm")) w.msg(WidgetText.get(w.lang, "adminonly"));
        else body(w);

        long ts = w.data == null ? 0 : w.data.optLong("ts", 0);
        if (money && ts > 0 && w.rows >= 3) {
            r.setViewVisibility(R.id.foot, View.VISIBLE);
            String t = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(ts));
            if (System.currentTimeMillis() - ts > 20 * 3600_000L)
                t = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(ts));
            String biz = w.data.optString("biz", "");
            r.setTextViewText(R.id.foot, (biz.isEmpty() ? "" : biz + " · ") + String.format(WidgetText.get(w.lang, "updated"), t));
        } else r.setViewVisibility(R.id.foot, View.GONE);
        return r;
    }

    // ---- helpers ----
    /** Taka with Indian grouping: ৳ 21,69,419 */
    static String money(double v) {
        boolean neg = v < -0.5;
        String s = Long.toString(Math.round(Math.abs(v)));
        if (s.length() > 3) {
            String last = s.substring(s.length() - 3), rest = s.substring(0, s.length() - 3);
            StringBuilder b = new StringBuilder();
            while (rest.length() > 2) { b.insert(0, "," + rest.substring(rest.length() - 2)); rest = rest.substring(0, rest.length() - 2); }
            s = rest + b + "," + last;
        }
        return (neg ? "-" : "") + "৳ " + s;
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

    /** One widget being drawn at one size. */
    static final class W {
        final Context c;
        final int id, cols, rows;
        final Class<?> cls;
        final RemoteViews root;
        JSONObject data;
        String lang = "en";
        boolean shown;
        private int seq = 1;

        W(Context c, int id, int cols, int rows, Class<?> cls) {
            this.c = c; this.id = id; this.cols = cols; this.rows = rows; this.cls = cls;
            root = new RemoteViews(c.getPackageName(), R.layout.w_root);
        }

        String t(String k) { return WidgetText.get(lang, k); }
        String amt(double v) { return shown ? money(v) : "৳ ••••••"; }
        int color(int res) { return ContextCompat.getColor(c, res); }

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

        void msg(String text) {
            RemoteViews m = new RemoteViews(c.getPackageName(), R.layout.w_msg);
            m.setTextViewText(R.id.msg, text);
            root.addView(R.id.body, m);
        }

        /** big figure with a label */
        void hero(String label, double v, String sub, int subColor) {
            RemoteViews h = new RemoteViews(c.getPackageName(), rows == 1 ? R.layout.w_hero_s : R.layout.w_hero);
            h.setTextViewText(R.id.lbl, label);
            h.setTextViewText(R.id.val, amt(v));
            if (sub != null && rows > 1) {
                h.setViewVisibility(R.id.sub, View.VISIBLE);
                h.setTextViewText(R.id.sub, sub);
                if (subColor != 0) h.setTextColor(R.id.sub, subColor);
            }
            root.addView(R.id.body, h);
        }

        /** label ........ amount */
        void row(String label, double v, int dot, int valColor) {
            RemoteViews h = new RemoteViews(c.getPackageName(), R.layout.w_row);
            h.setTextViewText(R.id.lbl, label);
            h.setTextViewText(R.id.val, amt(v));
            if (dot != 0) h.setInt(R.id.dot, "setColorFilter", dot);
            else h.setViewVisibility(R.id.dot, View.GONE);
            if (valColor != 0 && shown) h.setTextColor(R.id.val, valColor);
            root.addView(R.id.body, h);
        }

        void rowText(String text) {
            RemoteViews h = new RemoteViews(c.getPackageName(), R.layout.w_row);
            h.setTextViewText(R.id.lbl, text);
            h.setViewVisibility(R.id.val, View.GONE);
            h.setViewVisibility(R.id.dot, View.GONE);
            root.addView(R.id.body, h);
        }

        static final class Tile {
            final String label, sub; final double v; final int color, subColor; final String target;
            Tile(String label, double v, int color, String sub, int subColor, String target) {
                this.label = label; this.v = v; this.color = color; this.sub = sub; this.subColor = subColor; this.target = target;
            }
        }

        /** a row of small cards side by side */
        void tiles(List<Tile> list) {
            RemoteViews box = new RemoteViews(c.getPackageName(), R.layout.w_hbox);
            for (Tile t : list) {
                RemoteViews h = new RemoteViews(c.getPackageName(), R.layout.w_tile);
                h.setTextViewText(R.id.lbl, t.label);
                h.setTextViewText(R.id.val, amt(t.v));
                if (t.color != 0) {
                    h.setInt(R.id.dot, "setColorFilter", t.color);
                    if (shown) h.setTextColor(R.id.val, t.color);
                } else h.setViewVisibility(R.id.dot, View.GONE);
                if (t.sub != null && rows >= 2) {
                    h.setViewVisibility(R.id.sub, View.VISIBLE);
                    h.setTextViewText(R.id.sub, t.sub);
                    if (t.subColor != 0) h.setTextColor(R.id.sub, t.subColor);
                }
                if (t.target != null) h.setOnClickPendingIntent(R.id.tile, open(t.target, seq++));
                box.addView(R.id.box, h);
            }
            root.addView(R.id.body, box);
        }

        void chart(Bitmap b) {
            RemoteViews h = new RemoteViews(c.getPackageName(), R.layout.w_chart);
            h.setImageViewBitmap(R.id.img, b);
            root.addView(R.id.body, h);
        }

        List<Tile> list() { return new ArrayList<>(); }
    }
}
