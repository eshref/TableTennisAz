package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class TournamentResultsActivity extends MatchFeedActivity {
    private static final String EVENT_ID = "eventId";
    private static final String EVENT_NAME = "eventName";
    private EventCatalog.Event event;
    private int selectedGroup;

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
        if (state != null) selectedGroup = state.getInt("selectedGroup");
        if (id > 0 && name != null) event = new EventCatalog.Event(id, name);
        super.onCreate(state);
        if (event == null) {
            finish();
            return;
        }
        // Older versions shared a snapshot with the general Results feed, which still pages incrementally.
        String legacyKey = new ResultsSelection(ResultsSelection.Type.EVENTS, id).key();
        select("tournament-results-" + id, ResultsFeed.class, legacyKey);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("selectedGroup", selectedGroup);
        super.onSaveInstanceState(state);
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
        if (feed.matches.isEmpty()) {
            rows.addView(label(getString(R.string.no_results), 18));
            return;
        }

        // The stable stage sort keeps the feed's newest-first dates and same-day website order.
        var matches = new ArrayList<>(feed.matches);
        matches.sort(Comparator.comparing(match -> match.stage, Comparator.nullsLast(Comparator.naturalOrder())));
        var groups = TournamentGroups.singles(feed);
        for (int i = 0; i < matches.size(); i++) {
            MatchSummary match = matches.get(i);
            boolean firstInStage = i == 0 || match.stage != matches.get(i - 1).stage;
            if (match.stage == TournamentStage.GROUP && !groups.isEmpty()) {
                if (firstInStage) addGroupStage(rows, groups);
                continue;
            }
            if (firstInStage) rows.addView(stageHeading(match.stage == null
                    ? R.string.stage_unspecified : match.stage.labelResource));
            rows.addView(matchCard(match, false));
        }
    }

    private void addGroupStage(LinearLayout rows, List<TournamentGroups.Option> groups) {
        rows.addView(stageHeading(R.string.tournament_group_stage));
        var choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        for (var group : groups) {
            var option = new RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(group.letter() == null ? getString(R.string.stage_group)
                    : getString(R.string.tournament_group_option, group.letter()));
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
        if (selectedGroup >= groups.size()) selectedGroup = 0;
        View selected = choices.getChildAt(selectedGroup);
        choices.check(selected.getId());
        scroll.post(() -> scroll.scrollTo(selected.getRight() - scroll.getWidth(), 0));
        showGroupCards(cards, groups.get(selectedGroup));
        choices.setOnCheckedChangeListener((picker, id) -> {
            selectedGroup = picker.indexOfChild(picker.findViewById(id));
            showGroupCards(cards, groups.get(selectedGroup));
        });
    }

    private void showGroupCards(LinearLayout cards, TournamentGroups.Option group) {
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
