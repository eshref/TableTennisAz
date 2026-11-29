package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.core.view.ViewCompat;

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

        var toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        var back = new Button(this);
        Presentation.action(back);
        back.setText("‹");
        back.setTextSize(28);
        back.setContentDescription(getString(R.string.back));
        back.setPadding(0, 0, 0, 0);
        back.setOnClickListener(view -> finish());
        toolbar.addView(back, new LinearLayout.LayoutParams(Presentation.dp(this, 48), -2));
        var title = Presentation.label(this, getString(R.string.league_team_fixture), 22);
        ViewCompat.setAccessibilityHeading(title, true);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(toolbar);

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
