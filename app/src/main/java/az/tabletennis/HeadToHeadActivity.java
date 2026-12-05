package az.tabletennis;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import az.tabletennis.HeadToHeadPairDirectory.Pair;
import az.tabletennis.HeadToHeadPairDirectory.Snapshot;
import az.tabletennis.HeadToHeadSearch.Meeting;
import az.tabletennis.HeadToHeadSearch.Player;
import az.tabletennis.HeadToHeadSearch.Suggestion;
import az.tabletennis.HeadToHeadSearch.Winner;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

public final class HeadToHeadActivity extends Activity {
    private static final Comparator<Meeting> NEWEST_FIRST = Comparator
            .comparing((Meeting meeting) -> MatchSummary.sourceDay(meeting.match().date)).reversed()
            .thenComparingLong(meeting -> meeting.match().id);
    private static final DateTimeFormatter REFRESH_DAY = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withZone(ZoneId.of("Asia/Baku"));
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService pairWorker = Executors.newSingleThreadExecutor();
    private RankingsApplication application;
    private MainScreenChrome chrome;
    private HeadToHeadSearch source;
    private HeadToHeadIndex index;
    private HeadToHeadPairDirectory pairDirectory;
    private Snapshot publishedPairs;
    private Snapshot savedPairLabels;
    private boolean loadingPairs;
    private boolean triedLoadingPublishedPairs;
    private boolean openingSavedPairs;
    private LinearLayout pairFields;
    private Button leftPair;
    private Button rightPair;
    private TextView pairLoading;
    private Button reloadPairs;
    private AlertDialog pairPicker;
    private HeadToHeadArchive archive;
    private ScrollView scroll;
    private SearchForm singles;
    private SearchForm doubles;
    private SearchForm active;
    private RadioButton singlesTab;
    private RadioButton doublesTab;
    private LinearLayout fields;
    private Button search;
    private Button retry;
    private LinearLayout winSummary;
    private TextView winScore;
    private TextView firstSideNames;
    private TextView secondSideNames;
    private TextView status;
    private TextView refreshDate;
    private ProgressBar progress;
    private LinearLayout results;
    private PlayerField activeField;
    private Runnable pendingQuery;
    private Future<?> directoryRequest;
    private int directoryVersion;
    private ViewTreeObserver.OnPreDrawListener pendingPortraits;
    private enum SearchStatus { IDLE, RUNNING, COMPLETE, INTERRUPTED }

    private long openedMatchId;
    private int openedMatchOffset;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        application = (RankingsApplication) getApplication();
        source = new HeadToHeadSearch(application.websiteClient());
        WebsiteClient indexClient = application.headToHeadIndexClient();
        index = new HeadToHeadIndex(indexClient);
        pairDirectory = new HeadToHeadPairDirectory(indexClient);
        archive = new HeadToHeadArchive(application);
        chrome = new MainScreenChrome(this, MainScreenChrome.Destination.HEAD_TO_HEAD, null);

        scroll = new ScrollView(this);
        scroll.setId(R.id.main_scroll);
        scroll.setFillViewport(true);
        LinearLayout form = column();
        scroll.addView(form);
        chrome.body.addView(scroll, new LinearLayout.LayoutParams(-1, -1));

        RadioGroup tabs = new RadioGroup(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabs.setBackground(Presentation.shape(this, R.color.soft));
        singlesTab = addTab(tabs, R.id.head_to_head_singles, R.string.match_singles);
        doublesTab = addTab(tabs, R.id.head_to_head_doubles, R.string.match_doubles);
        LinearLayout.LayoutParams tabLayout = new LinearLayout.LayoutParams(-1, -2);
        tabLayout.bottomMargin = dp(12);
        form.addView(tabs, tabLayout);

        fields = column();
        form.addView(fields);
        singles = new SearchForm(false);
        doubles = new SearchForm(true);
        buildDoublesPickers();
        search = button(R.string.head_to_head_search, this::startSearch);
        form.addView(search);
        winSummary = createWinSummary();
        form.addView(winSummary);
        refreshDate = Presentation.label(this, "", 14);
        form.addView(refreshDate);
        status = Presentation.label(this, "", 14);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(status);
        retry = button(R.string.retry, this::startSearch);
        form.addView(retry);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        form.addView(progress, new LinearLayout.LayoutParams(-1, dp(4)));
        results = column();
        form.addView(results);

        if (state != null) {
            singles.restore(state, "singles");
            doubles.restore(state, "doubles");
            openedMatchId = state.getLong("opened-match");
            openedMatchOffset = state.getInt("opened-offset");
            if (state.getBoolean("drawer")) chrome.openDrawer();
        }
        selectMode(state != null && state.getBoolean("doubles-mode") ? doubles : singles);
        tabs.check(active == doubles ? doublesTab.getId() : singlesTab.getId());
        tabs.setOnCheckedChangeListener((group, checked) -> selectMode(checked == doublesTab.getId() ? doubles : singles));
        if (active.status == SearchStatus.RUNNING) startSearch();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        singles.save(state, "singles");
        doubles.save(state, "doubles");
        state.putBoolean("doubles-mode", active == doubles);
        state.putLong("opened-match", openedMatchId);
        state.putInt("opened-offset", openedMatchOffset);
        state.putBoolean("drawer", chrome.isDrawerOpen());
    }

    @Override protected void onResume() {
        super.onResume();
        chrome.observeTournamentDots();
        restoreMatchPosition();
    }

    @Override protected void onPause() {
        chrome.stopObservingTournamentDots();
        super.onPause();
    }

    // Legacy Back dispatch; MainScreenChrome registers the native gesture callback on API 33+.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (!chrome.closeDrawer()) super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (pairPicker != null) pairPicker.dismiss();
        pairWorker.shutdownNow();
        stopLoadingSuggestionPortraits();
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private RadioButton addTab(RadioGroup tabs, int id, int label) {
        RadioButton tab = new RadioButton(this);
        tab.setId(id);
        tab.setText(label);
        tab.setSaveEnabled(false);
        Presentation.segment(tab);
        tabs.addView(tab, new RadioGroup.LayoutParams(0, -2, 1));
        return tab;
    }

    private void selectMode(SearchForm mode) {
        if (active == mode) return;
        clearSuggestions();
        if (active != null) {
            hideKeyboard();
            openedMatchId = 0;
            scroll.scrollTo(0, 0);
        }
        active = mode;
        fields.removeAllViews();
        fields.addView(mode.inputs);
        results.removeAllViews();
        for (Meeting meeting : mode.meetings) results.addView(matchCard(meeting));
        if (mode == doubles && !triedLoadingPublishedPairs) loadPairs();
        updateControls();
    }

    private void buildDoublesPickers() {
        pairLoading = Presentation.label(this, getString(R.string.head_to_head_loading_pairs), 14);
        pairLoading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        doubles.inputs.addView(pairLoading);
        pairFields = column();
        doubles.inputs.addView(pairFields);
        leftPair = addPairPicker(0, R.id.head_to_head_left_pair);
        rightPair = addPairPicker(1, R.id.head_to_head_right_pair);
        reloadPairs = button(R.string.head_to_head_reload_pairs, this::loadPairs);
        doubles.inputs.addView(reloadPairs);
    }

    private Button addPairPicker(int side, int id) {
        LinearLayout group = pairGroup(pairFields, side + 1);
        group.getChildAt(0).setLabelFor(id);
        Button picker = button(R.string.head_to_head_choose_pair, () -> openPairPicker(side));
        picker.setId(id);
        picker.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        group.addView(picker);
        return picker;
    }

    private void loadPairs() {
        if (loadingPairs || !application.isOnline()) return;
        triedLoadingPublishedPairs = true;
        loadingPairs = true;
        updateControls();
        pairWorker.execute(() -> {
            Snapshot pairs = loadPublishedPairs();
            main.post(() -> {
                if (isDestroyed()) return;
                publishedPairs = pairs;
                loadingPairs = false;
                updateControls();
            });
        });
    }

    private Snapshot loadPublishedPairs() {
        try {
            return pairDirectory.load();
        } catch (IOException failure) {
            Log.w("HeadToHead", "Could not load the doubles pair directory", failure);
            return null;
        }
    }

    private void openPairPicker(int side) {
        if (openingSavedPairs || pairPicker != null) return;
        if (publishedPairs != null && application.isOnline()) {
            showPairPicker(side, publishedPairs);
            return;
        }
        openingSavedPairs = true;
        pairWorker.execute(() -> {
            Snapshot saved = archive.pairs();
            main.post(() -> {
                openingSavedPairs = false;
                if (isDestroyed() || active != doubles || loadingPairs || active.status == SearchStatus.RUNNING) return;
                savedPairLabels = saved;
                updateControls();
                showPairPicker(side, saved);
            });
        });
    }

    private void showPairPicker(int side, Snapshot options) {
        pairPicker = HeadToHeadPairPicker.show(this, side + 1, options, doubles.pairs[1 - side],
                doubles.pairs[side] != null, pair -> selectPair(side, pair));
        pairPicker.setOnDismissListener(dialog -> pairPicker = null);
    }

    private void selectPair(int side, Pair pair) {
        doubles.pairs[side] = pair;
        clearMatches();
        doubles.status = SearchStatus.IDLE;
        updateControls();
    }

    private void edit(PlayerField field) {
        if (field.settingText) return;
        field.selected = null;
        clearMatches();
        active.status = SearchStatus.IDLE;
        updateControls();
        suggest(field);
    }

    private void suggest(PlayerField field) {
        clearSuggestions();
        activeField = field;
        String query = field.input.getText().toString().trim();
        if (query.isEmpty()) return;
        if (query.codePointCount(0, query.length()) < 3) {
            field.suggestions.addView(Presentation.label(this, getString(R.string.head_to_head_short_query), 13));
            return;
        }
        int version = directoryVersion;
        pendingQuery = () -> directoryRequest = worker.submit(() -> {
            try {
                List<Suggestion> suggestions = findSuggestions(query);
                main.post(() -> {
                    if (isDestroyed() || version != directoryVersion) return;
                    showSuggestions(field, suggestions);
                });
            } catch (IOException failure) {
                Log.w("HeadToHead", "Could not load player suggestions", failure);
                main.post(() -> {
                    if (isDestroyed() || version != directoryVersion) return;
                    field.suggestions.addView(Presentation.label(this, getString(R.string.head_to_head_directory_failed), 14));
                    field.suggestions.addView(button(R.string.retry, () -> suggest(field)));
                });
            }
        });
        main.postDelayed(pendingQuery, 250);
    }

    private List<Suggestion> findSuggestions(String query) throws IOException {
        List<Suggestion> saved = archive.suggestions(query);
        if (!application.isOnline()) return saved;
        try {
            List<Suggestion> published = source.findPlayers(query);
            if (saved.isEmpty()) return published;
            var byProfile = new LinkedHashMap<Long, Suggestion>();
            for (Suggestion suggestion : published) byProfile.put(suggestion.player().id(), suggestion);
            for (Suggestion suggestion : saved) byProfile.putIfAbsent(suggestion.player().id(), suggestion);
            return new ArrayList<>(byProfile.values());
        } catch (IOException failure) {
            if (saved.isEmpty()) throw failure;
            return saved;
        }
    }

    private void showSuggestions(PlayerField field, List<Suggestion> suggestions) {
        if (suggestions.isEmpty()) {
            field.suggestions.addView(Presentation.label(this, getString(R.string.no_matches), 14));
            return;
        }
        List<SuggestionPortrait> portraits = new ArrayList<>();
        for (Suggestion suggestion : suggestions) {
            Player player = suggestion.player();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(dp(8), 0, 0, 0);
            row.setBackground(Presentation.shape(this, R.color.surface));
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.setFocusable(false);
            PlayerPortraitView portrait = new PlayerPortraitView(this);
            portrait.setId(android.R.id.icon);
            portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams photoSize = new LinearLayout.LayoutParams(dp(36), dp(36));
            photoSize.setMarginEnd(dp(10));
            row.addView(portrait, photoSize);

            Button name = new Button(this);
            Presentation.action(name);
            boolean duplicateName = suggestions.stream().map(Suggestion::player).anyMatch(other ->
                    other.id() != player.id() && other.name().equals(player.name()));
            name.setText(duplicateName ? getString(R.string.head_to_head_named_profile, player.name(), player.id()) : player.name());
            name.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            name.setPaddingRelative(0, dp(6), dp(12), dp(6));
            View.OnClickListener select = view -> {
                field.select(player);
                clearSuggestions();
                hideKeyboard();
                updateControls();
            };
            name.setOnClickListener(select);
            row.setOnClickListener(select);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            field.suggestions.addView(row, new LinearLayout.LayoutParams(-1, -2));
            portraits.add(new SuggestionPortrait(portrait, suggestion));
        }
        loadVisibleSuggestionPortraits(portraits);
    }

    private record SuggestionPortrait(PlayerPortraitView view, Suggestion suggestion) {}

    private void loadVisibleSuggestionPortraits(List<SuggestionPortrait> pending) {
        Rect visible = new Rect();
        pendingPortraits = () -> {
            pending.removeIf(portrait -> {
                if (!portrait.view().getLocalVisibleRect(visible)) return false;
                Suggestion suggestion = portrait.suggestion();
                application.photos().bind(portrait.view(), suggestion.player().id(), suggestion.photoUrl(), application.isOnline());
                return true;
            });
            if (pending.isEmpty()) stopLoadingSuggestionPortraits();
            return true;
        };
        scroll.getViewTreeObserver().addOnPreDrawListener(pendingPortraits);
    }

    private void stopLoadingSuggestionPortraits() {
        if (pendingPortraits == null) return;
        scroll.getViewTreeObserver().removeOnPreDrawListener(pendingPortraits);
        pendingPortraits = null;
    }

    private void clearSuggestions() {
        directoryVersion++;
        if (pendingQuery != null) main.removeCallbacks(pendingQuery);
        if (directoryRequest != null) directoryRequest.cancel(true);
        stopLoadingSuggestionPortraits();
        if (activeField != null) activeField.suggestions.removeAllViews();
        activeField = null;
    }

    private void startSearch() {
        List<HeadToHeadSearch.Player> selected = active.selections();
        if (selected.size() != active.requiredPlayers() || hasDuplicatePlayers(selected)) return;
        int sideSize = selected.size() / 2;
        List<HeadToHeadSearch.Player> left = selected.subList(0, sideSize);
        List<HeadToHeadSearch.Player> right = selected.subList(sideSize, selected.size());

        clearSuggestions();
        hideKeyboard();
        if (active.status == SearchStatus.COMPLETE) clearMatches();
        active.status = SearchStatus.RUNNING;
        updateControls();

        worker.execute(() -> searchIndex(left, right));
    }

    private void searchIndex(List<Player> left, List<Player> right) {
        HeadToHeadIndex.Comparison comparison = findComparison(left, right);
        main.post(() -> {
            if (isDestroyed()) return;
            if (comparison == null) {
                finishSearch(SearchStatus.INTERRUPTED);
                return;
            }
            active.refreshedAt = comparison.refreshedAt();
            active.meetings.addAll(comparison.meetings());
            active.meetings.sort(NEWEST_FIRST);
            for (Meeting meeting : active.meetings) results.addView(matchCard(meeting));
            finishSearch(SearchStatus.COMPLETE);
            if (active == doubles) revealDoublesSummary();
        });
    }

    private HeadToHeadIndex.Comparison findComparison(List<Player> left, List<Player> right) {
        if (!application.isOnline()) return archive.comparison(left, right);
        HeadToHeadIndex.Comparison comparison;
        try {
            comparison = index.findMeetings(left, right);
        } catch (IOException failure) {
            Log.w("HeadToHead", "Could not load the head-to-head index", failure);
            return archive.comparison(left, right);
        }
        try {
            archive.save(left, right, comparison);
        } catch (IOException failure) {
            Log.w("HeadToHead", "Could not save the head-to-head comparison", failure);
        }
        return comparison;
    }

    private void revealDoublesSummary() {
        scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                if (active == doubles && active.status == SearchStatus.COMPLETE) {
                    Rect summary = new Rect(0, 0, winSummary.getWidth(), winSummary.getHeight());
                    winSummary.requestRectangleOnScreen(summary, true);
                }
                return true;
            }
        });
    }

    private void finishSearch(SearchStatus outcome) {
        if (isDestroyed()) return;
        active.status = outcome;
        updateControls();
    }

    private void clearMatches() {
        active.meetings.clear();
        active.refreshedAt = null;
        results.removeAllViews();
    }

    private MatchCard matchCard(Meeting meeting) {
        MatchSummary match = active == doubles ? meeting.matchInSelectedOrder() : meeting.match();
        return new MatchCard(this, match, () -> openMatch(meeting));
    }

    private void openMatch(Meeting meeting) {
        openedMatchId = meeting.match().id;
        openedMatchOffset = matchTop(active.meetings.indexOf(meeting)) - scroll.getScrollY();
        startActivity(new Intent(this, MatchActivity.class).putExtra("matchId", openedMatchId));
    }

    private void restoreMatchPosition() {
        if (openedMatchId == 0) return;
        scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                List<Meeting> meetings = active.meetings;
                for (int index = 0; index < meetings.size(); index++) {
                    if (meetings.get(index).match().id == openedMatchId) {
                        scroll.scrollTo(0, matchTop(index) - openedMatchOffset);
                        break;
                    }
                }
                openedMatchId = 0;
                return true;
            }
        });
    }

    private int matchTop(int index) {
        return results.getTop() + results.getChildAt(index).getTop();
    }

    private LinearLayout createWinSummary() {
        LinearLayout summary = column();
        summary.setPadding(dp(12), dp(8), dp(12), dp(6));
        summary.setBackground(Presentation.shape(this, R.color.soft));

        TextView title = Presentation.label(this, getString(R.string.head_to_head_wins), 16);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, Typeface.BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        summary.addView(title);
        winScore = Presentation.label(this, "", 28);
        winScore.setGravity(Gravity.CENTER);
        winScore.setTextColor(getColor(R.color.primary));
        winScore.setTypeface(null, Typeface.BOLD);
        summary.addView(winScore);

        LinearLayout sides = new LinearLayout(this);
        firstSideNames = Presentation.label(this, "", 14);
        secondSideNames = Presentation.label(this, "", 14);
        firstSideNames.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        secondSideNames.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        sides.addView(firstSideNames, new LinearLayout.LayoutParams(0, -2, 1));
        sides.addView(secondSideNames, new LinearLayout.LayoutParams(0, -2, 1));
        summary.addView(sides);
        return summary;
    }

    private void showWinSummary(List<HeadToHeadSearch.Player> selected) {
        int firstWins = 0;
        int secondWins = 0;
        for (Meeting meeting : active.meetings) {
            if (meeting.winner() == Winner.FIRST) firstWins++;
            else if (meeting.winner() == Winner.SECOND) secondWins++;
        }
        winScore.setText(getString(R.string.head_to_head_win_score, firstWins, secondWins));
        int sideSize = selected.size() / 2;
        firstSideNames.setText(sideNames(selected.subList(0, sideSize)));
        secondSideNames.setText(sideNames(selected.subList(sideSize, selected.size())));
    }

    private String sideNames(List<HeadToHeadSearch.Player> side) {
        return side.stream().map(HeadToHeadSearch.Player::name).collect(Collectors.joining("\n"));
    }

    private void updateControls() {
        boolean running = active.status == SearchStatus.RUNNING;
        boolean interrupted = active.status == SearchStatus.INTERRUPTED;
        boolean complete = active.status == SearchStatus.COMPLETE;
        List<HeadToHeadSearch.Player> selected = active.selections();
        boolean duplicate = hasDuplicatePlayers(selected);
        for (PlayerField field : active.players) field.input.setEnabled(!running);
        if (active == doubles) {
            boolean online = application.isOnline();
            pairLoading.setVisibility(loadingPairs ? View.VISIBLE : View.GONE);
            pairFields.setVisibility(loadingPairs ? View.GONE : View.VISIBLE);
            reloadPairs.setVisibility(!loadingPairs && publishedPairs == null && online ? View.VISIBLE : View.GONE);
            reloadPairs.setEnabled(!running);
            Snapshot labels = online && publishedPairs != null ? publishedPairs : savedPairLabels;
            showSelectedPair(leftPair, doubles.pairs[0], labels, running);
            showSelectedPair(rightPair, doubles.pairs[1], labels, running);
        }
        singlesTab.setEnabled(!running);
        doublesTab.setEnabled(!running);
        search.setEnabled(selected.size() == active.requiredPlayers() && !duplicate && !running
                && (active != doubles || !loadingPairs));
        search.setVisibility(interrupted ? View.GONE : View.VISIBLE);
        retry.setVisibility(interrupted ? View.VISIBLE : View.GONE);
        progress.setVisibility(running ? View.VISIBLE : View.GONE);
        winSummary.setVisibility(complete ? View.VISIBLE : View.GONE);
        if (complete) showWinSummary(selected);
        boolean showRefresh = complete && active.refreshedAt != null;
        refreshDate.setVisibility(showRefresh ? View.VISIBLE : View.GONE);
        if (showRefresh) refreshDate.setText(getString(R.string.head_to_head_source_refresh, REFRESH_DAY.format(active.refreshedAt)));
        int message = switch (active.status) {
            case IDLE -> duplicate ? active.duplicateMessage() : 0;
            case RUNNING -> R.string.head_to_head_running;
            case COMPLETE -> active.meetings.isEmpty() ? R.string.head_to_head_empty : R.string.head_to_head_complete;
            case INTERRUPTED -> R.string.head_to_head_interrupted;
        };
        status.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) status.setText(message);
    }

    private void showSelectedPair(Button field, Pair pair, Snapshot labels, boolean running) {
        if (pair == null) field.setText(R.string.head_to_head_choose_pair);
        else field.setText(labels == null ? pair.names() : labels.label(this, pair));
        field.setEnabled(!running);
    }

    private boolean hasDuplicatePlayers(List<HeadToHeadSearch.Player> selected) {
        HashSet<Long> ids = new HashSet<>();
        for (HeadToHeadSearch.Player player : selected) if (!ids.add(player.id())) return true;
        return false;
    }

    private void hideKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(scroll.getWindowToken(), 0);
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private Button button(int label, Runnable action) {
        Button button = new Button(this);
        Presentation.action(button);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private int dp(int value) { return Presentation.dp(this, value); }

    private LinearLayout pairGroup(LinearLayout container, int side) {
        LinearLayout pair = column();
        pair.setPadding(dp(12), dp(8), dp(12), dp(8));
        pair.setBackground(Presentation.shape(this, R.color.soft));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(8);
        container.addView(pair, layout);
        TextView title = Presentation.label(this, getString(R.string.head_to_head_pair, side), 16);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        pair.addView(title);
        return pair;
    }

    private final class SearchForm {
        final LinearLayout inputs = column();
        final List<PlayerField> players = new ArrayList<>();
        final Pair[] pairs;
        final ArrayList<Meeting> meetings = new ArrayList<>();
        SearchStatus status = SearchStatus.IDLE;
        Instant refreshedAt;

        SearchForm(boolean doubles) {
            pairs = doubles ? new Pair[2] : null;
            if (!doubles) {
                players.add(new PlayerField(inputs, R.id.head_to_head_first, R.string.head_to_head_first));
                players.add(new PlayerField(inputs, R.id.head_to_head_second, R.string.head_to_head_second));
            }
        }

        int requiredPlayers() { return pairs == null ? 2 : 4; }

        int duplicateMessage() {
            return pairs == null ? R.string.head_to_head_distinct_players : R.string.head_to_head_four_distinct_players;
        }

        List<HeadToHeadSearch.Player> selections() {
            if (pairs != null) {
                Pair first = pairs[0];
                Pair second = pairs[1];
                if (first == null || second == null) return List.of();
                return List.of(first.first(), first.second(), second.first(), second.second());
            }
            List<HeadToHeadSearch.Player> selected = new ArrayList<>();
            for (PlayerField field : players) if (field.selected != null) selected.add(field.selected);
            return selected;
        }

        void save(Bundle state, String key) {
            for (int index = 0; index < players.size(); index++) players.get(index).save(state, key + index);
            if (pairs != null) {
                for (int side = 0; side < pairs.length; side++) {
                    Pair pair = pairs[side];
                    if (pair == null) continue;
                    state.putSerializable(key + (side * 2) + "-selection", pair.first());
                    state.putSerializable(key + (side * 2 + 1) + "-selection", pair.second());
                }
            }
            state.putSerializable(key + "-meetings", new ArrayList<>(meetings));
            state.putSerializable(key + "-status", status);
            if (refreshedAt != null) state.putString(key + "-refreshed-at", refreshedAt.toString());
        }

        void restore(Bundle state, String key) {
            for (int index = 0; index < players.size(); index++) players.get(index).restore(state, key + index);
            if (pairs != null) {
                for (int side = 0; side < pairs.length; side++) {
                    Player first = (Player) state.getSerializable(key + (side * 2) + "-selection");
                    Player second = (Player) state.getSerializable(key + (side * 2 + 1) + "-selection");
                    if (first != null && second != null) pairs[side] = new Pair(first, second);
                }
            }
            @SuppressWarnings("unchecked")
            List<Meeting> saved = (List<Meeting>) state.getSerializable(key + "-meetings");
            if (saved == null) return;
            meetings.addAll(saved);
            SearchStatus savedStatus = (SearchStatus) state.getSerializable(key + "-status");
            if (savedStatus != null) status = savedStatus;
            String savedRefresh = state.getString(key + "-refreshed-at");
            if (savedRefresh != null) refreshedAt = Instant.parse(savedRefresh);
        }
    }

    private final class PlayerField {
        final EditText input;
        final LinearLayout suggestions;
        HeadToHeadSearch.Player selected;
        boolean settingText;

        PlayerField(LinearLayout form, int id, int label) {
            LinearLayout group = column();
            form.addView(group);
            TextView name = Presentation.label(HeadToHeadActivity.this, getString(label), 14);
            name.setLabelFor(id);
            group.addView(name);
            input = new EditText(HeadToHeadActivity.this);
            input.setId(id);
            input.setSaveEnabled(false);
            input.setSingleLine(true);
            input.setMinHeight(dp(48));
            input.setHint(R.string.head_to_head_name_hint);
            input.setTextColor(getColor(R.color.text));
            input.setHintTextColor(getColor(R.color.secondary));
            input.setPadding(dp(12), 0, dp(12), 0);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            input.setBackground(Presentation.shape(HeadToHeadActivity.this, R.color.surface));
            group.addView(input);

            suggestions = column();
            group.addView(suggestions);
            input.setOnFocusChangeListener((view, focused) -> {
                if (focused && selected == null && activeField != this) suggest(this);
            });
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence text, int start, int before, int count) { edit(PlayerField.this); }
                @Override public void afterTextChanged(Editable text) { }
            });
        }

        void setText(String text) {
            settingText = true;
            input.setText(text);
            input.setSelection(input.length());
            settingText = false;
        }

        void select(Player player) {
            selected = player;
            setText(player == null ? "" : player.name());
        }

        void save(Bundle state, String key) {
            state.putString(key, input.getText().toString());
            state.putSerializable(key + "-selection", selected);
        }

        void restore(Bundle state, String key) {
            selected = (HeadToHeadSearch.Player) state.getSerializable(key + "-selection");
            setText(state.getString(key, ""));
        }
    }
}
