package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;

public final class LeagueFixtureActivity extends Activity {
    private static final String FIXTURE = "fixture";
    private static final String SEASON = "season";

    static Intent open(Activity context, String season, LeagueResultsSource.TeamFixture fixture) {
        return new Intent(context, LeagueFixtureActivity.class).putExtra(SEASON, season).putExtra(FIXTURE, fixture);
    }

    @SuppressWarnings("deprecation")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (!(getIntent().getSerializableExtra(FIXTURE) instanceof LeagueResultsSource.TeamFixture fixture)) {
            finish();
            return;
        }

        Presentation.systemBars(this);
        var root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background));
        int padding = Presentation.dp(this, 16);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(padding + insets.getSystemWindowInsetLeft(), padding + insets.getSystemWindowInsetTop(),
                    padding + insets.getSystemWindowInsetRight(), padding + insets.getSystemWindowInsetBottom());
            return insets;
        });

        root.addView(Presentation.detailToolbar(this, getString(R.string.league_team_fixture)));

        var scroll = new ScrollView(this);
        scroll.setId(R.id.main_scroll);
        var content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(Presentation.label(this, getIntent().getStringExtra(SEASON), 18));
        content.addView(new LeagueFixtureCard(this, fixture, null));
        if (fixture.matches().isEmpty()) {
            content.addView(Presentation.label(this, getString(R.string.league_no_fixture_matches), 16));
        }
        for (var match : fixture.matches()) content.addView(LeagueResultsActivity.matchCard(this, match));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }
}
