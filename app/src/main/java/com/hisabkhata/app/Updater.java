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
    private AlertDialog progressDialog;
    private ProgressBar progressBar;
    private TextView progressPct, progressInfo;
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
                if (APK_NAME.equals(a.optString("name"))) r.url = a.optString("browser_download_url");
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

    private void offer(Release r) {
        if (dialogShown) return;
        dialogShown = true;
        new AlertDialog.Builder(activity)
                .setTitle("নতুন আপডেট এসেছে · Update available")
                .setMessage("Hisab Khata " + r.name + " is ready (you have " + BuildConfig.VERSION_NAME + ").\n\n"
                        + "আপডেট করতে Update চাপুন, তারপর Install। আপনার সব হিসাব যেমন আছে তেমনই থাকবে।\n"
                        + "Tap Update, then Install. Your data stays as it is.")
                .setPositiveButton("Update", (d, w) -> download(r))
                .setNegativeButton("Later", null)   // asked again at the next check (6 hours)
                .setOnDismissListener(d -> dialogShown = false)
                .show();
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
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), dp(4));
        progressInfo = new TextView(activity);
        progressInfo.setText("Starting… · শুরু হচ্ছে…");
        progressInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setIndeterminate(true);
        progressBar.setPadding(0, dp(12), 0, dp(4));
        progressPct = new TextView(activity);
        progressPct.setGravity(Gravity.END);
        progressPct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        progressPct.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        progressPct.setTextColor(0xFFB3122E);
        progressPct.setText("0%");
        box.addView(progressInfo);
        box.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        box.addView(progressPct);
        progressDialog = new AlertDialog.Builder(activity)
                .setTitle("আপডেট ডাউনলোড হচ্ছে · Downloading " + r.name)
                .setView(box)
                .setCancelable(false)
                .setPositiveButton("Hide", (d, w) -> toast("The download continues. It installs when finished."))
                .setNegativeButton("Cancel", (d, w) -> {
                    stopPolling();
                    try { dm.remove(id); } catch (Exception ignored) { }
                    onDestroy();
                    toast("Update cancelled.");
                })
                .show();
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
                if (progressBar != null) {
                    if (total > 0) {
                        int pct = (int) Math.min(100, done * 100 / total);
                        progressBar.setIndeterminate(false);
                        progressBar.setProgress(pct);
                        progressPct.setText(pct + "%");
                        progressInfo.setText(String.format(java.util.Locale.US, "%.1f MB of %.1f MB", done / 1048576.0, total / 1048576.0)
                                + (status == DownloadManager.STATUS_PAUSED ? " · waiting for the internet…" : ""));
                    } else if (status == DownloadManager.STATUS_PAUSED) {
                        progressInfo.setText("Waiting for the internet… · ইন্টারনেটের অপেক্ষায়…");
                    }
                }
                main.postDelayed(this, 400);
            }
        };
        main.post(poller);
    }

    private void stopPolling() {
        if (poller != null) main.removeCallbacks(poller);
        poller = null;
        try { if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss(); } catch (Exception ignored) { }
        progressDialog = null;
        progressBar = null;
    }

    private void finishDownload(DownloadManager dm, long id, File apk, Release r) {
        if (finished) return;
        finished = true;
        if (progressBar != null) { progressBar.setIndeterminate(false); progressBar.setProgress(100); progressPct.setText("100%"); }
        stopPolling();
        onDestroy();
        if (succeeded(dm, id) && apk.exists() && apk.length() > 0) install(apk);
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
