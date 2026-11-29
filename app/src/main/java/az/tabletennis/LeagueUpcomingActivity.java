package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import java.util.concurrent.CompletableFuture;

public final class LeagueUpcomingActivity extends SavedScreen<LeagueUpcomingSource.Schedule> {
    private static final String SEASON_ID = "seasonId";
    private static final String SEASON_NAME = "seasonName";
    private long seasonId;
    private String seasonName;

    static Intent open(Activity context, EventCatalog.Event season) {
        return new Intent(context, LeagueUpcomingActivity.class)
                .putExtra(SEASON_ID, season.id).putExtra(SEASON_NAME, season.name);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        seasonId = getIntent().getLongExtra(SEASON_ID, 0);
        seasonName = getIntent().getStringExtra(SEASON_NAME);
        if (seasonId <= 0 || seasonName == null) {
            finish();
            return;
        }
        select("league-upcoming-" + seasonId, LeagueUpcomingSource.Schedule.class);
    }

    @Override protected int detailTitle() { return R.string.league_upcoming; }

    @Override protected CompletableFuture<SavedData<LeagueUpcomingSource.Schedule>> request(
            LeagueUpcomingSource.Schedule previous, boolean more) {
        return fetch(() -> new LeagueUpcomingSource(application.websiteClient()).load(seasonId), more);
    }

    @Override protected void render(LeagueUpcomingSource.Schedule schedule) {
        content.addView(label(seasonName, 18));
        if (schedule.fixtures().isEmpty()) content.addView(label(getString(R.string.league_no_upcoming), 16));
        for (var fixture : schedule.fixtures()) {
            content.addView(new LeagueFixtureCard(this, fixture));
        }
    }
}
