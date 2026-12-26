package com.hisabkhata.app.widgets;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/** Widget 5: a month's income, expense and profit, the app's own profit rules, last six months chart. */
public class MonthlyWidget extends WidgetBase {
    @Override String titleKey() { return "t_month"; }
    @Override String openTarget() { return json("acc", "Income Statement"); }
    @Override String[][] items() { return new String[][]{{"income", "income"}, {"expense", "expense"}, {"profit", "profit"}, {"compare", "i_compare"}, {"chart", "i_chart"}}; }
    @Override String[] filter() { return new String[]{"mback", "m0", "m1", "m2", "m3", "m4", "m5"}; }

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
        Col g = W.GREEN, r = W.RED, pc = p >= 0 ? g : r;
        String pl = w.t(p >= 0 ? "profit" : "loss");
        String cmp = null; Col cmpColor = null;
        if (prev != null && w.shown && w.on("compare")) {
            double pp = prev.optDouble("p", 0);
            if (Math.abs(pp) > 0.5) {
                double pct = (p - pp) / Math.abs(pp) * 100;
                cmp = String.format(w.t("vsprev"), (pct >= 0 ? "▲ " : "▼ ") + String.format(Locale.US, "%.0f%%", Math.abs(pct)));
                cmpColor = pct >= 0 ? g : r;
            }
        }
        if (w.rows == 1) { w.hero(pl, Math.abs(p), null, null); return; }
        if (w.cols == 2) {
            if (w.on("income")) w.row(w.t("income"), inc, g, g);
            if (w.on("expense")) w.row(w.t("expense"), exp, r, r);
            if (w.on("profit")) w.row(pl, Math.abs(p), null, pc);
            return;
        }
        boolean big = w.rows >= 3;
        if (big && w.on("profit")) w.hero(pl, Math.abs(p), cmp, cmpColor);
        List<W.Tile> l = w.list();
        if (w.on("income")) l.add(new W.Tile(w.t("income"), inc, g, null, null, null));
        if (w.on("expense")) l.add(new W.Tile(w.t("expense"), exp, r, null, null, null));
        if (!big && w.on("profit")) l.add(new W.Tile(pl, Math.abs(p), pc, cmp, cmpColor, null));
        w.tiles(l);
        if (big && w.on("chart")) {
            String[] lab = new String[n]; double[] a = new double[n], e = new double[n];
            for (int i = 0; i < n; i++) { JSONObject o = m.optJSONObject(i); lab[i] = o.optString("l"); a[i] = o.optDouble("i", 0); e[i] = o.optDouble("e", 0); }
            w.chart(WidgetChart.months(lab, a, e, sel, w.shown, w.dark, w.color(g), w.color(r)));
        }
    }
}
