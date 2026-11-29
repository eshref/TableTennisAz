package az.tabletennis;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RotateDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class LeagueActivity extends SavedScreen<LeagueActivity.Snapshot> {
    private static final String STORE_KEY = "league-seasons";

    record Snapshot(ArrayList<LeagueSource.Season> seasons,
                    HashMap<Long, LeagueSource.Standings> standings) implements Serializable {}

    private record TeamRow(Button toggle, LinearLayout roster) {}

    private long selectedSeasonId;
    private String expandedTeam;
    private TeamRow expandedRow;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            selectedSeasonId = state.getLong("season");
            expandedTeam = state.getString("team");
        }
        select(STORE_KEY, Snapshot.class);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putLong("season", selectedSeasonId);
        state.putString("team", expandedTeam);
        super.onSaveInstanceState(state);
    }

    @Override protected MainScreenChrome.Destination mainDestination() { return MainScreenChrome.Destination.LEAGUES; }

    @Override protected CompletableFuture<SavedData<Snapshot>> request(Snapshot previous, boolean more) {
        View picker = findViewById(R.id.league_season);
        if (picker != null) picker.setEnabled(false);
        long preferredId = selectedSeasonId;
        return fetch(() -> {
            var source = new LeagueSource(application.websiteClient());
            var seasons = source.seasons();
            var selected = chooseSeason(seasons, preferredId);
            var teams = source.standings(selected);
            // A request from the previous Activity instance can have saved another season while this request waited.
            var stored = new SavedDataStore<>(application, STORE_KEY, Snapshot.class).read();
            var standings = stored == null ? new HashMap<Long, LeagueSource.Standings>()
                    : new HashMap<>(stored.value.standings());
            var published = standings.get(selected.id());
            if (teams.isEmpty() && published != null && !published.teams().isEmpty())
                throw new IOException("Previously published league standings are missing");
            standings.put(selected.id(), new LeagueSource.Standings(teams, application.clock().millis()));
            return new Snapshot(seasons, standings);
        }, more);
    }

    @Override protected long dataUpdatedAt() {
        var selected = chooseSeason(saved.value.seasons(), selectedSeasonId);
        var standings = saved.value.standings().get(selected.id());
        return standings == null ? 0 : standings.updatedAt();
    }

    @Override protected void render(Snapshot snapshot) {
        var selected = chooseSeason(snapshot.seasons(), selectedSeasonId);
        if (selected.id() != selectedSeasonId) expandedTeam = null;
        selectedSeasonId = selected.id();
        expandedRow = null;
        Button picker = button(selected.name(), () -> openPicker(snapshot.seasons()));
        picker.setId(R.id.league_season);
        picker.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        picker.setBackground(Presentation.shape(this, R.color.soft));
        picker.setPadding(dp(12), dp(8), dp(12), dp(8));
        picker.setEnabled(!isLoading());
        picker.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron(false), null);
        content.addView(picker, new LinearLayout.LayoutParams(-1, -2));
        content.addView(label(selected.status(), 13));
        Button results = button(getString(R.string.results_title), () -> startActivity(LeagueResultsActivity.open(this, selected)));
        results.setBackground(Presentation.shape(this, R.color.soft));
        content.addView(results, new LinearLayout.LayoutParams(-1, -2));
        Button about = button(getString(R.string.league_about), () -> startActivity(LeagueAboutActivity.open(this, selected)));
        about.setBackground(Presentation.shape(this, R.color.soft));
        var aboutLayout = new LinearLayout.LayoutParams(-1, -2);
        aboutLayout.topMargin = dp(4);
        content.addView(about, aboutLayout);

        var standings = snapshot.standings().get(selectedSeasonId);
        if (standings == null) return;
        TextView heading = label(getString(R.string.league_standings), 20);
        heading.setTypeface(null, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        content.addView(heading);
        if (standings.teams().isEmpty()) {
            content.addView(label(getString(R.string.league_no_standings), 14));
            return;
        }
        addStandingsHeader();
        for (var team : standings.teams()) addTeam(team);
        content.addView(label(getString(R.string.league_table_key), 12));
    }

    private static LeagueSource.Season chooseSeason(List<LeagueSource.Season> seasons, long preferredId) {
        for (var season : seasons) if (season.id() == preferredId) return season;
        // The index lists seasons newest first in each published status.
        for (var season : seasons) if (season.inProgress()) return season;
        for (var season : seasons) if (season.finished()) return season;
        return seasons.get(0);
    }

    private void openPicker(List<LeagueSource.Season> seasons) {
        var names = new CharSequence[seasons.size()];
        int checked = -1;
        for (int i = 0; i < seasons.size(); i++) {
            var season = seasons.get(i);
            names[i] = season.name();
            if (season.id() == selectedSeasonId) checked = i;
        }
        new AlertDialog.Builder(this).setTitle(R.string.league_seasons).setSingleChoiceItems(names, checked, (dialog, which) -> {
            dialog.dismiss();
            long id = seasons.get(which).id();
            if (id == selectedSeasonId || isLoading()) return;
            selectedSeasonId = id;
            expandedTeam = null;
            resetScroll();
            showSaved();
            long timestamp = dataUpdatedAt();
            if (timestamp == 0 || SavedData.needsRefresh(timestamp, application.clock().millis())) refresh(false);
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void addStandingsHeader() {
        var groups = new LinearLayout(this);
        groups.setGravity(Gravity.BOTTOM);
        addCell(groups, label(getString(R.string.league_team), 13), 3.6f, Gravity.START);
        addCell(groups, label(getString(R.string.league_points), 13), 1, Gravity.CENTER);
        addCell(groups, recordHeading(R.string.league_fixtures, R.string.league_fixture_wins, R.string.league_fixture_losses),
                2, Gravity.CENTER);
        addCell(groups, recordHeading(R.string.league_matches, R.string.league_match_wins, R.string.league_match_losses),
                2, Gravity.CENTER);
        content.addView(groups);
        addDivider();
    }

    private LinearLayout recordHeading(int group, int wins, int losses) {
        var heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        TextView title = label(getString(group), 13);
        title.setGravity(Gravity.CENTER);
        heading.addView(title);
        var pair = new LinearLayout(this);
        TextView won = label(getString(R.string.league_win_short), 12);
        TextView lost = label(getString(R.string.league_loss_short), 12);
        won.setContentDescription(getString(wins));
        lost.setContentDescription(getString(losses));
        addCell(pair, won, 1, Gravity.CENTER);
        addCell(pair, lost, 1, Gravity.CENTER);
        heading.addView(pair, new LinearLayout.LayoutParams(-1, -2));
        return heading;
    }

    private void addTeam(LeagueSource.Team team) {
        var row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        var roster = new LinearLayout(this);
        roster.setOrientation(LinearLayout.VERTICAL);
        roster.setPadding(dp(12), dp(4), dp(12), dp(8));
        roster.setBackground(Presentation.shape(this, R.color.surface));
        if (team.roster().isEmpty()) roster.addView(label(getString(R.string.league_no_roster), 14));
        for (var player : team.roster()) {
            if (player.id() == 0) {
                roster.addView(label(player.name(), 14));
            } else {
                Button profile = button(player.name(), () -> startActivity(new Intent(this, ProfileActivity.class)
                        .putExtra("playerId", player.id())));
                profile.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                profile.setPadding(0, dp(4), 0, dp(4));
                roster.addView(profile, new LinearLayout.LayoutParams(-1, -2));
            }
        }
        var toggle = new Button(this);
        toggle.setText(team.name());
        Presentation.action(toggle);
        toggle.setTextSize(14);
        toggle.setMinWidth(0);
        toggle.setMinimumWidth(0);
        toggle.setPadding(0, dp(5), dp(2), dp(5));
        var teamRow = new TeamRow(toggle, roster);
        boolean expanded = expandedRow == null && team.name().equals(expandedTeam);
        if (expanded) expandedRow = teamRow;
        setExpanded(teamRow, expanded);
        toggle.setOnClickListener(view -> toggleRoster(teamRow, team.name()));
        row.setOnClickListener(view -> toggleRoster(teamRow, team.name()));
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addCell(row, toggle, 3.6f, Gravity.START | Gravity.CENTER_VERTICAL);
        for (int value : new int[] {team.points(), team.fixtureWins(), team.fixtureLosses(), team.matchWins(), team.matchLosses()})
            addCell(row, label(Integer.toString(value), 13), 1, Gravity.CENTER);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        content.addView(roster, new LinearLayout.LayoutParams(-1, -2));
        addDivider();
    }

    private void toggleRoster(TeamRow row, String name) {
        if (expandedRow != null) setExpanded(expandedRow, false);
        if (expandedRow == row) {
            expandedTeam = null;
            expandedRow = null;
        } else {
            expandedTeam = name;
            expandedRow = row;
            setExpanded(row, true);
        }
    }

    private void setExpanded(TeamRow row, boolean expanded) {
        row.roster().setVisibility(expanded ? View.VISIBLE : View.GONE);
        row.toggle().setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron(expanded), null);
        if (Build.VERSION.SDK_INT >= 30)
            row.toggle().setStateDescription(getString(expanded ? R.string.league_expanded : R.string.league_collapsed));
    }

    private Drawable chevron(boolean expanded) {
        var rotated = new RotateDrawable();
        rotated.setDrawable(getDrawable(R.drawable.ic_chevron));
        rotated.setFromDegrees(expanded ? 270 : 90);
        rotated.setToDegrees(expanded ? 270 : 90);
        rotated.setLevel(10_000);
        return rotated;
    }

    private void addCell(LinearLayout row, View cell, float weight, int gravity) {
        if (cell instanceof TextView text) text.setGravity(gravity);
        row.addView(cell, new LinearLayout.LayoutParams(0, -2, weight));
    }

    private void addDivider() {
        var line = new View(this);
        line.setBackgroundColor(getColor(R.color.line));
        content.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }
}
