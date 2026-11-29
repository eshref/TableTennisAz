package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.CompletableFuture;

public final class LeagueAboutActivity extends SavedScreen<LeagueAboutSource.Snapshot> {
    private static final String SEASON_ID = "seasonId";
    private static final String SEASON_NAME = "seasonName";
    private long seasonId;
    private String seasonName;

    static Intent open(Context context, LeagueSource.Season season) {
        return new Intent(context, LeagueAboutActivity.class)
                .putExtra(SEASON_ID, season.id()).putExtra(SEASON_NAME, season.name());
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        seasonId = getIntent().getLongExtra(SEASON_ID, 0);
        seasonName = getIntent().getStringExtra(SEASON_NAME);
        if (seasonId <= 0 || seasonName == null) {
            finish();
            return;
        }
        String key = "league-about-" + seasonId;
        select(key, LeagueAboutSource.Snapshot.class);
        if (saved == null) {
            // Keep the previous serialized type readable until a successful refresh saves the new snapshot.
            var previous = new SavedDataStore<>(this, key, LeagueAboutSource.Information.class).read();
            if (previous != null) {
                saved = new SavedData<>(new LeagueAboutSource.Snapshot(previous.value, null), previous.updatedAt);
                showSaved();
            }
        }
    }

    @Override protected int detailTitle() { return R.string.league_about; }

    @Override protected void onResume() {
        super.onResume();
        if (saved != null && saved.value.media() == null && application.isOnline()) refresh(false);
    }

    @Override protected CompletableFuture<SavedData<LeagueAboutSource.Snapshot>> request(
            LeagueAboutSource.Snapshot previous, boolean more) {
        return fetch(() -> new LeagueAboutSource(application.websiteClient()).load(seasonId), more);
    }

    @Override protected void render(LeagueAboutSource.Snapshot snapshot) {
        var information = snapshot.information();
        content.addView(heading(seasonName, 20));
        if (information.photos() != null && information.photos().hasPhotos()) {
            content.addView(button(getString(R.string.league_photos), () -> startActivity(
                    LeagueGalleryActivity.open(this, seasonId, seasonName, information.photos()))));
        }

        var facts = new LinearLayout(this);
        facts.setOrientation(LinearLayout.VERTICAL);
        addFact(facts, getString(R.string.league_start_date), information.start());
        addFact(facts, getString(R.string.league_end_date), information.end());
        addFact(facts, getString(R.string.league_player_count), information.playerCount());
        addFact(facts, getString(R.string.league_total_prize), information.totalPrize());
        for (var prize : information.placementPrizes()) addFact(facts, prize.place(), prize.amount());
        if (facts.getChildCount() > 0) {
            facts.setBackground(Presentation.shape(this, R.color.surface));
            facts.setPadding(dp(12), dp(6), dp(12), dp(6));
            content.addView(facts, new LinearLayout.LayoutParams(-1, -2));
        }

        if (snapshot.media() != null) {
            int count = snapshot.media().size();
            for (int i = 0; i < count; i++) {
                var media = snapshot.media().get(i);
                String label = getString(media.kind() == LeagueMedia.Kind.CHANNEL
                        ? R.string.league_youtube_channel : R.string.league_watch_video);
                if (count > 1) label = getString(R.string.league_media_number, label, i + 1);
                content.addView(button(label, () -> startActivity(LeagueMediaActivity.open(this, seasonName, media))));
            }
        }

        if (!information.descriptionHtml().isEmpty()) {
            content.addView(heading(getString(R.string.league_description), 18));
            var description = Html.fromHtml(information.descriptionHtml(), Html.FROM_HTML_MODE_LEGACY);
            int end = description.length();
            while (end > 0 && description.charAt(end - 1) == '\n') end--;
            content.addView(Presentation.label(this, description.subSequence(0, end), 16));
        }

        if (!information.venue().isEmpty() || !information.address().isEmpty()) {
            content.addView(heading(getString(R.string.league_venue), 18));
            if (!information.venue().isEmpty()) content.addView(label(information.venue(), 16));
            if (!information.address().isEmpty()) content.addView(label(information.address(), 16));
        }
    }

    private void addFact(LinearLayout facts, String title, String value) {
        if (value.isEmpty()) return;
        var row = new LinearLayout(this);
        TextView fact = label(title, 15);
        fact.setTextColor(getColor(R.color.secondary));
        fact.setPadding(0, dp(6), dp(8), dp(6));
        TextView published = label(value, 15);
        published.setTypeface(null, Typeface.BOLD);
        Presentation.observationColumns(row, fact, published);
        facts.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private TextView heading(String title, int size) {
        TextView heading = label(title, size);
        heading.setTypeface(null, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        return heading;
    }
}
