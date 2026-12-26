package com.hisabkhata.app.widgets;

import android.view.View;
import android.widget.RemoteViews;

import com.hisabkhata.app.R;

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
            {"a_income", R.drawable.ic_w_in, R.color.w_green, new String[]{"Accounts", "Voucher Entry", CV}},
            {"a_expense", R.drawable.ic_w_out, R.color.w_red, new String[]{"Accounts", "Voucher Entry", DV}},
            {"a_receive", R.drawable.ic_w_receive, R.color.w_blue, new String[]{"Accounts", "Voucher Entry", CV}},
            {"a_give", R.drawable.ic_w_give, R.color.w_purple, new String[]{"Accounts", "Voucher Entry", DV}},
            {"a_sale", R.drawable.ic_w_sale, R.color.w_accent, new String[]{"Task", "Sales", "Sales/Invoice Bill"}},
            {"a_purchase", R.drawable.ic_w_purchase, R.color.w_orange, new String[]{"Task", "Purchase", "Purchase"}},
    };

    @Override void body(W w) {
        int count = w.cols == 2 ? (w.rows == 1 ? 2 : 4) : (w.rows >= 3 ? 6 : 4);
        int perRow = w.cols == 2 ? 2 : (count == 6 ? 3 : 4);
        if (w.rows == 1) w.root.setViewVisibility(R.id.head, View.GONE);
        RemoteViews box = null;
        for (int i = 0; i < count; i++) {
            if (i % perRow == 0) {
                if (box != null) w.root.addView(R.id.body, box);
                box = new RemoteViews(w.c.getPackageName(), R.layout.w_hbox);
            }
            Object[] a = A[i];
            RemoteViews b = new RemoteViews(w.c.getPackageName(), R.layout.w_action);
            b.setImageViewResource(R.id.icon, (Integer) a[1]);
            b.setInt(R.id.circ, "setColorFilter", w.color((Integer) a[2]));
            String label = w.t((String) a[0]);
            b.setTextViewText(R.id.lbl, label);
            b.setContentDescription(R.id.act, label);
            if (w.rows == 1) b.setViewVisibility(R.id.lbl, View.GONE);
            b.setOnClickPendingIntent(R.id.act, w.open(path((String[]) a[3]), 10 + i));
            box.addView(R.id.box, b);
        }
        if (box != null) w.root.addView(R.id.body, box);
    }
}
