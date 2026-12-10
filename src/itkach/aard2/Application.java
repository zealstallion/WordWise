package itkach.aard2;

import android.app.Activity;
import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.DataSetObserver;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Window;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;


import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import itkach.aard2.article.ArticleCollectionActivity;
import itkach.aard2.dictionaries.DictionaryFolderManager;
import itkach.aard2.dictionary.DictionaryEntry;
import itkach.aard2.lookup.LookupListener;
import itkach.aard2.prefs.AppPrefs;
import itkach.aard2.utils.RecentShortcuts;
import itkach.aard2.sync.SyncScheduler;
import itkach.aard2.utils.ThreadUtils;

public class Application extends android.app.Application {
    private static final String TAG = Application.class.getSimpleName();
    private static Application instance;

    public static Application get() {
        return instance;
    }

    private SlobHelper slobHelper;

    @Override
    public void onCreate() {
        instance = this;
        super.onCreate();
        SyncScheduler.onAppOpened(this);
        registerActivityLifecycleCallbacks(new ArticleCollectionActivityController());
        try {
            Method setWebContentsDebuggingEnabledMethod = WebView.class.getMethod(
                    "setWebContentsDebuggingEnabled", boolean.class);
            setWebContentsDebuggingEnabledMethod.invoke(null, true);
        } catch (NoSuchMethodException e1) {
            Log.d(TAG, "setWebContentsDebuggingEnabledMethod method not found");
        } catch (InvocationTargetException | IllegalAccessException e) {
            e.printStackTrace();
        }
        slobHelper = SlobHelper.getInstance();

        slobHelper.dictionaries.registerDataSetObserver(new DataSetObserver() {
            @Override
            synchronized public void onChanged() {
                slobHelper.lastLookupResult.setResult(Collections.emptyIterator());
                slobHelper.updateSlobs();
                ThreadUtils.postOnMainThread(() -> {
                    slobHelper.bookmarks.notifyDataSetChanged();
                    slobHelper.history.notifyDataSetChanged();
                    lookupAsync(AppPrefs.getLastQuery());
                });
            }
        });

        slobHelper.history.registerDataSetObserver(new DataSetObserver() {
            @Override
            public void onChanged() {
                RecentShortcuts.refreshAsync(Application.this);
            }
        });

        ThreadUtils.postOnBackgroundThread(() -> {
            slobHelper.init();
            // After init, scan auto-load folder if configured
            String folderUri = AppPrefs.getAutoLoadDictFolderUri();
            if (!folderUri.isEmpty()) {
                DictionaryFolderManager.getInstance(this).scanAndSync(null);
            }
            // Picks up dictionaries downloaded in the app whose install was interrupted
            DictionaryFolderManager.getInstance(this).syncAppDownloads(null);
        });
    }

    private void setLookupResult(@NonNull String query, Iterator<DictionaryEntry> data) {
        slobHelper.lastLookupResult.setResult(data);
        AppPrefs.setLastQuery(query);
    }

    private Future<?> currentLookupTask;
    private String currentLookupQuery;
    private final AtomicLong lookupGeneration = new AtomicLong();

    public void lookupAsync(@NonNull String query) {
        lookupAsyncInternal(query, query, null, false);
    }

    /**
     * Publishes the original text in the search field while searching a normalized/stemmed
     * key. Used by external text-selection lookups so the main lookup tab shows the same
     * results as the article that was opened.
     */
    public void lookupAsync(@NonNull String query, @NonNull String searchKey,
                            @Nullable String preferredDictId) {
        lookupAsyncInternal(query, searchKey, preferredDictId, true);
    }

    private synchronized void lookupAsyncInternal(@NonNull String query,
                                                   @NonNull String searchKey,
                                                   @Nullable String preferredDictId,
                                                   boolean activeOnly) {
        long generation = lookupGeneration.incrementAndGet();
        if (currentLookupTask != null) {
            currentLookupTask.cancel(true);
            String canceledQuery = currentLookupQuery;
            if (canceledQuery != null) {
                notifyLookupCanceled(canceledQuery);
            }
            currentLookupTask = null;
        }
        currentLookupQuery = query;
        notifyLookupStarted(query);
        if (query.isEmpty()) {
            setLookupResult("", Collections.emptyIterator());
            currentLookupQuery = null;
            notifyLookupFinished(query);
            return;
        }

        currentLookupTask = ThreadUtils.postOnBackgroundThread(() -> {
            Iterator<DictionaryEntry> result = activeOnly
                    ? SlobHelper.getInstance().find(searchKey, preferredDictId, true)
                    : SlobHelper.getInstance().find(searchKey, preferredDictId);
            if (Thread.currentThread().isInterrupted() || generation != lookupGeneration.get()) {
                return;
            }
            ThreadUtils.postOnMainThread(() -> {
                // A cancelled lookup can finish after a newer one has started. Never let its
                // queued result overwrite the current query's result list.
                if (generation != lookupGeneration.get()) {
                    return;
                }
                setLookupResult(query, result);
                currentLookupTask = null;
                currentLookupQuery = null;
                notifyLookupFinished(query);
            });
        });
    }

    private void notifyLookupStarted(String query) {
        ThreadUtils.postOnMainThread(() -> {
            for (LookupListener l : lookupListeners) {
                l.onLookupStarted(query);
            }
        });

    }

    private void notifyLookupFinished(String query) {
        ThreadUtils.postOnMainThread(() -> {
            for (LookupListener l : lookupListeners) {
                l.onLookupFinished(query);
            }
        });
    }

    private void notifyLookupCanceled(String query) {
        ThreadUtils.postOnMainThread(() -> {
            for (LookupListener l : lookupListeners) {
                l.onLookupCanceled(query);
            }
        });
    }

    private final List<LookupListener> lookupListeners = new ArrayList<>();

    public void addLookupListener(LookupListener listener) {
        lookupListeners.add(listener);
    }

    public void removeLookupListener(LookupListener listener) {
        lookupListeners.remove(listener);
    }

    public static class ArticleCollectionActivityController implements ActivityLifecycleCallbacks {
        List<ArticleCollectionActivity> activeActivities = new ArrayList<>();
        private int startedActivityCount = 0;

        @Override
        public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
            if (activity instanceof ArticleCollectionActivity) {
                activeActivities.add((ArticleCollectionActivity) activity);
                Log.d(TAG, "Activity added, stack size " + activeActivities.size());
                if (activeActivities.size() > 7) {
                    Log.d(TAG, "Max stack size exceeded, finishing oldest activity");
                    activeActivities.get(0).finish();
                }
            }
            Window window = activity.getWindow();
            WindowCompat.setDecorFitsSystemWindows(window, false);
        }

        @Override
        public void onActivityStarted(@NonNull Activity activity) {
            if (startedActivityCount++ == 0) SyncScheduler.onForeground(Application.get());
        }

        @Override
        public void onActivityResumed(@NonNull Activity activity) {
        }

        @Override
        public void onActivityPaused(@NonNull Activity activity) {
        }

        @Override
        public void onActivityStopped(@NonNull Activity activity) {
            startedActivityCount = Math.max(0, startedActivityCount - 1);
            if (startedActivityCount == 0) SyncScheduler.onBackground(Application.get());
        }

        @Override
        public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
        }

        @Override
        public void onActivityDestroyed(@NonNull Activity activity) {
            if (activity instanceof ArticleCollectionActivity) {
                activeActivities.remove(activity);
            }
        }
    }
}
