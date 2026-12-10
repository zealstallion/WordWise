package itkach.aard2.sync;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import itkach.aard2.SlobHelper;
import itkach.aard2.descriptor.BlobDescriptor;
import itkach.aard2.descriptor.BlobDescriptorBackup;
import itkach.aard2.utils.Utils;

/** Daily SAF sync. Every pass merges before writing and verifies the provider's saved copy. */
public final class SyncWorker extends Worker {
    private static final String TAG = "WordWiseSync";
    private static final String PREFS = "wordwise_sync";
    private static final String URI_KEY = "sync_document_uri";
    private static final int MAX_CHARS = 8 * 1024 * 1024;
    private static final Object PROCESS_LOCK = new Object();

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull @Override public Result doWork() {
        synchronized (PROCESS_LOCK) {
            Context context = getApplicationContext();
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String value = prefs.getString(URI_KEY, null);
            if (value == null) return Result.success();
            Uri uri = Uri.parse(value);
            SlobHelper helper = SlobHelper.getInstance();
            if (!helper.awaitInitialized(30000)) return Result.retry();

            try {
                for (int attempt = 0; attempt < 3; attempt++) {
                    BlobDescriptorBackup.Content remote = readRemote(context, uri, helper);
                    BlobDescriptorBackup.Content merged = onMain(() -> {
                        helper.applySyncContent(remote);
                        return helper.snapshotForSync();
                    });
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    helper.writeBackup(bytes, merged);
                    try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IOException("Provider did not open the sync file for writing");
                        out.write(bytes.toByteArray());
                        out.flush();
                    }

                    BlobDescriptorBackup.Content saved = readRemote(context, uri, helper);
                    if (fingerprint(merged).equals(fingerprint(saved))) {
                        prefs.edit().putLong("last_sync_at", System.currentTimeMillis())
                                .remove("last_sync_error").apply();
                        return Result.success();
                    }
                    // A different device may have written during our upload. Merge its version
                    // on the next pass rather than declaring success or discarding its changes.
                    Log.w(TAG, "Remote changed during sync; merging and retrying (pass " + (attempt + 1) + ")");
                }
                prefs.edit().putString("last_sync_error", "conflict").apply();
                return Result.retry();
            } catch (SecurityException | IOException | RuntimeException e) {
                Log.w(TAG, "Sync attempt failed", e);
                prefs.edit().putString("last_sync_error", e.getClass().getSimpleName()).apply();
                return Result.retry();
            }
        }
    }

    private static BlobDescriptorBackup.Content readRemote(Context context, Uri uri, SlobHelper helper)
            throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Provider did not open the sync file");
            String json = Utils.readStream(in, MAX_CHARS);
            if (json.trim().isEmpty()) {
                return new BlobDescriptorBackup.Content(new ArrayList<>(), new ArrayList<>(),
                        new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            }
            return helper.readBackup(new ByteArrayInputStream(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
    }

    private interface MainTask<T> { T run() throws Exception; }

    private static <T> T onMain(MainTask<T> task) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) return task.run();
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            try { value.set(task.run()); }
            catch (Exception e) { error.set(e); }
            finally { latch.countDown(); }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) throw new IOException("Timed out waiting for app data");
        if (error.get() != null) throw error.get();
        return value.get();
    }

    private static String fingerprint(BlobDescriptorBackup.Content content) {
        List<String> values = new ArrayList<>();
        addDescriptors(values, "b", content.bookmarks);
        addDescriptors(values, "h", content.history);
        for (String folder : content.folders) values.add("f:" + folder);
        for (String id : content.deletedBookmarks) values.add("db:" + id);
        for (String id : content.deletedHistory) values.add("dh:" + id);
        Collections.sort(values);
        return values.toString();
    }

    private static void addDescriptors(List<String> values, String type, List<BlobDescriptor> items) {
        for (BlobDescriptor item : items) {
            if (item == null) continue;
            Set<String> folders = new TreeSet<>(item.folders == null
                    ? Collections.emptyList() : item.folders);
            values.add(type + ":" + item.id + ":" + item.slobUri + ":" + item.key + ":"
                    + item.fragment + ":" + item.note + ":" + item.lastAccess + ":" + folders);
        }
    }
}
