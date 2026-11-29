package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import java.util.concurrent.CompletableFuture;

public final class LeagueResultsActivity extends SavedScreen<LeagueResultsSource.Results> {
    private static final String SEASON_ID = "seasonId";
    private static final String SEASON_NAME = "seasonName";
    private EventCatalog.Event season;
    private String storeKey;

    static Intent open(Activity context, LeagueSource.Season season) {
        return new Intent(context, LeagueResultsActivity.class)
                .putExtra(SEASON_ID, season.id()).putExtra(SEASON_NAME, season.name());
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        long id = getIntent().getLongExtra(SEASON_ID, 0);
        String name = getIntent().getStringExtra(SEASON_NAME);
        if (id <= 0 || name == null) {
            finish();
            return;
        }
        season = new EventCatalog.Event(id, name);
        storeKey = "league-results-" + id;
        select(storeKey, LeagueResultsSource.Results.class);
    }

    @Override protected int detailTitle() { return R.string.league_results; }

    @Override protected CompletableFuture<SavedData<LeagueResultsSource.Results>> request(
            LeagueResultsSource.Results previous, boolean more) {
        return fetch(() -> {
            // The worker may have finished another request after this Activity was recreated.
            var stored = new SavedDataStore<>(application, storeKey, LeagueResultsSource.Results.class).read();
            var latest = stored == null ? previous : stored.value;
            return new LeagueResultsSource(application.websiteClient()).load(season, latest, more);
        }, more);
    }

    @Override protected void render(LeagueResultsSource.Results results) {
        content.addView(label(season.name, 18));
        if (results.entries().isEmpty()) content.addView(label(getString(R.string.no_results), 16));
        for (var entry : results.entries()) {
            if (entry instanceof LeagueResultsSource.TeamFixture fixture) {
                content.addView(new LeagueFixtureCard(this, fixture,
                        () -> startActivity(LeagueFixtureActivity.open(this, season.name, fixture))));
            } else if (entry instanceof LeagueResultsSource.IndividualResult result) {
                content.addView(matchCard(this, result.match()));
            }
        }
        if (results.next() != null) {
            Button more = button(getString(R.string.load_more), () -> refresh(true));
            more.setEnabled(application.isOnline() && !isLoading());
            content.addView(more);
        }
    }

    static MatchCard matchCard(Activity context, MatchSummary match) {
        return new MatchCard(context, match, false,
                () -> context.startActivity(new Intent(context, MatchActivity.class).putExtra("matchId", match.id)));
    }
}
