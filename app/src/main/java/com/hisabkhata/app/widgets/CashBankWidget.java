package com.hisabkhata.app.widgets;

import com.hisabkhata.app.R;

import org.json.JSONArray;
import org.json.JSONObject;

/** Widget 6: cash in hand and every bank / bKash / Nagad account, with the total. */
public class CashBankWidget extends WidgetBase {
    @Override String titleKey() { return "t_cb"; }
    @Override String openTarget() { return json("acc", "Bank Summary"); }

    @Override void body(W w) {
        JSONArray acc = w.data.optJSONArray("acc");
        double total = w.data.optDouble("total", 0);
        if (w.rows == 1) { w.hero(w.t("total"), total, null, 0); return; }
        w.hero(w.t("total"), total, null, 0);
        if (acc == null || acc.length() == 0) { w.rowText(w.t("noacc")); return; }
        int max = w.rows == 2 ? (w.cols == 4 ? 2 : 1) : w.rows == 3 ? 3 : 6;
        int cc = w.color(R.color.w_accent), bc = w.color(R.color.w_blue), mc = w.color(R.color.w_purple);
        int n = acc.length(), shownN = n > max ? max - 1 : n;
        if (shownN < 1) shownN = 1;
        for (int i = 0; i < shownN && i < n; i++) {
            JSONObject a = acc.optJSONObject(i);
            String t = a.optString("t");
            String name = "cash".equals(t) ? w.t("cashhand") : a.optString("n");
            w.row(name, a.optDouble("b", 0), "cash".equals(t) ? cc : "mob".equals(t) ? mc : bc, 0);
        }
        if (n > shownN) w.rowText(String.format(w.t("more"), n - shownN));
    }
}
