package com.hisabkhata.app.widgets;

import com.hisabkhata.app.R;

import java.util.List;

/** Widget 3: what customers owe and what is owed to suppliers. */
public class DueWidget extends WidgetBase {
    @Override String titleKey() { return "t_due"; }
    @Override String openTarget() { return json("acc", "Due List"); }

    @Override void body(W w) {
        double rec = w.data.optDouble("rec", 0), pay = w.data.optDouble("pay", 0);
        int rn = w.data.optInt("recN", 0), pn = w.data.optInt("payN", 0);
        int g = w.color(R.color.w_green), r = w.color(R.color.w_red);
        if (w.rows == 1) { w.hero(w.t("rec"), rec, null, 0); return; }
        if (w.cols == 2) {
            w.row(w.t("rec"), rec, g, g);
            w.row(w.t("pay"), pay, r, r);
            if (w.rows >= 3) w.row(w.t("netdue"), rec - pay, 0, 0);
            return;
        }
        if (w.rows >= 3) w.hero(w.t("netdue") + " (" + w.t("rec") + " − " + w.t("pay") + ")", rec - pay, null, 0);
        List<W.Tile> l = w.list();
        String tgt = openTarget();
        l.add(new W.Tile(w.t("rec"), rec, g, String.format(w.t("parties"), rn), 0, tgt));
        l.add(new W.Tile(w.t("pay"), pay, r, String.format(w.t("parties"), pn), 0, tgt));
        w.tiles(l);
    }
}
