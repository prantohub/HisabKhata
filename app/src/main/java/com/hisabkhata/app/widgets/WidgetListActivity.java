package com.hisabkhata.app.widgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.content.res.ColorStateList;

/** Settings → Home Screen Widgets: the widgets on the home screen, the global hide switch, and adding a widget. */
public class WidgetListActivity extends AppCompatActivity {
    private static final int BRAND = 0xFFB3122E;
    private String lang;
    private boolean dark;
    private int cBg, cCard, cText, cText2, cLine;
    private LinearLayout col;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        lang = WidgetStore.lang(this);
        dark = WidgetBase.night(this);
        cBg = dark ? 0xFF121417 : 0xFFF3F4F6;
        cCard = dark ? 0xFF1E2126 : 0xFFFFFFFF;
        cText = dark ? 0xFFF2F3F5 : 0xFF14161A;
        cText2 = dark ? 0xFFA9AFB9 : 0xFF5F6570;
        cLine = dark ? 0xFF30333B : 0xFFE6E8EC;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg);
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(BRAND);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 30, Color.WHITE, false);
        back.setPadding(dp(12), 0, dp(12), dp(4));
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        bar.addView(text(t("s_list"), 18, Color.WHITE, true));
        page.addView(bar);
        ScrollView sc = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(4), dp(14), dp(24));
        sc.addView(col);
        page.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(page, (v, ins) -> {
            Insets s = ins.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(s.left, 0, s.right, s.bottom);
            bar.setPadding(dp(6), dp(12) + s.top, dp(16), dp(12));
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
    }

    private String t(String k) { return WidgetText.get(lang, k); }
    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private LinearLayout card(String title) {
        TextView h = text(title, 13, cText2, true);
        h.setPadding(dp(6), dp(16), 0, dp(6));
        col.addView(h);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(cCard);
        g.setCornerRadius(dp(16));
        c.setBackground(g);
        c.setPadding(dp(14), dp(4), dp(14), dp(4));
        col.addView(c);
        return c;
    }

    private void line(LinearLayout p) {
        View l = new View(this);
        l.setBackgroundColor(cLine);
        p.addView(l, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
    }

    private void fill() {
        col.removeAllViews();
        AppWidgetManager m = AppWidgetManager.getInstance(this);

        // privacy
        LinearLayout pr = card(t("s_privacy"));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(text(t("s_hideall"), 15, cText, false));
        TextView sub = text(t("s_hideall_sub"), 12, cText2, false);
        sub.setPadding(0, dp(2), dp(8), 0);
        tx.addView(sub);
        row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(WidgetConfig.hideAll(this));
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{BRAND, dark ? 0xFF9AA0A8 : 0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x66B3122E, dark ? 0xFF3A3E46 : 0xFFC9CDD3}));
        sw.setOnCheckedChangeListener((b, v) -> { WidgetConfig.setHideAll(this, v); WidgetBase.updateAll(this); });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        pr.addView(row);

        // placed widgets
        LinearLayout pl = card(t("s_placed"));
        int n = 0;
        for (Class<? extends WidgetBase> k : WidgetBase.ALL) {
            int[] ids = m.getAppWidgetIds(new ComponentName(this, k));
            WidgetBase w = WidgetBase.make(k);
            if (ids == null || w == null) continue;
            for (int id : ids) {
                if (n++ > 0) line(pl);
                LinearLayout r = new LinearLayout(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, dp(12), 0, dp(12));
                LinearLayout tt = new LinearLayout(this);
                tt.setOrientation(LinearLayout.VERTICAL);
                tt.addView(text(t(w.titleKey()), 15, cText, true));
                tt.addView(text(String.format(t("s_widget_no"), id), 12, cText2, false));
                r.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView go = text(t("s_customize") + "  ›", 14, BRAND, true);
                r.addView(go);
                r.setOnClickListener(v -> startActivity(new Intent(this, WidgetConfigActivity.class)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)));
                pl.addView(r);
            }
        }
        if (n == 0) {
            TextView e = text(t("s_none"), 14, cText2, false);
            e.setPadding(0, dp(12), 0, dp(12));
            pl.addView(e);
        }

        // add a widget
        LinearLayout ad = card(t("s_add"));
        boolean pin = m.isRequestPinAppWidgetSupported();
        int i = 0;
        for (Class<? extends WidgetBase> k : WidgetBase.ALL) {
            WidgetBase w = WidgetBase.make(k);
            if (w == null) continue;
            if (i++ > 0) line(ad);
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(12), 0, dp(12));
            r.addView(text(t(w.titleKey()), 15, cText, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(text("+", 22, BRAND, true));
            r.setOnClickListener(v -> {
                if (pin) m.requestPinAppWidget(new ComponentName(this, k), null, null);
                else Toast.makeText(this, t("s_add_manual"), Toast.LENGTH_LONG).show();
            });
            ad.addView(r);
        }
        if (!pin) {
            TextView e = text(t("s_add_manual"), 12, cText2, false);
            e.setPadding(0, dp(4), 0, dp(10));
            ad.addView(e);
        }
    }
}
