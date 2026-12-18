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

import java.util.concurrent.TimeUnit;

/**
 * Checks GitHub Releases in the background (every few hours, only with internet) and shows a
 * notification when a newer Hisab Khata is out. Tapping it opens the app on the update dialog.
 * One notification per version.
 */
public final class UpdateWorker extends Worker {
    static final String EXTRA_UPDATE = "hk_update";
    private static final String CHANNEL = "updates";
    private static final String WORK = "hk_update_check";
    private static final int NOTIF_ID = 4101;

    public UpdateWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    static void schedule(Context c) {
        if (BuildConfig.UPDATE_REPO.isEmpty()) return;
        Constraints net = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(UpdateWorker.class, 4, TimeUnit.HOURS)
                .setConstraints(net)
                .setInitialDelay(30, TimeUnit.MINUTES)
                .build();
        try {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req);
        } catch (Exception ignored) { }
    }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        Updater.Release r = Updater.latest();
        if (r == null) return Result.success();               // try again next time
        if (r.versionCode <= BuildConfig.VERSION_CODE) return Result.success();
        SharedPreferences sp = c.getSharedPreferences("hk_update", Context.MODE_PRIVATE);
        if (sp.getInt("notified_vc", 0) >= r.versionCode) return Result.success();
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) return Result.success();

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Tells you when a new version of Hisab Khata is ready");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_UPDATE, true);
        PendingIntent pi = PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setColor(ContextCompat.getColor(c, R.color.icon_bg))
                .setContentTitle("Hisab Khata " + r.name + " is ready")
                .setContentText("নতুন আপডেট এসেছে। আপডেট করতে চাপুন। · Tap to update.")
                .setStyle(new NotificationCompat.BigTextStyle().bigText(
                        "নতুন আপডেট এসেছে। আপডেট করতে চাপুন।\nA new version of Hisab Khata is ready. Tap to update."))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(c).notify(NOTIF_ID, b.build());
            sp.edit().putInt("notified_vc", r.versionCode).apply();
        } catch (SecurityException ignored) { }
        return Result.success();
    }
}
