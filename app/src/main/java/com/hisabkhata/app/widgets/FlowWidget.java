package com.hisabkhata.app.widgets;

import android.content.Context;

import com.hisabkhata.app.R;

import org.json.JSONObject;

import java.util.List;

/** Widget 2: money in, money out and net cash flow for today / yesterday / this week / this month. */
public class FlowWidget extends WidgetBase {
    static final String[] PERIODS = {"today", "yday", "week", "month"};

    @Override String titleKey() { return "t_flow"; }
    @Override String openTarget() { return json("acc", "Day Book"); }

    private static int period(Context c, int id) {
        return Math.floorMod(WidgetStore.getInt(c, id, "period", 0), PERIODS.length);
    }

    @Override String chip(W w) { return w.t(PERIODS[period(w.c, w.id)]); }
    @Override void cycle(Context c, int id) { WidgetStore.putInt(c, id, "period", period(c, id) + 1); }

    @Override void body(W w) {
        JSONObject f = w.data.optJSONObject("flow");
        JSONObject p = f == null ? null : f.optJSONObject(PERIODS[period(w.c, w.id)]);
        double in = p == null ? 0 : p.optDouble("i", 0), out = p == null ? 0 : p.optDouble("o", 0), net = in - out;
        int g = w.color(R.color.w_green), r = w.color(R.color.w_red);
        if (w.rows == 1) { w.hero(w.t("net"), net, null, 0); return; }
        if (w.cols == 2) {
            w.row(w.t("income"), in, g, g);
            w.row(w.t("expense"), out, r, r);
            w.row(w.t("net"), net, 0, net >= 0 ? g : r);
            return;
        }
        if (w.rows >= 3) w.hero(w.t("net") + " · " + chip(w), net, null, 0);
        List<W.Tile> l = w.list();
        l.add(new W.Tile(w.t("income"), in, g, null, 0, null));
        l.add(new W.Tile(w.t("expense"), out, r, null, 0, null));
        if (w.rows < 3) l.add(new W.Tile(w.t("net"), net, net >= 0 ? g : r, null, 0, null));
        w.tiles(l);
        if (w.rows >= 3) w.chart(WidgetChart.split(in, out, w.shown, night(w.c), g, r));
    }
}
