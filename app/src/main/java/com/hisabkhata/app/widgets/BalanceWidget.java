package com.hisabkhata.app.widgets;

import com.hisabkhata.app.R;

import java.util.List;

/** Widget 1: total business balance with cash, bank and mobile banking. */
public class BalanceWidget extends WidgetBase {
    @Override String titleKey() { return "t_balance"; }
    @Override String openTarget() { return json("acc", "Bank Summary"); }

    @Override void body(W w) {
        double total = w.data.optDouble("total", 0), cash = w.data.optDouble("cash", 0),
                bank = w.data.optDouble("bank", 0), mob = w.data.optDouble("mob", 0);
        w.hero(w.t("total"), total, null, 0);
        if (w.rows == 1) return;
        int cc = w.color(R.color.w_accent), bc = w.color(R.color.w_blue), mc = w.color(R.color.w_purple);
        if (w.cols == 2) {
            w.row(w.t("cash"), cash, cc, 0);
            w.row(w.t("bank"), bank, bc, 0);
            if (w.rows >= 3 || mob != 0) w.row(w.t("mob"), mob, mc, 0);
            return;
        }
        String tgt = openTarget();
        List<W.Tile> l = w.list();
        l.add(new W.Tile(w.t("cash"), cash, cc, null, 0, json("acc", "Cash Book")));
        l.add(new W.Tile(w.t("bank"), bank, bc, null, 0, tgt));
        l.add(new W.Tile(w.t("mob"), mob, mc, null, 0, tgt));
        w.tiles(l);
    }
}
