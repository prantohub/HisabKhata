package com.hisabkhata.app.widgets;

import android.content.Context;

import com.hisabkhata.app.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/** Widget 5: a month's income, expense and profit, the app's own profit rules, last six months chart. */
public class MonthlyWidget extends WidgetBase {
    @Override String titleKey() { return "t_month"; }
    @Override String openTarget() { return json("acc", "Income Statement"); }

    /** 0 = this month, 1 = last month ... 5 */
    private static int back(Context c, int id) { return Math.floorMod(WidgetStore.getInt(c, id, "mback", 0), 6); }

    @Override String chip(W w) {
        JSONArray m = w.data.optJSONArray("months");
        if (m == null || m.length() == 0) return null;
        int i = Math.max(0, m.length() - 1 - back(w.c, w.id));
        return m.optJSONObject(i).optString("l");
    }

    @Override void cycle(Context c, int id) { WidgetStore.putInt(c, id, "mback", back(c, id) + 1); }

    @Override void body(W w) {
        JSONArray m = w.data.optJSONArray("months");
        if (m == null || m.length() == 0) { w.msg(w.t("empty")); return; }
        int n = m.length(), sel = Math.max(0, n - 1 - back(w.c, w.id));
        JSONObject cur = m.optJSONObject(sel), prev = sel > 0 ? m.optJSONObject(sel - 1) : null;
        double inc = cur.optDouble("i", 0), exp = cur.optDouble("e", 0), p = cur.optDouble("p", 0);
        int g = w.color(R.color.w_green), r = w.color(R.color.w_red);
        String pl = w.t(p >= 0 ? "profit" : "loss");
        String cmp = null; int cmpColor = 0;
        if (prev != null && w.shown) {
            double pp = prev.optDouble("p", 0);
            if (Math.abs(pp) > 0.5) {
                double pct = (p - pp) / Math.abs(pp) * 100;
                cmp = String.format(w.t("vsprev"), (pct >= 0 ? "▲ " : "▼ ") + String.format(Locale.US, "%.0f%%", Math.abs(pct)));
                cmpColor = pct >= 0 ? g : r;
            }
        }
        if (w.rows == 1) { w.hero(pl, Math.abs(p), null, 0); return; }
        if (w.cols == 2) {
            w.row(w.t("income"), inc, g, g);
            w.row(w.t("expense"), exp, r, r);
            w.row(pl, Math.abs(p), 0, p >= 0 ? g : r);
            return;
        }
        if (w.rows >= 3) w.hero(pl, Math.abs(p), cmp, cmpColor);
        List<W.Tile> l = w.list();
        l.add(new W.Tile(w.t("income"), inc, g, null, 0, null));
        l.add(new W.Tile(w.t("expense"), exp, r, null, 0, null));
        if (w.rows < 3) l.add(new W.Tile(pl, Math.abs(p), p >= 0 ? g : r, cmp, cmpColor, null));
        w.tiles(l);
        if (w.rows >= 3) {
            String[] lab = new String[n]; double[] a = new double[n], e = new double[n];
            for (int i = 0; i < n; i++) { JSONObject o = m.optJSONObject(i); lab[i] = o.optString("l"); a[i] = o.optDouble("i", 0); e[i] = o.optDouble("e", 0); }
            w.chart(WidgetChart.months(lab, a, e, sel, w.shown, night(w.c), g, r));
        }
    }
}
