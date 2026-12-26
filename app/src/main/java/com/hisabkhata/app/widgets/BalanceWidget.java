package com.hisabkhata.app.widgets;

import java.util.List;

/** Widget 1: total business balance with cash, bank and mobile banking. */
public class BalanceWidget extends WidgetBase {
    @Override String titleKey() { return "t_balance"; }
    @Override String openTarget() { return json("acc", "Bank Summary"); }
    @Override String[][] items() { return new String[][]{{"cash", "cash"}, {"bank", "bank"}, {"mob", "mob"}}; }

    @Override void body(W w) {
        double total = w.data.optDouble("total", 0), cash = w.data.optDouble("cash", 0),
                bank = w.data.optDouble("bank", 0), mob = w.data.optDouble("mob", 0);
        w.hero(w.t("total"), total, null, null);
        if (w.rows == 1) return;
        Col cc = w.accent(), bc = W.BLUE, mc = W.PURPLE;
        if (w.cols == 2) {
            if (w.on("cash")) w.row(w.t("cash"), cash, cc, null);
            if (w.on("bank")) w.row(w.t("bank"), bank, bc, null);
            if (w.on("mob") && (w.rows >= 3 || mob != 0)) w.row(w.t("mob"), mob, mc, null);
            return;
        }
        String tgt = openTarget();
        List<W.Tile> l = w.list();
        if (w.on("cash")) l.add(new W.Tile(w.t("cash"), cash, cc, null, null, json("acc", "Cash Book")));
        if (w.on("bank")) l.add(new W.Tile(w.t("bank"), bank, bc, null, null, tgt));
        if (w.on("mob")) l.add(new W.Tile(w.t("mob"), mob, mc, null, null, tgt));
        w.tiles(l);
    }
}
