package itkach.aard2.sync;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Checks the local Syncthing-shared folder only while the app is visible.
 * Syncthing itself transfers file changes between devices; WordWise merges
 * bookmarks and history from the local shared file.
 */
public final class SyncScheduler {
    private static final String PREFS = "wordwise_sync";
    private static final String URI_KEY = "sync_folder_uri";
    private static final String DAILY_WORK = "wordwise_daily_sync";
    private static final String NOW_WORK = "wordwise_sync_now";
    private static final long FOREGROUND_INTERVAL_MS = TimeUnit.SECONDS.toMillis(20);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean foreground;
    private static final Runnable FOREGROUND_SYNC = new Runnable() {
        @Override public void run() {
            if (!foreground) return;
            Context context = itkach.aard2.Application.get();
            if (context != null) syncNow(context);
            MAIN.postDelayed(this, FOREGROUND_INTERVAL_MS);
        }
    };

    private SyncScheduler() {}

    /** Retained for compatibility; background periodic syncing is intentionally disabled. */
    public static void schedule(@NonNull Context context) {
        WorkManager.getInstance(context.getApplicationContext())
                .cancelUniqueWork(DAILY_WORK);
    }

    /** Start polling while the app is visible. Safe to call repeatedly. */
    public static synchronized void onForeground(@NonNull Context context) {
        foreground = true;
        Context app = context.getApplicationContext();
        if (app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URI_KEY, null) == null) return;
        MAIN.removeCallbacks(FOREGROUND_SYNC);
        syncNow(app);
        MAIN.postDelayed(FOREGROUND_SYNC, FOREGROUND_INTERVAL_MS);
    }

    /** Stop scheduling sync immediately when the last activity leaves the foreground. */
    public static synchronized void onBackground(@NonNull Context context) {
        foreground = false;
        MAIN.removeCallbacks(FOREGROUND_SYNC);
        WorkManager manager = WorkManager.getInstance(context.getApplicationContext());
        manager.cancelUniqueWork(NOW_WORK);
        manager.cancelUniqueWork(DAILY_WORK);
    }

    public static void syncNow(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URI_KEY, null) == null) return;
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.KEEP, request);
    }

    /** No background catch-up: foreground lifecycle owns all sync scheduling. */
    public static void onAppOpened(@NonNull Context context) {
        schedule(context);
    }
}
