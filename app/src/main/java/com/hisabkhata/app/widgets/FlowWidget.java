package com.hisabkhata.app.widgets;

import android.content.Context;

import org.json.JSONObject;

import java.util.List;

/** Widget 2: money in, money out and net cash flow for today / yesterday / this week / this month. */
public class FlowWidget extends WidgetBase {
    static final String[] PERIODS = {"today", "yday", "week", "month"};

    @Override String titleKey() { return "t_flow"; }
    @Override String openTarget() { return json("acc", "Day Book"); }
    @Override String[][] items() { return new String[][]{{"income", "income"}, {"expense", "expense"}, {"net", "net"}, {"bar", "i_bar"}}; }
    @Override String[] filter() { return new String[]{"period", "today", "yday", "week", "month"}; }

    private static int period(Context c, int id) {
        return Math.floorMod(WidgetStore.getInt(c, id, "period", 0), PERIODS.length);
    }

    @Override String chip(W w) { return w.t(PERIODS[period(w.c, w.id)]); }
    @Override void cycle(Context c, int id) { WidgetStore.putInt(c, id, "period", period(c, id) + 1); }

    @Override void body(W w) {
        JSONObject f = w.data.optJSONObject("flow");
        JSONObject p = f == null ? null : f.optJSONObject(PERIODS[period(w.c, w.id)]);
        double in = p == null ? 0 : p.optDouble("i", 0), out = p == null ? 0 : p.optDouble("o", 0), net = in - out;
        Col g = W.GREEN, r = W.RED, nc = net >= 0 ? g : r;
        if (w.rows == 1) { w.hero(w.t("net"), net, null, null); return; }
        if (w.cols == 2) {
            if (w.on("income")) w.row(w.t("income"), in, g, g);
            if (w.on("expense")) w.row(w.t("expense"), out, r, r);
            if (w.on("net")) w.row(w.t("net"), net, null, nc);
            return;
        }
        boolean big = w.rows >= 3;
        if (big && w.on("net")) w.hero(w.t("net") + " · " + chip(w), net, null, null);
        List<W.Tile> l = w.list();
        if (w.on("income")) l.add(new W.Tile(w.t("income"), in, g, null, null, null));
        if (w.on("expense")) l.add(new W.Tile(w.t("expense"), out, r, null, null, null));
        if (!big && w.on("net")) l.add(new W.Tile(w.t("net"), net, nc, null, null, null));
        w.tiles(l);
        if (big && w.on("bar")) w.chart(WidgetChart.split(in, out, w.shown, w.dark, w.color(g), w.color(r)));
    }
}
