package com.hisabkhata.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Executors;

/**
 * Checks the GitHub Releases of this app for a newer APK and installs it in a few taps:
 * "Update" downloads it, then Android's own install screen opens ("Install").
 * Releases are tagged v1.0.N where N is the versionCode (the GitHub build number).
 */
final class Updater {
    private static final String APK_NAME = "HisabKhata.apk";
    private static final long CHECK_EVERY_MS = 2L * 60 * 1000;   // when the app comes back to the front: at most every 2 minutes

    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences prefs;
    private long downloadId = -1;
    private BroadcastReceiver receiver;
    private File pendingApk;          // waiting for the "install unknown apps" permission
    private boolean checking, dialogShown, finished;
    private android.app.Dialog sheet;
    private LinearLayout body;
    private RingView ring;
    private TextView ringPct, ringSub, dlStats, dlStatus;
    private long lastBytes = -1, lastAt;
    private double speed;
    private Runnable poller;

    Updater(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences("hk_update", Context.MODE_PRIVATE);
    }

    /** Call once when the app starts: always checks. */
    void onStart() { check(false); }

    /** Call from onResume. */
    void onResume() {
        if (pendingApk != null && activity.getPackageManager().canRequestPackageInstalls()) {
            File f = pendingApk;
            pendingApk = null;
            install(f);
            return;
        }
        long last = prefs.getLong("last_check", 0);
        if (System.currentTimeMillis() - last >= CHECK_EVERY_MS) check(false);
    }

    void onDestroy() {
        if (receiver != null) {
            try { activity.unregisterReceiver(receiver); } catch (Exception ignored) { }
            receiver = null;
        }
    }

    /** Looks for a newer release. userAsked=true also reports "you have the latest version". */
    void check(boolean userAsked) {
        if (checking || BuildConfig.UPDATE_REPO.isEmpty()) return;
        checking = true;
        Executors.newSingleThreadExecutor().execute(() -> {
            Release r = null;
            try { r = fetchLatest(); } catch (Exception ignored) { }
            if (r == null) try { r = fetchLatestByRedirect(); } catch (Exception ignored) { }
            final Release rel = r;
            main.post(() -> {
                checking = false;
                if (activity.isFinishing()) return;
                if (rel == null) {
                    if (userAsked) toast("Could not check for updates. Check the internet connection.");
                    return;
                }
                prefs.edit().putLong("last_check", System.currentTimeMillis()).apply();
                if (rel.versionCode > BuildConfig.VERSION_CODE) offer(rel);
                else if (userAsked) toast("Hisab Khata is up to date (version " + BuildConfig.VERSION_NAME + ").");
            });
        });
    }

    static final class Release {
        int versionCode;
        long size;
        String name, url, notes;
    }

    private static Release fetchLatest() throws Exception {
        URL u = new URL("https://api.github.com/repos/" + BuildConfig.UPDATE_REPO + "/releases/latest");
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "HisabKhataAndroid/" + BuildConfig.VERSION_NAME);
        try {
            if (c.getResponseCode() != 200) return null;
            JSONObject j = new JSONObject(read(c.getInputStream()));
            String tag = j.optString("tag_name", "");
            int dot = tag.lastIndexOf('.');
            if (dot < 0) return null;
            Release r = new Release();
            r.versionCode = Integer.parseInt(tag.substring(dot + 1).replaceAll("\\D", ""));
            r.name = tag.replaceFirst("^v", "");
            r.notes = j.optString("body", "");
            JSONArray assets = j.optJSONArray("assets");
            if (assets != null) for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (APK_NAME.equals(a.optString("name"))) { r.url = a.optString("browser_download_url"); r.size = a.optLong("size", 0); }
            }
            return r.url == null || r.url.isEmpty() ? null : r;
        } finally {
            c.disconnect();
        }
    }

    /** Fallback when the GitHub API refuses (it allows only 60 checks an hour per network):
     *  github.com/<repo>/releases/latest redirects to .../releases/tag/v1.0.N, which needs no API. */
    private static Release fetchLatestByRedirect() throws Exception {
        URL u = new URL("https://github.com/" + BuildConfig.UPDATE_REPO + "/releases/latest");
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setRequestMethod("HEAD");
        c.setRequestProperty("User-Agent", "HisabKhataAndroid/" + BuildConfig.VERSION_NAME);
        try {
            int code = c.getResponseCode();
            if (code < 300 || code >= 400) return null;
            String loc = c.getHeaderField("Location");
            if (loc == null) return null;
            int t = loc.lastIndexOf("/tag/");
            if (t < 0) return null;
            String tag = loc.substring(t + 5);
            int dot = tag.lastIndexOf('.');
            if (dot < 0) return null;
            Release r = new Release();
            r.versionCode = Integer.parseInt(tag.substring(dot + 1).replaceAll("\\D", ""));
            r.name = tag.replaceFirst("^v", "");
            r.notes = "";
            r.url = "https://github.com/" + BuildConfig.UPDATE_REPO + "/releases/download/" + tag + "/" + APK_NAME;
            return r;
        } finally {
            c.disconnect();
        }
    }

    /** Newest release on GitHub, or null (no internet). Used by the background update check too. */
    static Release latest() {
        Release r = null;
        try { r = fetchLatest(); } catch (Exception ignored) { }
        if (r == null) try { r = fetchLatestByRedirect(); } catch (Exception ignored) { }
        return r;
    }

    private static String read(InputStream in) throws Exception {
        try (InputStream s = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192];
            int n;
            while ((n = s.read(b)) > 0) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }

    // ------------------------------------------------------------------ update sheet (new design)
    private static final int ORANGE = 0xFFFF7A45, RED = 0xFFE9402F, MAROON = 0xFF960E28;

    private void offer(Release r) {
        if (dialogShown) return;
        dialogShown = true;
        buildSheet(r);
        showOfferBody(r);
        sheet.setOnDismissListener(d -> { dialogShown = false; });
        sheet.show();
    }

    /** Bottom sheet: gradient header with the 3D icon and versions; the body switches from "what's new" to the download. */
    private void buildSheet(Release r) {
        android.app.Dialog d = new android.app.Dialog(activity);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable cbg = new android.graphics.drawable.GradientDrawable();
        cbg.setColor(0xFFFFFBF7);
        float rad = dp(28);
        cbg.setCornerRadii(new float[]{rad, rad, rad, rad, 0, 0, 0, 0});
        card.setBackground(cbg);
        card.setClipToOutline(true);

        // header
        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(dp(20), dp(14), dp(20), dp(22));
        android.graphics.drawable.GradientDrawable hbg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{ORANGE, RED, MAROON});
        hbg.setCornerRadii(new float[]{rad, rad, rad, rad, 0, 0, 0, 0});
        head.setBackground(hbg);
        android.view.View grip = new android.view.View(activity);
        android.graphics.drawable.GradientDrawable gg = new android.graphics.drawable.GradientDrawable();
        gg.setColor(0x66FFFFFF); gg.setCornerRadius(dp(3));
        grip.setBackground(gg);
        head.addView(grip, new LinearLayout.LayoutParams(dp(40), dp(5)));
        android.widget.ImageView icon = new android.widget.ImageView(activity);
        icon.setImageResource(R.drawable.splash_icon);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(108), dp(108));
        ip.topMargin = dp(8);
        head.addView(icon, ip);
        TextView t = text("নতুন আপডেট এসেছে", 22, 0xFFFFFFFF, true);
        head.addView(t);
        TextView t2 = text("A new version of Hisab Khata is ready", 13, 0xFFFFE6DC, false);
        head.addView(t2);
        // version chips: current -> new
        LinearLayout chips = new LinearLayout(activity);
        chips.setGravity(Gravity.CENTER);
        chips.addView(chip(BuildConfig.VERSION_NAME, false));
        TextView arrow = text("  →  ", 16, 0xFFFFFFFF, true);
        chips.addView(arrow);
        chips.addView(chip(r.name, true));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = dp(12);
        head.addView(chips, cp);
        card.addView(head, new LinearLayout.LayoutParams(-1, -2));

        body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(18), dp(22), dp(22));
        card.addView(body, new LinearLayout.LayoutParams(-1, -2));

        d.setContentView(card);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(-1, -2);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.55f);
        }
        icon.setScaleX(0.6f); icon.setScaleY(0.6f); icon.setAlpha(0f);
        icon.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(120).setDuration(520)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
        sheet = d;
    }

    private void showOfferBody(Release r) {
        body.removeAllViews();
        body.addView(text("✨  What's new · নতুন যা আছে", 15, 0xFF5A1420, true, Gravity.START));
        String notes = cleanNotes(r.notes);
        TextView n = text(notes, 14, 0xFF3D3530, false, Gravity.START);
        n.setLineSpacing(dp(3), 1f);
        n.setMaxLines(7);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(8);
        body.addView(n, np);

        LinearLayout info = new LinearLayout(activity);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(dp(12), dp(10), dp(12), dp(10));
        android.graphics.drawable.GradientDrawable ib = new android.graphics.drawable.GradientDrawable();
        ib.setColor(0xFFFFF1EA); ib.setCornerRadius(dp(12));
        info.setBackground(ib);
        String sz = r.size > 0 ? String.format(java.util.Locale.US, "%.1f MB", r.size / 1048576.0) : "";
        info.addView(text("🔒  আপনার সব হিসাব নিরাপদ থাকবে" + (sz.isEmpty() ? "" : "   ·   " + sz), 12, 0xFF8A3B2B, false, Gravity.START));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = dp(14);
        body.addView(info, fp);

        TextView go = pill("⬇   Update now · আপডেট করুন", true);
        go.setOnClickListener(v -> { sheet.setCancelable(false); download(r); });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(56));
        gp.topMargin = dp(18);
        body.addView(go, gp);
        TextView later = text("Later · পরে", 14, 0xFF8C807A, true);
        later.setPadding(0, dp(14), 0, dp(4));
        later.setOnClickListener(v -> sheet.dismiss());
        body.addView(later, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showDownloadBody(DownloadManager dm, long id) {
        body.removeAllViews();
        android.widget.FrameLayout holder = new android.widget.FrameLayout(activity);
        ring = new RingView(activity);
        holder.addView(ring, new android.widget.FrameLayout.LayoutParams(dp(168), dp(168), Gravity.CENTER));
        LinearLayout mid = new LinearLayout(activity);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER);
        ringPct = text("0%", 36, 0xFF7A1424, true);
        ringSub = text("downloading", 12, 0xFF9A8E88, false);
        mid.addView(ringPct);
        mid.addView(ringSub);
        holder.addView(mid, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        body.addView(holder, new LinearLayout.LayoutParams(-1, dp(176)));

        dlStats = text("Starting…", 14, 0xFF3D3530, true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(12);
        body.addView(dlStats, sp);
        dlStatus = text("ডাউনলোড হচ্ছে… অ্যাপ ব্যবহার চালিয়ে যেতে পারেন", 12, 0xFF9A8E88, false);
        body.addView(dlStatus);

        LinearLayout row = new LinearLayout(activity);
        TextView hide = pill("Hide · লুকান", false);
        hide.setOnClickListener(v -> { sheet.dismiss(); toast("ডাউনলোড চলছে। শেষ হলে Install আসবে।"); });
        TextView cancel = text("Cancel", 14, 0xFFB3122E, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> {
            stopPolling();
            try { dm.remove(id); } catch (Exception ignored) { }
            onDestroy();
            toast("Update cancelled.");
        });
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, dp(50), 1f);
        row.addView(hide, hp);
        row.addView(cancel, new LinearLayout.LayoutParams(dp(110), dp(50)));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(18);
        body.addView(row, rp);
    }

    private static String cleanNotes(String raw) {
        StringBuilder b = new StringBuilder();
        if (raw != null) for (String line : raw.split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("**Full Changelog") || l.toLowerCase(java.util.Locale.US).startsWith("co-authored") || l.startsWith("Claude-Session")) continue;
            l = l.replaceFirst("^[-*•]\\s*", "");
            if (b.length() > 0) b.append('\n');
            b.append("•  ").append(l);
        }
        return b.length() == 0 ? "•  Improvements and fixes\n•  Faster and more reliable" : b.toString();
    }

    private TextView text(String s, int sp, int color, boolean bold) { return text(s, sp, color, bold, Gravity.CENTER); }

    private TextView text(String s, int sp, int color, boolean bold, int gravity) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(gravity);
        if (bold) t.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        return t;
    }

    private TextView chip(String s, boolean hot) {
        TextView c = text("v" + s, 13, hot ? 0xFF7A1424 : 0xFFFFFFFF, true);
        c.setPadding(dp(12), dp(5), dp(12), dp(5));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(20));
        if (hot) g.setColor(0xFFFFD278); else { g.setColor(0x33FFFFFF); g.setStroke(dp(1), 0x66FFFFFF); }
        c.setBackground(g);
        return c;
    }

    private TextView pill(String s, boolean primary) {
        TextView b = text(s, 16, primary ? 0xFFFFFFFF : 0xFF7A1424, true);
        b.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g;
        if (primary) {
            g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{ORANGE, RED, MAROON});
            b.setElevation(dp(6));
        } else {
            g = new android.graphics.drawable.GradientDrawable();
            g.setColor(0xFFFFFFFF);
            g.setStroke(dp(2), 0xFFF2B9A8);
        }
        g.setCornerRadius(dp(28));
        b.setBackground(g);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Circular progress with an orange-to-red sweep; spins while the size is not known yet. */
    static final class RingView extends android.view.View {
        private final android.graphics.Paint track = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint arc = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private float shown, target;     // 0..1
        private boolean spin = true;
        private float spinAt;

        RingView(Context c) {
            super(c);
            float w = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12, c.getResources().getDisplayMetrics());
            track.setStyle(android.graphics.Paint.Style.STROKE); track.setStrokeWidth(w); track.setColor(0xFFF8E2D9);
            arc.setStyle(android.graphics.Paint.Style.STROKE); arc.setStrokeWidth(w); arc.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        void set(float f) { spin = false; target = Math.max(0, Math.min(1, f)); invalidate(); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float pad = arc.getStrokeWidth() / 2 + 2;
            box.set(pad, pad, w - pad, h - pad);
            arc.setShader(new android.graphics.SweepGradient(w / 2f, h / 2f,
                    new int[]{ORANGE, RED, MAROON, ORANGE}, new float[]{0f, 0.45f, 0.8f, 1f}));
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            c.drawArc(box, 0, 360, false, track);
            c.save();
            c.rotate(-90, getWidth() / 2f, getHeight() / 2f);
            if (spin) {
                spinAt = (spinAt + 6) % 360;
                c.drawArc(box, spinAt, 90, false, arc);
                postInvalidateOnAnimation();
            } else {
                shown += (target - shown) * 0.18f;
                if (Math.abs(target - shown) > 0.002f) postInvalidateOnAnimation(); else shown = target;
                c.drawArc(box, 0, Math.max(1f, 360f * shown), false, arc);
            }
            c.restore();
        }
    }

    private void download(Release r) {
        File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) { openInBrowser(r.url); return; }
        File apk = new File(dir, APK_NAME);
        //noinspection ResultOfMethodCallIgnored
        apk.delete();
        try {
            DownloadManager dm = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request q = new DownloadManager.Request(Uri.parse(r.url))
                    .setTitle("Hisab Khata " + r.name)
                    .setDescription("Downloading update")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationUri(Uri.fromFile(apk));
            onDestroy();
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                    if (id != downloadId) return;
                    finishDownload(dm, id, apk, r);
                }
            };
            ContextCompat.registerReceiver(activity, receiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED);
            downloadId = dm.enqueue(q);
            finished = false;
            showProgress(dm, downloadId, apk, r);
        } catch (Exception e) {
            openInBrowser(r.url);
        }
    }

    /* ----- live download window: bar, percent and MB; keeps going if hidden (notification) ----- */
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, activity.getResources().getDisplayMetrics());
    }

    private void showProgress(DownloadManager dm, long id, File apk, Release r) {
        if (sheet == null) { buildSheet(r); }
        showDownloadBody(dm, id);
        sheet.setCancelable(false);
        if (!sheet.isShowing()) try { sheet.show(); } catch (Exception ignored) { }
        lastBytes = -1; speed = 0;
        poller = new Runnable() {
            @Override
            public void run() {
                if (finished || activity.isFinishing()) return;
                long done = 0, total = -1;
                int status = 0;
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                    if (c != null && c.moveToFirst()) {
                        int a = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int b = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        int s2 = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                        if (a >= 0) done = c.getLong(a);
                        if (b >= 0) total = c.getLong(b);
                        if (s2 >= 0) status = c.getInt(s2);
                    }
                } catch (Exception ignored) { }
                if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
                    finishDownload(dm, id, apk, r);
                    return;
                }
                if (ring != null) {
                    long now = System.currentTimeMillis();
                    if (lastBytes >= 0 && now > lastAt) {
                        double inst = (done - lastBytes) * 1000.0 / (now - lastAt);
                        speed = speed <= 0 ? inst : speed * 0.75 + inst * 0.25;
                    }
                    lastBytes = done; lastAt = now;
                    if (total > 0) {
                        int pct = (int) Math.min(100, done * 100 / total);
                        ring.set(done / (float) total);
                        ringPct.setText(pct + "%");
                        String st = String.format(java.util.Locale.US, "%.1f / %.1f MB", done / 1048576.0, total / 1048576.0);
                        if (speed > 1024) {
                            st += String.format(java.util.Locale.US, "  ·  %.1f MB/s", speed / 1048576.0);
                            long left = (long) ((total - done) / speed);
                            st += "  ·  " + (left >= 60 ? (left / 60) + " min left" : Math.max(1, left) + " s left");
                        }
                        dlStats.setText(st);
                    }
                    if (status == DownloadManager.STATUS_PAUSED) dlStatus.setText("ইন্টারনেটের অপেক্ষায়… · Waiting for the internet");
                    else dlStatus.setText("ডাউনলোড হচ্ছে… অ্যাপ ব্যবহার চালিয়ে যেতে পারেন");
                }
                main.postDelayed(this, 400);
            }
        };
        main.post(poller);
    }

    private void stopPolling() {
        if (poller != null) main.removeCallbacks(poller);
        poller = null;
        try { if (sheet != null && sheet.isShowing()) sheet.dismiss(); } catch (Exception ignored) { }
        sheet = null;
        ring = null;
    }

    private void finishDownload(DownloadManager dm, long id, File apk, Release r) {
        if (finished) return;
        finished = true;
        final boolean ok = succeeded(dm, id) && apk.exists() && apk.length() > 0;
        onDestroy();
        if (ok && ring != null && sheet != null && sheet.isShowing()) {
            ring.set(1f);
            ringPct.setText("✓");
            ringSub.setText("ready");
            dlStats.setText("ডাউনলোড শেষ · Ready to install");
            dlStatus.setText("Install চাপুন · Tap Install");
            main.postDelayed(() -> { stopPolling(); install(apk); }, 900);
            return;
        }
        stopPolling();
        if (ok) install(apk);
        else { toast("Update download failed. Opening the download page."); openInBrowser(r.url); }
    }

    private static boolean succeeded(DownloadManager dm, long id) {
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
            if (c == null || !c.moveToFirst()) return false;
            int col = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
            return col >= 0 && c.getInt(col) == DownloadManager.STATUS_SUCCESSFUL;
        }
    }

    private void install(File apk) {
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            toast("Allow \"Install unknown apps\" for Hisab Khata, then go back.");
            try {
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName())));
            } catch (Exception e) {
                pendingApk = null;
                toast("Open Settings and allow installing apps from Hisab Khata.");
            }
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".files", apk);
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Exception e) {
            toast("Could not open the installer.");
        }
    }

    private void openInBrowser(String url) {
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { }
    }

    private void toast(String m) { Toast.makeText(activity, m, Toast.LENGTH_LONG).show(); }
}
