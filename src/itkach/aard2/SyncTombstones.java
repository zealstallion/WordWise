package itkach.aard2;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
/** Persistent deletion markers shared by the Drive sync and descriptor lists. */
public final class SyncTombstones {
    private static final String PREFS = "wordwise_sync";
    private SyncTombstones() {}
    private static SharedPreferences prefs() {
        return Application.get().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    @NonNull public static synchronized Set<String> get(@NonNull String collection) {
        Set<String> value = prefs().getStringSet("deleted_" + collection, Collections.emptySet());
        return value == null ? new HashSet<>() : new HashSet<>(value);
    }
    public static synchronized void record(@NonNull String collection, @NonNull String id) {
        if (id.isEmpty()) return;
        Set<String> values = get(collection);
        if (values.add(id)) prefs().edit().putStringSet("deleted_" + collection, values).apply();
    }
    public static synchronized void replace(@NonNull String collection, @NonNull Set<String> values) {
        prefs().edit().putStringSet("deleted_" + collection, new HashSet<>(values)).apply();
    }
}