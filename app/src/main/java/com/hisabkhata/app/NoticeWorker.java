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
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;

/**
 * Every hour (with internet) reads the newest message the admin sent to all users
 * (Firebase Realtime Database notices/all, readable without signing in) and shows it as a
 * phone notification once. Messages to one user are shown inside the app only.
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
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(NoticeWorker.class, 1, TimeUnit.HOURS)
                .setConstraints(net)
                .setInitialDelay(15, TimeUnit.MINUTES)
                .build();
        try {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req);
        } catch (Exception ignored) { }
    }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        SharedPreferences sp = c.getSharedPreferences("hk_notice", Context.MODE_PRIVATE);
        String id = null, title = "", body = "";
        long at = 0;
        try {
            URL u = new URL(DB + "/notices/all.json?orderBy=%22%24key%22&limitToLast=1");
            HttpURLConnection h = (HttpURLConnection) u.openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(15000);
            if (h.getResponseCode() != 200) return Result.success();
            InputStream in = h.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && bo.size() < 200000) bo.write(buf, 0, n);
            in.close();
            String s = bo.toString("UTF-8").trim();
            if (s.isEmpty() || s.equals("null")) return Result.success();
            JSONObject all = new JSONObject(s);
            Iterator<String> ks = all.keys();
            while (ks.hasNext()) {
                String k = ks.next();
                JSONObject o = all.optJSONObject(k);
                if (o == null) continue;
                id = k;
                title = o.optString("title", "");
                body = o.optString("body", "");
                at = o.optLong("at", 0);
            }
        } catch (Exception e) {
            return Result.success();
        }
        if (id == null || id.equals(sp.getString("last_id", ""))) return Result.success();
        if (at < sp.getLong("since", 0)) { sp.edit().putString("last_id", id).apply(); return Result.success(); }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) return Result.success();

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Messages from Hisab Khata", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("News and notices from the Hisab Khata team");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_NOTICE, true);
        PendingIntent pi = PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setColor(ContextCompat.getColor(c, R.color.icon_bg))
                .setContentTitle(title.isEmpty() ? "Hisab Khata" : title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(c).notify(NOTIF_ID, b.build());
            sp.edit().putString("last_id", id).apply();
        } catch (SecurityException ignored) { }
        return Result.success();
    }
}
