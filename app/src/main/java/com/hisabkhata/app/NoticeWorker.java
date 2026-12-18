package com.hisabkhata.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;

/**
 * Every 15 minutes (with internet) reads the newest message the admin sent to all users
 * (notices/all, readable without signing in) and, when the app has handed over the user's
 * Firebase sign-in, the newest message sent to this user (notices/u/<uid>: support replies,
 * Premium switched on). Each new message is shown once as a phone notification.
 */
public final class NoticeWorker extends Worker {
    static final String EXTRA_NOTICE = "hk_notice";
    private static final String DB = "https://hisab-khata-517317-default-rtdb.asia-southeast1.firebasedatabase.app";
    private static final String CHANNEL = "messages";
    private static final String WORK = "hk_notice_check";
    private static final int NOTIF_ID = 4102;

    public NoticeWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    static void schedule(Context c) {
        SharedPreferences sp = c.getSharedPreferences("hk_notice", Context.MODE_PRIVATE);
        if (sp.getLong("since", 0) == 0) sp.edit().putLong("since", System.currentTimeMillis()).apply();
        Constraints net = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(NoticeWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(net)
                .setInitialDelay(10, TimeUnit.MINUTES)
                .build();
        try {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req);
        } catch (Exception ignored) { }
    }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        SharedPreferences sp = c.getSharedPreferences("hk_notice", Context.MODE_PRIVATE);
        long since = sp.getLong("since", 0);
        try {
            String[] n = latest(get(DB + "/notices/all.json?orderBy=%22%24key%22&limitToLast=1"));
            if (n != null && !n[0].equals(sp.getString("last_id", ""))) {
                if (Long.parseLong(n[3]) >= since && notify(c, NOTIF_ID, n[1], n[2])) sp.edit().putString("last_id", n[0]).apply();
                else if (Long.parseLong(n[3]) < since) sp.edit().putString("last_id", n[0]).apply();
            }
        } catch (Exception ignored) { }
        String rt = sp.getString("rt", ""), uid = sp.getString("uid", ""), key = sp.getString("key", "");
        if (!rt.isEmpty() && !uid.isEmpty() && !key.isEmpty()) {
            try {
                String tok = idToken(sp, rt, key);
                if (tok != null) {
                    String[] n = latest(get(DB + "/notices/u/" + uid + ".json?orderBy=%22%24key%22&limitToLast=1&auth=" + URLEncoder.encode(tok, "UTF-8")));
                    if (n != null && !n[0].equals(sp.getString("last_uid_id", ""))) {
                        if (Long.parseLong(n[3]) >= since && notify(c, NOTIF_ID + 1, n[1], n[2])) sp.edit().putString("last_uid_id", n[0]).apply();
                        else if (Long.parseLong(n[3]) < since) sp.edit().putString("last_uid_id", n[0]).apply();
                    }
                }
            } catch (Exception ignored) { }
        }
        return Result.success();
    }

    /** Firebase refresh token → ID token (and keeps the new refresh token). */
    private static String idToken(SharedPreferences sp, String rt, String key) throws Exception {
        URL u = new URL("https://securetoken.googleapis.com/v1/token?key=" + URLEncoder.encode(key, "UTF-8"));
        HttpURLConnection h = (HttpURLConnection) u.openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        h.setRequestMethod("POST");
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        OutputStream os = h.getOutputStream();
        os.write(("grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8")).getBytes(StandardCharsets.UTF_8));
        os.close();
        if (h.getResponseCode() != 200) {
            if (h.getResponseCode() == 400) sp.edit().putString("rt", "").apply();   // signed out or token revoked
            return null;
        }
        JSONObject j = new JSONObject(read(h.getInputStream()));
        String nrt = j.optString("refresh_token", "");
        if (!nrt.isEmpty() && !nrt.equals(rt)) sp.edit().putString("rt", nrt).apply();
        String id = j.optString("id_token", "");
        return id.isEmpty() ? null : id;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        if (h.getResponseCode() != 200) return null;
        return read(h.getInputStream());
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0 && bo.size() < 200000) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    /** {id, title, body, at} of the newest message in a "limitToLast=1" reply, or null. */
    private static String[] latest(String s) throws Exception {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty() || s.equals("null")) return null;
        JSONObject all = new JSONObject(s);
        String[] r = null;
        Iterator<String> ks = all.keys();
        while (ks.hasNext()) {
            String k = ks.next();
            JSONObject o = all.optJSONObject(k);
            if (o == null) continue;
            r = new String[]{k, o.optString("title", ""), o.optString("body", ""), String.valueOf(o.optLong("at", 0))};
        }
        return r;
    }

    private static boolean notify(Context c, int id, String title, String body) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) return false;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Messages from Hisab Khata", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("News, support replies and Premium from the Hisab Khata team");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_NOTICE, true);
        PendingIntent pi = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setColor(ContextCompat.getColor(c, R.color.icon_bg))
                .setContentTitle(title.isEmpty() ? "Hisab Khata" : title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH);
        try {
            NotificationManagerCompat.from(c).notify(id, b.build());
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }
}
