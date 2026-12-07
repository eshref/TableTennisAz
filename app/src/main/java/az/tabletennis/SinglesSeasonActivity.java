package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import androidx.core.view.ViewCompat;
import java.io.IOException;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class SinglesSeasonActivity extends SavedScreen<SinglesSeasonSource.Recap> {
    private static final DateTimeFormatter SOURCE_DAY = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withZone(SinglesSeasonSource.BAKU);
    private long playerId;
    private String playerName;
    private String photoUrl;
    private int year;
    private boolean fromShortcut;
    private boolean showingResults;
    private OnBackInvokedCallback resultsBack;

    static Intent open(ProfileActivity activity, PlayerProfile profile) {
        return open(activity, profile.id, profile.name, profile.photoUrl, false);
    }

    static Intent open(Context context, long id, String name, String photoUrl, boolean fromShortcut) {
        return new Intent(context, SinglesSeasonActivity.class).putExtra("playerId", id)
                .putExtra("playerName", name).putExtra("photoUrl", photoUrl).putExtra("fromShortcut", fromShortcut);
    }

    @Override protected int detailTitle() {
        if (showingResults) return R.string.season_singles_results;
        return fromShortcut ? R.string.my_season : R.string.season;
    }

    @Override public void onCreate(Bundle state) {
        fromShortcut = getIntent().getBooleanExtra("fromShortcut", false);
        showingResults = state != null && state.getBoolean("showingResults");
        super.onCreate(state);
        playerId = getIntent().getLongExtra("playerId", 0);
        playerName = getIntent().getStringExtra("playerName");
        photoUrl = getIntent().getStringExtra("photoUrl");
        if (playerId <= 0 || playerName == null) { finish(); return; }
        year = state == null ? Year.now(application.clock().withZone(SinglesSeasonSource.BAKU)).getValue() : state.getInt("year");
        updateResultsBack();
        int side = Math.max(0, (getResources().getDisplayMetrics().widthPixels - dp(32) - dp(640)) / 2);
        content.setPadding(side, 0, side, 0);
        select("singles-season-" + playerId + "-" + year, SinglesSeasonSource.Recap.class);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("year", year);
        state.putBoolean("showingResults", showingResults);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDetailBack() {
        if (showingResults) switchView(false);
        else super.onDetailBack();
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (showingResults) onDetailBack();
        else super.onBackPressed();
    }

    @Override protected CompletableFuture<SavedData<SinglesSeasonSource.Recap>> request(
            SinglesSeasonSource.Recap previous, boolean more) {
        return fetchFromLatest(latest -> {
            var recap = new SinglesSeasonSource(application.verifiedMatchesClient()).load(playerId, year);
            if (latest != null && recap.refreshedAt().isBefore(latest.refreshedAt()))
                throw new IOException("Older singles season publication");
            return recap;
        }, more);
    }

    @Override protected String updatedLabel(long timestamp) {
        return getString(R.string.head_to_head_source_refresh, SOURCE_DAY.format(saved.value.refreshedAt()));
    }

    @Override protected void render(SinglesSeasonSource.Recap recap) {
        if (showingResults) {
            content.addView(label(playerName + " · " + getString(R.string.season_year, year), 14));
            for (MatchSummary match : recap.matches()) {
                content.addView(new MatchCard(this, match, () -> startActivity(new Intent(this, MatchActivity.class)
                        .putExtra("matchId", match.id))));
            }
        } else {
            LinearLayout poster = poster();
            poster.addView(recordButton(recap), new LinearLayout.LayoutParams(-1, -2));
            TextView key = label(getString(R.string.season_record_key), 14);
            key.setTextColor(getColor(R.color.season_on_poster_muted));
            poster.addView(key);
        }
        if (recap.matches().isEmpty()) content.addView(label(getString(R.string.season_empty), 16));
        else if (!showingResults) content.addView(label(getString(R.string.season_coverage), 14));
        addChangeProfileAction();
    }

    @Override protected void renderUnavailable() {
        poster();
        addChangeProfileAction();
    }

    private void addChangeProfileAction() {
        if (fromShortcut && !showingResults) {
            content.addView(button(getString(R.string.my_season_change_profile),
                    () -> startActivity(MySeasonProfilePickerActivity.openPicker(this))));
        }
    }

    private void switchView(boolean results) {
        showingResults = results;
        updateDetailHeading();
        updateResultsBack();
        resetScroll();
        showSaved();
    }

    private void updateResultsBack() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (showingResults && resultsBack == null) {
            resultsBack = () -> switchView(false);
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, resultsBack);
        } else if (!showingResults && resultsBack != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(resultsBack);
            resultsBack = null;
        }
    }

    private LinearLayout poster() {
        LinearLayout poster = new LinearLayout(this);
        poster.setId(R.id.season_poster);
        poster.setOrientation(LinearLayout.VERTICAL);
        poster.setPadding(dp(18), dp(18), dp(18), dp(12));
        var surface = Presentation.shape(this, R.color.season_poster);
        surface.setCornerRadius(dp(16));
        poster.setBackground(surface);
        content.addView(poster, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.setPadding(0, 0, 0, dp(16));
        poster.addView(identity, new LinearLayout.LayoutParams(-1, -2));
        PlayerPortraitView portrait = new PlayerPortraitView(this);
        portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams portraitSize = new LinearLayout.LayoutParams(dp(64), dp(64));
        portraitSize.setMarginEnd(dp(14));
        identity.addView(portrait, portraitSize);
        application.photos().bind(portrait, playerId, photoUrl, application.isOnline());

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        identity.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView season = label(getString(R.string.season_year, year), 14);
        season.setTextColor(getColor(R.color.season_accent));
        names.addView(season);
        TextView name = label(playerName, 24);
        name.setTextColor(getColor(R.color.season_on_poster));
        name.setTypeface(null, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(name, true);
        names.addView(name);
        return poster;
    }

    private Button recordButton(SinglesSeasonSource.Recap recap) {
        String record = getString(R.string.season_record, recap.wins(), recap.losses());
        Button button = button(record, () -> switchView(true));
        button.setId(R.id.season_record);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setPadding(dp(14), dp(10), dp(14), dp(10));
        button.setTextColor(getColor(R.color.season_on_poster));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.season_ripple)),
                Presentation.shape(this, R.color.season_record_surface), null));
        button.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
        button.setCompoundDrawableTintList(ColorStateList.valueOf(getColor(R.color.season_accent)));
        button.setContentDescription(getString(R.string.season_record_action, recap.wins(), recap.losses()));
        SpannableString styled = new SpannableString(record);
        int scoreStart = record.indexOf('\n') + 1;
        styled.setSpan(new RelativeSizeSpan(2), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new StyleSpan(Typeface.BOLD), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(styled);
        return button;
    }
}
