package com.hisabkhata.app.widgets;

import java.util.List;

/** Widget 3: what customers owe and what is owed to suppliers. */
public class DueWidget extends WidgetBase {
    @Override String titleKey() { return "t_due"; }
    @Override String openTarget() { return json("acc", "Due List"); }
    @Override String[][] items() { return new String[][]{{"rec", "rec"}, {"pay", "pay"}, {"net", "netdue"}, {"count", "i_count"}}; }

    @Override void body(W w) {
        double rec = w.data.optDouble("rec", 0), pay = w.data.optDouble("pay", 0);
        int rn = w.data.optInt("recN", 0), pn = w.data.optInt("payN", 0);
        Col g = W.GREEN, r = W.RED;
        boolean cnt = w.on("count");
        if (w.rows == 1) { w.hero(w.t("rec"), rec, null, null); return; }
        if (w.cols == 2) {
            if (w.on("rec")) w.row(w.t("rec"), rec, g, g);
            if (w.on("pay")) w.row(w.t("pay"), pay, r, r);
            if (w.rows >= 3 && w.on("net")) w.row(w.t("netdue"), rec - pay, null, null);
            return;
        }
        if (w.rows >= 3 && w.on("net")) w.hero(w.t("netdue") + " (" + w.t("rec") + " − " + w.t("pay") + ")", rec - pay, null, null);
        List<W.Tile> l = w.list();
        String tgt = openTarget();
        if (w.on("rec")) l.add(new W.Tile(w.t("rec"), rec, g, cnt ? String.format(w.t(rn == 1 ? "party" : "parties"), rn) : null, null, tgt));
        if (w.on("pay")) l.add(new W.Tile(w.t("pay"), pay, r, cnt ? String.format(w.t(pn == 1 ? "party" : "parties"), pn) : null, null, tgt));
        w.tiles(l);
    }
}
