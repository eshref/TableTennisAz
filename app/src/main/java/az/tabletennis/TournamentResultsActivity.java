package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class TournamentResultsActivity extends MatchFeedActivity {
    private static final String EVENT_ID = "eventId";
    private static final String EVENT_NAME = "eventName";
    private EventCatalog.Event event;
    private int selectedGroupIndex;
    private String selectedGroupKey;
    private EditText search;
    private Runnable updateMatches = () -> {};

    static Intent open(Context context, TournamentCatalogue.Tournament tournament) {
        return open(context, tournament.id, tournament.name);
    }

    static Intent open(Context context, long id, String name) {
        return new Intent(context, TournamentResultsActivity.class)
                .putExtra(EVENT_ID, id).putExtra(EVENT_NAME, name);
    }

    @Override public void onCreate(Bundle state) {
        long id = getIntent().getLongExtra(EVENT_ID, 0);
        String name = getIntent().getStringExtra(EVENT_NAME);
        if (state != null) {
            selectedGroupIndex = state.getInt("selectedGroup");
            selectedGroupKey = state.getString("selectedGroupKey");
        }
        if (id > 0 && name != null) event = new EventCatalog.Event(id, name);
        super.onCreate(state);
        if (event == null) {
            finish();
            return;
        }
        addSearchField(state);
        // Older versions shared a snapshot with the general Results feed, which still pages incrementally.
        String legacyKey = new ResultsSelection(ResultsSelection.Type.EVENTS, id).key();
        select("tournament-results-" + id, ResultsFeed.class, legacyKey);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("selectedGroup", selectedGroupIndex);
        state.putString("selectedGroupKey", selectedGroupKey);
        if (search != null) state.putString("playerQuery", search.getText().toString());
        super.onSaveInstanceState(state);
    }

    private void addSearchField(Bundle state) {
        search = new EditText(this);
        search.setId(R.id.search);
        search.setSaveEnabled(false);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        search.setHint(R.string.search_hint);
        search.setTextColor(getColor(R.color.text));
        search.setHintTextColor(getColor(R.color.secondary));
        search.setBackground(Presentation.shape(this, R.color.surface));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setMinHeight(dp(48));
        if (state != null) search.setText(state.getString("playerQuery", ""));
        var layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(8);
        root.addView(search, root.indexOfChild(findViewById(R.id.main_scroll)), layout);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                updateMatches.run();
                resetScroll();
            }
            @Override public void afterTextChanged(Editable text) { }
        });
    }

    @Override protected int detailTitle() { return R.string.tournament_match_results; }

    @Override protected String detailHeading() { return event == null ? super.detailHeading() : event.name; }

    @Override protected boolean needsRefresh() { return super.needsRefresh() || saved.value.hasMore(); }

    @Override protected boolean usesPagination() { return false; }

    @Override protected CompletableFuture<SavedData<ResultsFeed>> request(ResultsFeed previous, boolean more) {
        return fetch(() -> new WebsiteSource(application.websiteClient()).tournamentResults(event), false);
    }

    @Override protected void render(ResultsFeed feed) {
        if (feed.hasMore()) content.addView(label(getString(R.string.tournament_results_incomplete), 14));
        super.render(feed);
    }

    @Override protected void renderRows(LinearLayout rows, ResultsFeed feed) {
        // The stable stage sort keeps the feed's newest-first dates and same-day website order.
        var matches = new ArrayList<>(feed.matches);
        matches.sort(Comparator.comparing(match -> match.stage, Comparator.nullsLast(Comparator.naturalOrder())));
        var groups = TournamentGroups.from(feed);
        updateMatches = () -> showMatches(rows, matches, groups);
        updateMatches.run();
    }

    private void showMatches(LinearLayout rows, List<MatchSummary> allMatches, List<TournamentGroups.Option> groups) {
        rows.removeAllViews();
        var query = new PlayerNameSearch(search.getText().toString());
        List<MatchSummary> matches = allMatches;
        if (!query.isEmpty()) {
            matches = new ArrayList<>();
            for (MatchSummary match : allMatches) {
                if (match.left.stream().anyMatch(query::matches) || match.right.stream().anyMatch(query::matches)) {
                    matches.add(match);
                }
            }
        }
        if (matches.isEmpty()) {
            var empty = label(getString(query.isEmpty() ? R.string.no_results : R.string.tournament_search_no_matches), 18);
            empty.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            rows.addView(empty);
            if (!query.isEmpty()) {
                var clear = button(getString(R.string.clear_search), () -> search.setText(""));
                clear.setId(R.id.clear_search);
                rows.addView(clear);
            }
            return;
        }

        for (int i = 0; i < matches.size(); i++) {
            MatchSummary match = matches.get(i);
            boolean firstInStage = i == 0 || match.stage != matches.get(i - 1).stage;
            if (match.stage == TournamentStage.GROUP && !groups.isEmpty()) {
                if (firstInStage) {
                    if (query.isEmpty()) addGroupStage(rows, groups);
                    else addMatchingGroups(rows, groups, new HashSet<>(matches));
                }
                continue;
            }
            if (firstInStage) rows.addView(stageHeading(match.stage == null
                    ? R.string.stage_unspecified : match.stage.labelResource));
            rows.addView(matchCard(match, false));
        }
    }

    private void addMatchingGroups(LinearLayout rows, List<TournamentGroups.Option> groups, Set<MatchSummary> matches) {
        rows.addView(stageHeading(R.string.tournament_group_stage));
        for (var group : groups) {
            var cards = new ArrayList<>(group.matches());
            cards.retainAll(matches);
            if (cards.isEmpty()) continue;
            TextView heading = label(groupLabel(group), 14);
            heading.setTypeface(null, Typeface.BOLD);
            heading.setPadding(dp(2), dp(4), dp(2), dp(8));
            ViewCompat.setAccessibilityHeading(heading, true);
            rows.addView(heading);
            for (MatchSummary match : cards) rows.addView(matchCard(match, false));
        }
    }

    private String groupLabel(TournamentGroups.Option group) {
        return group.letter() == null ? getString(R.string.stage_group)
                : getString(R.string.tournament_group_option, group.letter());
    }

    private String groupKey(TournamentGroups.Option group) {
        return group.letter() == null ? "" : group.letter();
    }

    private void addGroupStage(LinearLayout rows, List<TournamentGroups.Option> groups) {
        rows.addView(stageHeading(R.string.tournament_group_stage));
        var choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        int selectedIndex = selectedGroupIndex < groups.size() ? selectedGroupIndex : 0;
        for (var group : groups) {
            if (groupKey(group).equals(selectedGroupKey)) selectedIndex = choices.getChildCount();
            var option = new RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(groupLabel(group));
            option.setSingleLine(true);
            Presentation.segment(option);
            var layout = new RadioGroup.LayoutParams(-2, -2, 1);
            if (choices.getChildCount() != 0) layout.setMarginStart(dp(6));
            choices.addView(option, layout);
        }
        var scroll = new HorizontalScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(choices);
        var choiceLayout = new LinearLayout.LayoutParams(-1, -2);
        choiceLayout.bottomMargin = dp(8);
        rows.addView(scroll, choiceLayout);

        var cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        rows.addView(cards);
        View selected = choices.getChildAt(selectedIndex);
        choices.check(selected.getId());
        scroll.post(() -> scroll.scrollTo(selected.getRight() - scroll.getWidth(), 0));
        showGroupCards(cards, groups, selectedIndex);
        choices.setOnCheckedChangeListener((picker, id) ->
                showGroupCards(cards, groups, picker.indexOfChild(picker.findViewById(id))));
    }

    private void showGroupCards(LinearLayout cards, List<TournamentGroups.Option> groups, int index) {
        var group = groups.get(index);
        selectedGroupIndex = index;
        selectedGroupKey = groupKey(group);
        cards.removeAllViews();
        for (MatchSummary match : group.matches()) cards.addView(matchCard(match, false));
    }

    private LinearLayout stageHeading(int labelResource) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(10), dp(2), dp(9));
        TextView heading = label(getString(labelResource), 14);
        heading.setTextColor(getColor(labelResource == R.string.stage_unspecified ? R.color.secondary : R.color.primary));
        heading.setTypeface(null, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(heading, true);
        row.addView(heading, new LinearLayout.LayoutParams(-2, -2));
        View line = new View(this);
        line.setBackgroundColor(getColor(R.color.line));
        LinearLayout.LayoutParams divider = new LinearLayout.LayoutParams(0, dp(1), 1);
        divider.setMarginStart(dp(10));
        row.addView(line, divider);
        return row;
    }
}
