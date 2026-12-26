package com.hisabkhata.app.widgets;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Widget 6: cash in hand and every bank / bKash / Nagad account, with the total. Accounts and their order can be chosen. */
public class CashBankWidget extends WidgetBase {
    @Override String titleKey() { return "t_cb"; }
    @Override String openTarget() { return json("acc", "Bank Summary"); }
    @Override String[][] items() { return new String[][]{{"total", "total"}}; }

    /** the accounts this widget shows, in its order: user's order first, then any new account */
    static List<JSONObject> chosen(JSONArray acc, WidgetConfig cfg, boolean includeOff) {
        List<JSONObject> all = new ArrayList<>(), out = new ArrayList<>();
        if (acc != null) for (int i = 0; i < acc.length(); i++) all.add(acc.optJSONObject(i));
        for (String n : cfg.accOrder) for (JSONObject a : all) if (a != null && n.equals(a.optString("n")) && !out.contains(a)) out.add(a);
        for (JSONObject a : all) if (a != null && !out.contains(a)) out.add(a);
        if (!includeOff) out.removeIf(a -> cfg.accOff.contains(a.optString("n")));
        return out;
    }

    @Override void body(W w) {
        List<JSONObject> list = chosen(w.data.optJSONArray("acc"), w.cfg, false);
        double total = 0;
        for (JSONObject a : list) total += a.optDouble("b", 0);
        boolean partial = !w.cfg.accOff.isEmpty();
        String tl = w.t("total") + (partial ? " *" : "");
        if (w.rows == 1) { w.hero(tl, total, null, null); return; }
        if (w.on("total")) w.hero(tl, total, null, null);
        if (list.isEmpty()) { w.rowText(w.t("noacc")); return; }
        int max = w.rows == 2 ? (w.cols == 4 ? 2 : 1) : w.rows == 3 ? 3 : 6;
        if (!w.on("total")) max += w.rows >= 3 ? 2 : 1;
        int n = list.size(), shownN = n > max ? Math.max(1, max - 1) : n;
        for (int i = 0; i < shownN; i++) {
            JSONObject a = list.get(i);
            String t = a.optString("t");
            String name = "cash".equals(t) ? w.t("cashhand") : a.optString("n");
            w.row(name, a.optDouble("b", 0), "cash".equals(t) ? w.accent() : "mob".equals(t) ? W.PURPLE : W.BLUE, null);
        }
        if (n > shownN) w.rowText(String.format(w.t("more"), n - shownN));
    }
}
