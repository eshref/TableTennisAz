package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;

public class TournamentResultsActivity extends MatchFeedActivity {
    private static final String EVENT_ID = "eventId";
    private static final String EVENT_NAME = "eventName";
    private EventCatalog.Event event;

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
        for (int i = 0; i < matches.size(); i++) {
            MatchSummary match = matches.get(i);
            if (i == 0 || match.stage != matches.get(i - 1).stage) rows.addView(stageHeading(match.stage));
            rows.addView(matchCard(match, false));
        }
    }

    private LinearLayout stageHeading(TournamentStage stage) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(10), dp(2), dp(9));
        TextView heading = label(getString(stage == null ? R.string.stage_unspecified : stage.labelResource), 14);
        heading.setTextColor(getColor(stage == null ? R.color.secondary : R.color.primary));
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
