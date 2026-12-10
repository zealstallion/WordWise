package itkach.aard2.sync;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/** Owns the daily background schedule and foreground catch-up. */
public final class SyncScheduler {
    private static final String PREFS = "wordwise_sync";
    private static final String URI_KEY = "sync_document_uri";
    private static final String DAILY_WORK = "wordwise_daily_sync";
    private static final String NOW_WORK = "wordwise_sync_now";
    private static final long DAY = TimeUnit.DAYS.toMillis(1);

    private SyncScheduler() {}

    public static void schedule(@NonNull Context context) {
        Context app = context.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getString(URI_KEY, null) == null) return;
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest daily = new PeriodicWorkRequest.Builder(SyncWorker.class, 24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build();
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                DAILY_WORK, ExistingPeriodicWorkPolicy.KEEP, daily);
    }

    public static void syncNow(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URI_KEY, null) == null) return;
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.KEEP, request);
    }

    /** Run a catch-up when the app is opened after a day without a successful sync. */
    public static void onAppOpened(@NonNull Context context) {
        Context app = context.getApplicationContext();
        schedule(app);
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getString(URI_KEY, null) == null) return;
        long last = prefs.getLong("last_sync_at", 0L);
        if (last == 0L || System.currentTimeMillis() - last >= DAY) syncNow(app);
    }
}
