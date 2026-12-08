package az.tabletennis;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.Serializable;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

abstract class SavedScreen<T extends Serializable> extends Activity {
    protected RankingsApplication application;
    protected LinearLayout content;
    protected LinearLayout root;
    protected SavedData<T> saved;
    private SavedDataStore<T> store;
    private TextView status;
    private TextView updated;
    private TextView detailHeadingView;
    private Button refresh;
    private MainScreenChrome chrome;
    private ScrollView scroll;
    private android.widget.ProgressBar progress;
    private Button retry;
    private Bundle scrollPositions = new Bundle();
    private String selectionKey;
    private boolean loading;
    private boolean restoringScroll;
    private int selectionVersion;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Presentation.systemBars(this);
        application = (RankingsApplication) getApplication();
        Bundle positions = state == null ? null : state.getBundle("scrollPositions");
        if (positions != null) scrollPositions = new Bundle(positions);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(16));
        root.setBackgroundColor(getColor(R.color.background));
        MainScreenChrome.Destination destination = mainDestination();
        if (destination != null) {
            chrome = new MainScreenChrome(this, destination, this::refreshFromAction);
            refresh = chrome.refresh;
            updated = chrome.updated;
            root.setPadding(0, 0, 0, dp(16));
            if (state == null && application.resultsScrollPositions != null)
                scrollPositions = new Bundle(application.resultsScrollPositions);
        } else {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                view.setPadding(dp(16) + insets.getSystemWindowInsetLeft(), dp(16) + insets.getSystemWindowInsetTop(),
                        dp(16) + insets.getSystemWindowInsetRight(), dp(16) + insets.getSystemWindowInsetBottom());
                return insets;
            });
            if (detailTitle() != 0) {
                LinearLayout bar = new LinearLayout(this);
                bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
                Button back = button("‹", this::onDetailBack);
                back.setContentDescription(getString(R.string.back));
                back.setTextSize(28);
                back.setPadding(0, 0, 0, 0);
                bar.addView(back, new LinearLayout.LayoutParams(dp(48), -2));
                detailHeadingView = label(detailHeading(), 22);
                if (android.os.Build.VERSION.SDK_INT >= 28) detailHeadingView.setAccessibilityHeading(true);
                bar.addView(detailHeadingView, new LinearLayout.LayoutParams(0, -2, 1));
                addDetailActions(bar);
                refresh = button("↻", this::refreshFromAction);
                refresh.setContentDescription(getString(R.string.refresh));
                refresh.setTextSize(24);
                refresh.setPadding(0, 0, 0, 0);
                bar.addView(refresh, new LinearLayout.LayoutParams(dp(48), -2));
                root.addView(bar);
            } else {
                root.addView(button(getString(R.string.back), () -> finish()));
                refresh = button(getString(R.string.refresh), this::refreshFromAction);
                root.addView(refresh);
            }
            refresh.setId(R.id.refresh);
            updated = label("", 13);
            updated.setId(R.id.updated);
            updated.setTextColor(getColor(R.color.secondary));
            root.addView(updated);
        }
        progress = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setContentDescription(getString(R.string.data_loading));
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(4)));
        status = label("", 14);
        status.setId(R.id.status);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);
        retry = button(getString(R.string.retry), this::refreshFromAction);
        retry.setId(R.id.retry);
        retry.setVisibility(View.GONE);
        root.addView(retry);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        if (chrome != null) {
            if (usesScrollView()) {
                scroll = createScrollView();
                root.addView(content);
                scroll.addView(root);
                chrome.body.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
            } else {
                root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
                chrome.body.addView(root, new LinearLayout.LayoutParams(-1, -1));
            }
            if (state != null && state.getBoolean("drawer")) chrome.openDrawer();
        } else {
            scroll = createScrollView();
            scroll.addView(content);
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            setContentView(root);
        }
    }

    private ScrollView createScrollView() {
        ScrollView view = new ScrollView(this);
        view.setId(R.id.main_scroll);
        return view;
    }

    protected final void select(String key, Class<T> type) {
        select(key, type, null);
    }

    protected final void select(String key, Class<T> type, String fallbackKey) {
        rememberScroll();
        selectionKey = key;
        selectionVersion++;
        loading = false;
        refresh.setEnabled(application.isOnline());
        store = new SavedDataStore<>(this, key, type);
        saved = store.read();
        if (saved == null && fallbackKey != null) saved = new SavedDataStore<>(this, fallbackKey, type).read();
        showSaved();
    }

    @Override protected void onResume() {
        super.onResume();
        if (chrome != null) chrome.observeTournamentDots();
        if (store == null) return;
        showSaved();
        if (needsRefresh()) refresh(false);
    }

    protected final void openSelection(String key, Class<T> type) {
        select(key, type);
        if (needsRefresh()) refresh(false);
    }

    protected boolean needsRefresh() {
        return saved == null || SavedData.needsRefresh(dataUpdatedAt(), application.clock().millis());
    }

    protected final void reloadSaved() {
        if (loading) return;
        SavedData<T> latest = store.read();
        if (latest != null && (saved == null || latest.updatedAt != saved.updatedAt)) saved = latest;
    }

    protected void refreshFromAction() { refresh(false); }

    protected final void refresh(boolean more) {
        if (loading) return;
        if (!application.isOnline()) {
            rememberScroll();
            showSaved();
            return;
        }
        loading = true;
        refresh.setEnabled(false);
        rememberScroll();
        status.setText(R.string.data_loading);
        status.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        int version = selectionVersion;
        T previous = saved == null ? null : saved.value;
        request(previous, more).whenComplete((next, failure) -> runOnUiThread(() -> {
            if (isDestroyed() || version != selectionVersion) return;
            loading = false;
            if (failure == null) saved = next;
            showSaved();
            if (failure != null) {
                status.setText(savedSelectionUpdatedAt() == 0 ? R.string.data_unavailable : R.string.data_saved_failure);
            } else if (chrome != null || detailTitle() != 0) {
                status.setText(R.string.refresh_success);
            }
            status.setVisibility(View.VISIBLE);
        }));
    }

    protected MainScreenChrome.Destination mainDestination() { return null; }
    protected int detailTitle() { return 0; }
    protected String detailHeading() { return getString(detailTitle()); }
    protected void addDetailActions(LinearLayout bar) {}
    protected void onDetailBack() { finish(); }
    protected final void updateDetailHeading() { detailHeadingView.setText(detailHeading()); }
    protected boolean usesScrollView() { return true; }

    protected interface Fetch<V> { V load() throws IOException; }
    protected interface FetchFromSaved<V> { V load(V previous) throws IOException; }
    protected abstract CompletableFuture<SavedData<T>> request(T previous, boolean more);
    protected abstract void render(T value);
    protected void renderUnavailable() {}

    protected String updatedLabel(long timestamp) {
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("az-AZ"));
        return getString(R.string.updated_at, format.format(new Date(timestamp)));
    }

    protected final CompletableFuture<SavedData<T>> fetch(Fetch<T> request, boolean more) {
        long previousUpdate = saved == null ? 0 : dataUpdatedAt();
        return saveFetched(() -> new SavedData<>(request.load(), retrievalTime(previousUpdate, more)));
    }

    protected final CompletableFuture<SavedData<T>> fetchFromLatest(FetchFromSaved<T> request, boolean more) {
        SavedDataStore<T> targetStore = store;
        SavedData<T> onScreen = saved;
        return saveFetched(() -> {
            // Resolve the value and timestamp together after queued requests have saved their results.
            SavedData<T> latest = targetStore.read();
            if (latest == null) latest = onScreen;
            T value = request.load(latest == null ? null : latest.value);
            return new SavedData<>(value, retrievalTime(latest == null ? 0 : latest.updatedAt, more));
        });
    }

    private CompletableFuture<SavedData<T>> saveFetched(Fetch<SavedData<T>> request) {
        SavedDataStore<T> targetStore = store;
        var pending = new CompletableFuture<SavedData<T>>();
        application.rankingsWorker.execute(() -> {
            try {
                SavedData<T> next = request.load();
                targetStore.write(next);
                pending.complete(next);
            } catch (IOException failure) {
                pending.completeExceptionally(failure);
            }
        });
        return pending;
    }

    protected long dataUpdatedAt() { return saved.updatedAt; }
    protected final boolean isLoading() { return loading; }

    private long savedSelectionUpdatedAt() { return saved == null ? 0 : dataUpdatedAt(); }

    protected final void resetScroll() {
        scrollPositions.remove(selectionKey);
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    private long retrievalTime(long previousUpdate, boolean more) {
        // An appended page does not refresh the older information already on screen.
        return more && previousUpdate > 0 ? previousUpdate : application.clock().millis();
    }

    protected final void showSaved() {
        content.removeAllViews();
        updated.setText("");
        long timestamp = savedSelectionUpdatedAt();
        status.setText(loading ? getString(R.string.data_loading) : application.isOnline() ? ""
                : getString(timestamp == 0 ? R.string.data_unavailable
                : chrome != null || detailTitle() != 0 ? R.string.offline_saved : R.string.data_saved_failure));
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        retry.setVisibility(!loading && timestamp == 0 ? View.VISIBLE : View.GONE);
        retry.setEnabled(application.isOnline());
        status.setVisibility(status.getText().length() == 0 ? View.GONE : View.VISIBLE);
        refresh.setEnabled(!loading && application.isOnline());
        if (timestamp != 0) updated.setText(updatedLabel(timestamp));
        if (saved != null) render(saved.value);
        else renderUnavailable();
        if (scroll != null && (chrome != null || detailTitle() != 0)) {
            int position = scrollPositions.getInt(selectionKey, 0);
            int version = selectionVersion;
            restoringScroll = true;
            scroll.post(() -> {
                if (version != selectionVersion) return;
                scroll.scrollTo(0, position);
                restoringScroll = false;
            });
        }
    }

    protected final TextView label(String text, int size) {
        return Presentation.label(this, text, size);
    }

    protected final Button button(String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        Presentation.action(button);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    @Override protected void onPause() {
        rememberScroll();
        if (chrome != null) {
            chrome.stopObservingTournamentDots();
            application.resultsScrollPositions = new Bundle(scrollPositions);
        }
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        rememberScroll();
        state.putBundle("scrollPositions", scrollPositions);
        state.putBoolean("drawer", chrome != null && chrome.isDrawerOpen());
        super.onSaveInstanceState(state);
    }

    // Legacy Back dispatch; MainScreenChrome registers the native gesture callback on API 33+.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (chrome == null || !chrome.closeDrawer()) super.onBackPressed();
    }

    private void rememberScroll() {
        if (scroll != null && !restoringScroll && (chrome != null || detailTitle() != 0) && selectionKey != null)
            scrollPositions.putInt(selectionKey, scroll.getScrollY());
    }

    protected final int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
