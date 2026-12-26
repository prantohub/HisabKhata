package com.hisabkhata.app.widgets;

import android.view.View;
import android.widget.RemoteViews;

import com.hisabkhata.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Widget 4: shortcuts that open the right form in the app. Nothing is saved from the widget:
 * the form opens and the user fills it in and saves it themselves.
 */
public class QuickWidget extends WidgetBase {
    @Override String titleKey() { return "t_quick"; }
    @Override boolean showsMoney() { return false; }
    @Override String openTarget() { return "{}"; }

    private static final String CV = "Credit Voucher (Receive)", DV = "Debit Voucher (Payment)";
    // label key, icon, colour, app screen
    private static final Object[][] A = {
            {"a_income", R.drawable.ic_w_in, W.GREEN, new String[]{"Accounts", "Voucher Entry", CV}},
            {"a_expense", R.drawable.ic_w_out, W.RED, new String[]{"Accounts", "Voucher Entry", DV}},
            {"a_receive", R.drawable.ic_w_receive, W.BLUE, new String[]{"Accounts", "Voucher Entry", CV}},
            {"a_give", R.drawable.ic_w_give, W.PURPLE, new String[]{"Accounts", "Voucher Entry", DV}},
            {"a_sale", R.drawable.ic_w_sale, null, new String[]{"Task", "Sales", "Sales/Invoice Bill"}},
            {"a_purchase", R.drawable.ic_w_purchase, W.ORANGE, new String[]{"Task", "Purchase", "Purchase"}},
    };

    @Override String[][] items() {
        String[][] r = new String[A.length][];
        for (int i = 0; i < A.length; i++) r[i] = new String[]{(String) A[i][0], (String) A[i][0]};
        return r;
    }

    @Override void body(W w) {
        List<Object[]> on = new ArrayList<>();
        for (Object[] a : A) if (w.on((String) a[0])) on.add(a);
        int cap = w.cols == 2 ? (w.rows == 1 ? 2 : 4) : (w.rows >= 3 ? 6 : 4);
        int count = Math.min(cap, on.size());
        int perRow = w.cols == 2 ? 2 : (count > 4 ? 3 : 4);
        if (w.rows == 1) w.root.setViewVisibility(R.id.head, View.GONE);
        RemoteViews box = null;
        for (int i = 0; i < count; i++) {
            if (i % perRow == 0) {
                if (box != null) w.root.addView(R.id.body, box);
                box = w.view(R.layout.w_hbox);
            }
            Object[] a = on.get(i);
            RemoteViews b = w.view(R.layout.w_action);
            b.setImageViewResource(R.id.icon, (Integer) a[1]);
            Col col = a[2] == null ? w.accent() : (Col) a[2];
            w.paint(b, R.id.circ, "setColorFilter", col);
            String label = w.t((String) a[0]);
            b.setTextViewText(R.id.lbl, label);
            w.paint(b, R.id.lbl, "setTextColor", W.TEXT);
            w.size(b, R.id.lbl, 11);
            b.setContentDescription(R.id.act, label);
            if (w.rows == 1) b.setViewVisibility(R.id.lbl, View.GONE);
            b.setOnClickPendingIntent(R.id.act, w.open(path((String[]) a[3]), 10 + i));
            box.addView(R.id.box, b);
        }
        if (box != null) w.root.addView(R.id.body, box);
        if (count == 0) w.msg(w.t("noaction"));
    }
}
