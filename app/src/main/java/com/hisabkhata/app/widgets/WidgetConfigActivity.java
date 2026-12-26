package com.hisabkhata.app.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings → Home Screen Widgets → Customize. Changes one widget only (by its AppWidget ID), with a live preview.
 * Also opened by the launcher when a widget is added or reconfigured, and by the gear on the widget.
 */
public class WidgetConfigActivity extends AppCompatActivity {
    public static final String EXTRA_FROM_WIDGET = "hk_from_widget";
    private static final int BRAND = 0xFFB3122E;

    private int id = AppWidgetManager.INVALID_APPWIDGET_ID;
    private WidgetBase widget;
    private WidgetConfig cfg;
    private String lang;
    private boolean dark;
    private FrameLayout previewHost;
    private LinearLayout accList;
    private float prevW = 250, prevH = 110;

    // colours of this screen
    private int cBg, cCard, cText, cText2, cLine, cChip;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Bundle ex = getIntent().getExtras();
        if (ex != null) id = ex.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        // if the user backs out of the first-time screen, the widget is still added with the defaults
        setResult(Activity.RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        widget = id == AppWidgetManager.INVALID_APPWIDGET_ID ? null : WidgetBase.forId(this, id);
        if (widget == null) { finish(); return; }
        cfg = WidgetConfig.load(this, id);
        lang = WidgetStore.lang(this);
        dark = WidgetBase.night(this);
        cBg = dark ? 0xFF121417 : 0xFFF3F4F6;
        cCard = dark ? 0xFF1E2126 : 0xFFFFFFFF;
        cText = dark ? 0xFFF2F3F5 : 0xFF14161A;
        cText2 = dark ? 0xFFA9AFB9 : 0xFF5F6570;
        cLine = dark ? 0xFF30333B : 0xFFE6E8EC;
        cChip = dark ? 0xFF2A2D33 : 0xFFF1F2F4;

        Bundle o = AppWidgetManager.getInstance(this).getAppWidgetOptions(id);
        if (o != null) {
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (w > 0) prevW = w;
            if (h > 0) prevH = h;
            else if (widget instanceof MonthlyWidget || widget instanceof CashBankWidget) prevH = 180;
            else if (widget instanceof QuickWidget) prevH = 60;
        }
        buildUi();
    }

    private String t(String k) { return WidgetText.get(lang, k); }
    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private void buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg);

        // top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(BRAND);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(6), dp(10), dp(16), dp(10));
        TextView back = text("‹", 30, Color.WHITE, false);
        back.setPadding(dp(12), 0, dp(12), dp(4));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        tt.addView(text(t("s_title"), 18, Color.WHITE, true));
        TextView sub = text(t(widget.titleKey()) + " · " + String.format(t("s_widget_no"), id), 12, 0xDDFFFFFF, false);
        tt.addView(sub);
        bar.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(bar);

        // preview, fixed above the settings
        FrameLayout pv = new FrameLayout(this);
        GradientDrawable wall = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                dark ? new int[]{0xFF2B3442, 0xFF141820} : new int[]{0xFF8EC5FC, 0xFFE0C3FC});
        pv.setBackground(wall);
        pv.setPadding(dp(16), dp(16), dp(16), dp(16));
        previewHost = new FrameLayout(this);
        pv.addView(previewHost, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        View shield = new View(this);   // the preview is only a picture: taps must not run the widget's buttons
        shield.setClickable(true);
        pv.addView(shield, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.addView(pv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(6), dp(14), dp(20));
        sc.addView(col);
        page.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        boolean money = widget.showsMoney();
        LinearLayout look = card(col, null);
        choice(look, t("s_theme"), new String[]{"system", "light", "dark"}, cfg.theme, v -> cfg.theme = v);
        choice(look, t("s_bg"), new String[]{"solid", "gradient", "transparent"}, cfg.bg, v -> cfg.bg = v);
        accents(look);
        slider(look, t("s_radius"), 0, 7, cfg.radius / 4, v -> v * 4 + " dp", v -> cfg.radius = v * 4);
        slider(look, t("s_opacity"), 0, 14, (cfg.opacity - 30) / 5, v -> (30 + v * 5) + "%", v -> cfg.opacity = 30 + v * 5);
        choice(look, t("s_text"), new String[]{"small", "medium", "large"}, cfg.text, v -> cfg.text = v);
        choice(look, t("s_layout"), new String[]{"compact", "standard", "detailed"}, cfg.layout, v -> cfg.layout = v);

        if (money) {
            LinearLayout num = card(col, t("s_currency"));
            String[] cur = {"sym", "tk", "intl", "plain"};
            String[] curL = {"৳ 1,23,456", "Tk 1,23,456", "৳ 123,456", "1,23,456"};
            chips(num, cur, curL, cfg.currency, v -> cfg.currency = v, 2);
            toggle(num, t("s_decimals"), null, cfg.decimals, v -> cfg.decimals = v);

            String[] f = widget.filter();
            if (f != null) {
                LinearLayout fc = card(col, t("s_filter"));
                String[] keys = new String[f.length - 1], labels = new String[f.length - 1];
                for (int i = 1; i < f.length; i++) { keys[i - 1] = String.valueOf(i - 1); labels[i - 1] = t(f[i]); }
                int curF = Math.floorMod(WidgetStore.getInt(this, id, f[0], 0), keys.length);
                chips(fc, keys, labels, String.valueOf(curF), v -> { WidgetStore.putInt(this, id, f[0], Integer.parseInt(v)); }, keys.length > 4 ? 3 : 2);
            }
        }

        LinearLayout it = card(col, t("s_items"));
        for (String[] item : widget.items()) {
            String key = item[0];
            toggle(it, t(item[1]), null, cfg.on(key), v -> { if (v) cfg.hidden.remove(key); else cfg.hidden.add(key); });
        }

        if (widget instanceof CashBankWidget) {
            LinearLayout ac = card(col, t("s_accounts"));
            accList = new LinearLayout(this);
            accList.setOrientation(LinearLayout.VERTICAL);
            ac.addView(accList);
            fillAccounts();
        }

        if (money) {
            LinearLayout pr = card(col, t("s_privacy"));
            toggle(pr, t("s_hideall"), t("s_hideall_sub"), WidgetConfig.hideAll(this), v -> { WidgetConfig.setHideAll(this, v); WidgetBase.updateAll(this); });
        }

        // save
        TextView save = text(t("s_save"), 16, Color.WHITE, true);
        save.setGravity(Gravity.CENTER);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(BRAND);
        sb.setCornerRadius(dp(14));
        save.setBackground(sb);
        save.setPadding(0, dp(14), 0, dp(14));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(14), dp(8), dp(14), dp(12));
        page.addView(save, slp);

        ViewCompat.setOnApplyWindowInsetsListener(page, (v, ins) -> {
            Insets s = ins.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(s.left, 0, s.right, s.bottom);
            bar.setPadding(dp(6), dp(10) + s.top, dp(16), dp(10));
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(page);
        refresh();
    }

    @Override
    protected void onDestroy() {
        // the date filter and the global switch apply at once, saved or not
        if (widget != null) WidgetBase.update(this, id);
        super.onDestroy();
    }

    private void save() {
        cfg.save(this, id);
        WidgetBase.updateAll(this);
        Toast.makeText(this, t("s_saved"), Toast.LENGTH_SHORT).show();
        setResult(Activity.RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        finish();
    }

    /** redraw the preview with the settings as they are now */
    private void refresh() {
        try {
            RemoteViews rv = widget.build(this, id, prevW, prevH, cfg);
            View v = rv.apply(this, previewHost);
            previewHost.removeAllViews();
            int maxW = getResources().getDisplayMetrics().widthPixels - dp(32);
            int w = Math.min(dp(prevW), maxW);
            previewHost.addView(v, new FrameLayout.LayoutParams(w, dp(prevH)));
        } catch (Exception e) {
            android.util.Log.w(WidgetBase.TAG, "preview failed", e);
        }
    }

    // ---- building blocks ----
    private interface Pick { void set(String v); }
    private interface IntPick { void set(int v); }
    private interface Fmt { String f(int v); }
    private interface BoolPick { void set(boolean v); }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        if (title != null) {
            TextView h = text(title, 13, cText2, true);
            h.setPadding(dp(6), dp(16), 0, dp(6));
            parent.addView(h);
        }
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(cCard);
        g.setCornerRadius(dp(16));
        c.setBackground(g);
        c.setPadding(dp(14), dp(6), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (title == null) lp.topMargin = dp(12);
        parent.addView(c, lp);
        return c;
    }

    private void label(LinearLayout p, String s) {
        TextView l = text(s, 14, cText, false);
        l.setPadding(0, dp(10), 0, dp(6));
        p.addView(l);
    }

    private void choice(LinearLayout p, String title, String[] keys, String cur, Pick pick) {
        label(p, title);
        String[] labels = new String[keys.length];
        for (int i = 0; i < keys.length; i++) labels[i] = t("o_" + keys[i]);
        chips(p, keys, labels, cur, pick, keys.length);
    }

    /** a group of buttons where one is chosen; perRow buttons in each row */
    private void chips(LinearLayout p, String[] keys, String[] labels, String cur, Pick pick, int perRow) {
        List<TextView> all = new ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < keys.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rl.bottomMargin = dp(6);
                p.addView(row, rl);
            }
            TextView c = text(labels[i], 13, cText, false);
            c.setGravity(Gravity.CENTER);
            c.setSingleLine(true);
            c.setPadding(dp(6), dp(9), dp(6), dp(9));
            c.setTag(keys[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(3), 0, dp(3), 0);
            row.addView(c, lp);
            all.add(c);
            final String k = keys[i];
            c.setOnClickListener(v -> { pick.set(k); paintChips(all, k); refresh(); });
        }
        // keep rows even
        if (row != null) for (int i = keys.length % perRow; i != 0 && i < perRow; i++) {
            View sp = new View(this);
            row.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        }
        paintChips(all, cur);
    }

    private void paintChips(List<TextView> all, String cur) {
        for (TextView c : all) {
            boolean on = c.getTag().equals(cur);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(on ? BRAND : cChip);
            c.setBackground(g);
            c.setTextColor(on ? Color.WHITE : cText);
            c.setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void accents(LinearLayout p) {
        label(p, t("s_accent"));
        String[] keys = {"red", "blue", "green", "purple"};
        int[] colors = dark ? new int[]{0xFFFF6B81, 0xFF6EA2FF, 0xFF3DD68C, 0xFFB18CFF} : new int[]{0xFFB3122E, 0xFF2563C9, 0xFF12915A, 0xFF7A45D1};
        LinearLayout row = new LinearLayout(this);
        List<View> dots = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View dot = new View(this);
            dot.setTag(new int[]{colors[i]});
            dots.add(dot);
            cell.addView(dot, new LinearLayout.LayoutParams(dp(34), dp(34)));
            TextView l = text(t("o_" + keys[i]), 12, cText2, false);
            l.setPadding(0, dp(4), 0, 0);
            cell.addView(l);
            final String k = keys[i];
            cell.setOnClickListener(v -> { cfg.accent = k; paintDots(dots, keys, k); refresh(); });
            cell.setContentDescription(t("o_" + keys[i]));
            row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        p.addView(row);
        paintDots(dots, keys, cfg.accent);
    }

    private void paintDots(List<View> dots, String[] keys, String cur) {
        for (int i = 0; i < dots.size(); i++) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(((int[]) dots.get(i).getTag())[0]);
            if (keys[i].equals(cur)) g.setStroke(dp(3), cText);
            dots.get(i).setBackground(g);
        }
    }

    private void slider(LinearLayout p, String title, int min, int max, int cur, Fmt fmt, IntPick pick) {
        LinearLayout head = new LinearLayout(this);
        TextView l = text(title, 14, cText, false);
        TextView val = text(fmt.f(cur), 13, BRAND, true);
        head.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(val);
        head.setPadding(0, dp(10), 0, 0);
        p.addView(head);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(cur - min);
        s.setProgressTintList(ColorStateList.valueOf(BRAND));
        s.setThumbTintList(ColorStateList.valueOf(BRAND));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int v, boolean user) { pick.set(v + min); val.setText(fmt.f(v + min)); refresh(); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        p.addView(s);
    }

    private void toggle(LinearLayout p, String title, String sub, boolean cur, BoolPick pick) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(text(title, 14, cText, false));
        if (sub != null) { TextView s = text(sub, 12, cText2, false); s.setPadding(0, dp(2), dp(8), 0); tx.addView(s); }
        row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(cur);
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{BRAND, dark ? 0xFF9AA0A8 : 0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x66B3122E, dark ? 0xFF3A3E46 : 0xFFC9CDD3}));
        sw.setOnCheckedChangeListener((b, v) -> { pick.set(v); refresh(); });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        p.addView(row);
    }

    /** Cash & Bank: tick the accounts to show and move them up or down */
    private void fillAccounts() {
        accList.removeAllViews();
        JSONObject d = WidgetStore.data(this);
        List<JSONObject> list = CashBankWidget.chosen(d == null ? null : d.optJSONArray("acc"), cfg, true);
        if (list.isEmpty()) {
            TextView e = text(t("s_accounts_none"), 13, cText2, false);
            e.setPadding(0, dp(8), 0, dp(8));
            accList.addView(e);
            return;
        }
        List<String> names = new ArrayList<>();
        for (JSONObject a : list) names.add(a.optString("n"));
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            JSONObject a = list.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            if (i > 0) {
                View line = new View(this);
                line.setBackgroundColor(cLine);
                accList.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
            }
            CheckBox cb = new CheckBox(this);
            cb.setChecked(!cfg.accOff.contains(n));
            cb.setButtonTintList(ColorStateList.valueOf(BRAND));
            cb.setOnCheckedChangeListener((b, v) -> { if (v) cfg.accOff.remove(n); else cfg.accOff.add(n); refresh(); });
            row.addView(cb);
            String shown = "cash".equals(a.optString("t")) ? t("cashhand") : n;
            row.addView(text(shown, 14, cText, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final int idx = i;
            row.addView(arrow("▲", idx > 0, () -> move(names, idx, -1)));
            row.addView(arrow("▼", idx < names.size() - 1, () -> move(names, idx, 1)));
            accList.addView(row);
        }
    }

    private TextView arrow(String s, boolean enabled, Runnable r) {
        TextView v = text(s, 15, enabled ? BRAND : cLine, false);
        v.setPadding(dp(12), dp(10), dp(12), dp(10));
        v.setEnabled(enabled);
        if (enabled) v.setOnClickListener(x -> r.run());
        return v;
    }

    private void move(List<String> names, int i, int dir) {
        int j = i + dir;
        if (j < 0 || j >= names.size()) return;
        String x = names.get(i);
        names.set(i, names.get(j));
        names.set(j, x);
        cfg.accOrder.clear();
        cfg.accOrder.addAll(names);
        fillAccounts();
        refresh();
    }
}
