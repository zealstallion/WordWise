package itkach.aard2.lookup;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;

import itkach.aard2.Application;
import itkach.aard2.BaseListFragment;
import itkach.aard2.MainActivity;
import itkach.aard2.R;
import itkach.aard2.SlobHelper;
import itkach.aard2.article.ArticleCollectionActivity;
import itkach.aard2.dictionary.DictionaryEntry;
import itkach.aard2.prefs.AppPrefs;
import itkach.aard2.utils.ClipboardUtils;

public class LookupFragment extends BaseListFragment implements LookupListener, SearchView.OnQueryTextListener {
    private final static String TAG = LookupFragment.class.getSimpleName();
    private final Handler lookupHandler = new Handler(Looper.getMainLooper());
    @Nullable private Runnable scheduledLookup;
    private SearchView searchView;
    @Nullable private Toolbar lookupToolbar;
    private LookupResultAdapter listAdapter;
    private LookupViewModel viewModel;

    @Override protected int getEmptyIcon() { return R.drawable.ic_search; }
    @Override protected CharSequence getEmptyText() { return ""; }

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        viewModel = new ViewModelProvider(this).get(LookupViewModel.class);
        ((Application) requireActivity().getApplication()).addLookupListener(this);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setBusy(false);
        listAdapter = new LookupResultAdapter(SlobHelper.getInstance().lastLookupResult);
        recyclerView.setAdapter(listAdapter);
    }

    @Override public void onResume() {
        super.onResume();
        FragmentActivity activity = requireActivity();
        if (activity instanceof MainActivity) {
            ((MainActivity) activity).requireActionBar().setTitle(null);
            ((MainActivity) activity).requireActionBar().setSubtitle(null);
            if (AppPrefs.disableRandomLookup()) {
                ((MainActivity) activity).hideFab();
            } else {
                ((MainActivity) activity).displayFab(R.drawable.ic_auto_awesome, R.string.action_open_random_article, v -> {
                    DictionaryEntry entry = SlobHelper.getInstance().findRandom();
                    if (entry == null) {
                        Toast.makeText(activity, R.string.article_collection_nothing_found, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Intent intent = new Intent(activity, ArticleCollectionActivity.class);
                    intent.setData(SlobHelper.getInstance().getHttpUri(entry));
                    startActivity(intent);
                });
            }
        }

        // The article Activity can complete an external text-selection lookup while this
        // screen is paused. Rebind the field and result snapshot on return without
        // triggering another lookup or disturbing a query the user is actively editing.
        if (searchView != null && !searchView.hasFocus()) {
            String completedQuery = AppPrefs.getLastQuery();
            if (!completedQuery.isEmpty()) {
                searchView.setQuery(completedQuery, false);
            }
        }
        if (listAdapter != null) {
            listAdapter.refresh();
            setBusy(false);
        }
    }

    @Override public void onPause() {
        FragmentActivity activity = requireActivity();
        if (activity instanceof MainActivity) ((MainActivity) activity).hideFab();
        super.onPause();
    }

    @Override public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        inflater.inflate(R.menu.lookup, menu);
        MenuItem lookupMenu = menu.findItem(R.id.action_lookup);
        View filterActionView = lookupMenu.getActionView();
        searchView = filterActionView.findViewById(R.id.search);
        // Place the lookup field as a true centered Toolbar child. An action-view item
        // lives in the end-aligned ActionMenuView and can never be geometrically centered.
        ViewGroup oldParent = (ViewGroup) searchView.getParent();
        if (oldParent != null) oldParent.removeView(searchView);
        lookupToolbar = ((MainActivity) requireActivity()).requireActionBar();
        lookupMenu.setVisible(false);
        Toolbar.LayoutParams centeredParams = new Toolbar.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lookupToolbar.addView(searchView, centeredParams);
        searchView.setQueryHint(lookupMenu.getTitle());
        searchView.setIconified(false);
        searchView.setMaxWidth(Integer.MAX_VALUE);
        // Keep the rounded search field itself, but remove AppCompat's default
        // underline/plate so it does not peek out beneath the pill on any theme.
        searchView.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        View searchPlate = searchView.findViewById(androidx.appcompat.R.id.search_plate);
        if (searchPlate != null) {
            searchPlate.setBackgroundResource(R.drawable.bg_search_pill);
        }
        View submitArea = searchView.findViewById(androidx.appcompat.R.id.submit_area);
        if (submitArea != null) {
            submitArea.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        }
        searchView.setOnQueryTextListener(this);
        searchView.setOnCloseListener(() -> true);
        searchView.setSubmitButtonEnabled(false);
        if (!AppPrefs.showKeyboarOnLookup()) searchView.clearFocus();
    }

    @Override public void onPrepareOptionsMenu(@NonNull Menu menu) {
        super.onPrepareOptionsMenu(menu);
        FragmentActivity activity = requireActivity();
        boolean focusRequested = activity instanceof MainActivity && ((MainActivity) activity).consumeLookupFocusRequest();
        String requestedQuery = activity instanceof MainActivity ? ((MainActivity) activity).consumeLookupQuery() : null;
        if (requestedQuery != null) {
            searchView.setQuery(requestedQuery, false);
            ((Application) activity.getApplication()).lookupAsync(requestedQuery);
            focusSearch();
            return;
        }
        if (AppPrefs.autoPasteInLookup()) {
            CharSequence clipboard = ClipboardUtils.take(requireContext());
            if (clipboard != null && viewModel != null) {
                searchView.setQuery(clipboard.toString(), false);
                viewModel.lookup(clipboard.toString());
                if (focusRequested) focusSearch();
                return;
            }
        }
        if (focusRequested) {
            searchView.setQuery("", false);
            focusSearch();
            return;
        }
        searchView.setQuery(AppPrefs.getLastQuery(), false);
    }

    private void focusSearch() {
        searchView.requestFocus();
        searchView.post(() -> {
            View focused = searchView.findFocus();
            Context context = getContext();
            if (focused == null || context == null) return;
            InputMethodManager inputMethodManager = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (inputMethodManager != null) inputMethodManager.showSoftInput(focused, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (searchView != null) outState.putString("lookupQuery", searchView.getQuery().toString());
    }

    private void setBusy(boolean busy) {
        if (!busy) {
            TextView emptyText = emptyView.findViewById(R.id.empty_text);
            emptyText.setText(AppPrefs.getLastQuery().isEmpty() ? "" : getString(R.string.lookup_nothing_found));
        }
    }

    @Override public void onDestroy() {
        listAdapter = null;
        ((Application) requireActivity().getApplication()).removeLookupListener(this);
        super.onDestroy();
    }

    @Override public void onLookupStarted(String query) {
        if (isCurrentQuery(query)) setBusy(true);
    }

    @Override public void onLookupFinished(String query) {
        if (isCurrentQuery(query)) {
            if (listAdapter != null) listAdapter.refresh();
            setBusy(false);
        } else if (searchView != null && !searchView.hasFocus() && query.equals(AppPrefs.getLastQuery())) {
            searchView.setQuery(query, false);
            if (listAdapter != null) listAdapter.refresh();
            setBusy(false);
        }
    }

    @Override public void onLookupCanceled(String query) {
        if (isCurrentQuery(query)) setBusy(false);
    }

    private boolean isCurrentQuery(String query) {
        return searchView != null && query.equals(searchView.getQuery().toString());
    }

    @Override public boolean onQueryTextSubmit(String query) { return false; }

    @Override public boolean onQueryTextChange(String newText) {
        final String query = newText == null ? "" : newText;
        if (scheduledLookup != null) {
            lookupHandler.removeCallbacks(scheduledLookup);
            scheduledLookup = null;
        }
        if (!AppPrefs.getLastQuery().equals(query)) {
            scheduledLookup = () -> {
                scheduledLookup = null;
                if (!isAdded() || getView() == null || viewModel == null) return;
                viewModel.lookup(query);
            };
            lookupHandler.postDelayed(scheduledLookup, 350);
        }
        return true;
    }

    @Override public void onDestroyView() {
        if (scheduledLookup != null) {
            lookupHandler.removeCallbacks(scheduledLookup);
            scheduledLookup = null;
        }
        if (searchView != null && lookupToolbar != null && searchView.getParent() == lookupToolbar) {
            lookupToolbar.removeView(searchView);
        }
        lookupToolbar = null;
        searchView = null;
        super.onDestroyView();
    }
}
