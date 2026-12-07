package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import androidx.core.view.ViewCompat;
import java.io.IOException;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public final class SinglesSeasonActivity extends SavedScreen<SinglesSeasonSource.Recap> {
    private enum Screen { POSTER, SINGLES, DOUBLES, PARTNER, DUELS }

    private static final DateTimeFormatter SOURCE_DAY = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withZone(SinglesSeasonSource.BAKU);
    private long playerId;
    private String playerName;
    private String photoUrl;
    private int year;
    private boolean fromShortcut;
    private Screen screen = Screen.POSTER;
    private long partnerId;
    private OnBackInvokedCallback resultsBack;

    static Intent open(ProfileActivity activity, PlayerProfile profile) {
        return open(activity, profile.id, profile.name, profile.photoUrl, false);
    }

    static Intent open(Context context, long id, String name, String photoUrl, boolean fromShortcut) {
        return new Intent(context, SinglesSeasonActivity.class).putExtra("playerId", id)
                .putExtra("playerName", name).putExtra("photoUrl", photoUrl).putExtra("fromShortcut", fromShortcut);
    }

    @Override protected int detailTitle() {
        return switch (screen) {
            case POSTER -> fromShortcut ? R.string.my_season : R.string.season;
            case SINGLES -> R.string.season_singles_results;
            case DOUBLES, PARTNER -> R.string.season_doubles_results;
            case DUELS -> R.string.season_duel_results;
        };
    }

    @Override public void onCreate(Bundle state) {
        fromShortcut = getIntent().getBooleanExtra("fromShortcut", false);
        if (state != null) {
            screen = Screen.valueOf(state.getString("screen", state.getBoolean("showingResults") ? "SINGLES" : "POSTER"));
            partnerId = state.getLong("partnerId");
        }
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
        state.putString("screen", screen.name());
        state.putLong("partnerId", partnerId);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDetailBack() {
        if (screen != Screen.POSTER) switchView(Screen.POSTER, 0);
        else super.onDetailBack();
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (screen != Screen.POSTER) onDetailBack();
        else super.onBackPressed();
    }

    @Override protected CompletableFuture<SavedData<SinglesSeasonSource.Recap>> request(
            SinglesSeasonSource.Recap previous, boolean more) {
        return fetchFromLatest(latest -> {
            var recap = new SinglesSeasonSource(application.verifiedMatchesClient()).load(playerId, year);
            if (latest != null && (recap.refreshedAt().isBefore(latest.refreshedAt())
                    || (latest.doubles() != null && recap.doubles() == null)
                    || (latest.duels() != null && recap.duels() == null)))
                throw new IOException("Older or incomplete season publication");
            return recap;
        }, more);
    }

    @Override protected String updatedLabel(long timestamp) {
        return getString(R.string.head_to_head_source_refresh, SOURCE_DAY.format(saved.value.refreshedAt()));
    }

    @Override protected void render(SinglesSeasonSource.Recap recap) {
        switch (screen) {
            case POSTER -> renderPoster(recap);
            case SINGLES -> renderMatches(recap.matches(), null, R.string.season_empty);
            case DOUBLES, PARTNER -> renderDoublesMatches(recap);
            case DUELS -> renderMatches(recap.duels() == null ? List.of() : recap.duels(), null, R.string.season_duel_empty);
        }
        addChangeProfileAction();
    }

    private void renderPoster(SinglesSeasonSource.Recap recap) {
        LinearLayout poster = poster();
        LinearLayout records = new LinearLayout(this);
        var frame = Presentation.shape(this, android.R.color.transparent);
        frame.setCornerRadius(dp(10));
        frame.setStroke(dp(1), getColor(R.color.season_outline));
        records.setBackground(frame);
        records.setClipToOutline(true);
        poster.addView(records, new LinearLayout.LayoutParams(-1, -2));
        records.addView(recordButton(Screen.SINGLES, recap.wins(), recap.losses()), new LinearLayout.LayoutParams(0, -1, 1));
        var doubles = recap.doubles();
        if (doubles != null) {
            int wins = recap.doublesWins();
            addDivider(records, R.color.season_outline, dp(1), -1);
            records.addView(recordButton(Screen.DOUBLES, wins, doubles.size() - wins), new LinearLayout.LayoutParams(0, -1, 1));
        }
        TextView key = label(getString(R.string.season_record_key), 14);
        key.setTextColor(getColor(R.color.season_on_poster_muted));
        key.setPadding(0, dp(4), 0, 0);
        poster.addView(key);

        if (doubles != null && !doubles.isEmpty()) addPartners(recap.partnerships().values());
        boolean hasDuels = recap.duels() != null && !recap.duels().isEmpty();
        if (hasDuels) {
            int wins = recap.duelWins();
            int losses = recap.duels().size() - wins;
            LinearLayout panel = addRecordPanel(dp(12));
            panel.addView(recordRow(getString(R.string.duel_results), wins, losses,
                    getString(R.string.season_duel_action, wins, losses), () -> switchView(Screen.DUELS, 0)));
        }
        boolean hasCompetition = !recap.matches().isEmpty() || (doubles != null && !doubles.isEmpty());
        if (hasCompetition) {
            content.addView(label(getString(R.string.season_coverage), 14));
        } else if (!hasDuels) {
            content.addView(label(getString(doubles == null ? R.string.season_empty : R.string.season_all_empty), 16));
        }
    }

    private void addPartners(Collection<SinglesSeasonSource.Partnership> partnerships) {
        TextView heading = label(getString(R.string.season_partners), 18);
        heading.setPadding(0, dp(16), 0, dp(7));
        heading.setTypeface(null, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading);

        LinearLayout panel = addRecordPanel(0);
        boolean first = true;
        for (var partner : partnerships) {
            String name = partnerLabel(partner, partnerships);
            int wins = partner.wins();
            int losses = partner.results().size() - wins;
            if (!first) addDivider(panel, R.color.line, -1, dp(1));
            first = false;
            panel.addView(partnerRow(partner.partnerId(), name, wins, losses), new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private LinearLayout addRecordPanel(int topMargin) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        var shape = Presentation.shape(this, R.color.surface);
        shape.setCornerRadius(dp(11));
        shape.setStroke(dp(1), getColor(R.color.line));
        panel.setBackground(shape);
        panel.setClipToOutline(true);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = topMargin;
        content.addView(panel, size);
        return panel;
    }

    private View partnerRow(long id, String name, int wins, int losses) {
        LinearLayout row = recordRow(name, wins, losses, getString(R.string.season_partner_action, name, wins, losses),
                () -> switchView(Screen.PARTNER, id));
        PlayerPortraitView portrait = new PlayerPortraitView(this);
        portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        var size = new LinearLayout.LayoutParams(dp(36), dp(36));
        size.setMarginEnd(dp(9));
        row.addView(portrait, 0, size);
        application.photos().bindProfile(portrait, id, null, application.isOnline());
        return row;
    }

    private LinearLayout recordRow(String name, int wins, int losses, String description, Runnable action) {
        LinearLayout row = new LinearLayout(this) {
            @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        };
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(10), dp(8), dp(8), dp(8));
        row.setMinimumHeight(dp(52));
        row.setFocusable(true);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.soft)), null,
                Presentation.shape(this, R.color.surface)));
        row.setContentDescription(description);
        row.setOnClickListener(view -> action.run());

        TextView player = label(name, 15);
        player.setTypeface(null, Typeface.BOLD);
        row.addView(player, new LinearLayout.LayoutParams(0, -2, 1));
        TextView score = label(getString(R.string.season_score, wins, losses), 15);
        score.setTypeface(null, Typeface.BOLD);
        score.setPaddingRelative(dp(8), 0, 0, 0);
        row.addView(score);
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_chevron);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
        for (View part : List.of(player, score, arrow))
            part.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return row;
    }

    private void addDivider(LinearLayout parent, int color, int width, int height) {
        View divider = new View(this);
        divider.setBackgroundColor(getColor(color));
        parent.addView(divider, new LinearLayout.LayoutParams(width, height));
    }

    private String partnerLabel(SinglesSeasonSource.Partnership partner, Collection<SinglesSeasonSource.Partnership> partnerships) {
        boolean namesake = partnerships.stream().anyMatch(other -> other.partnerId() != partner.partnerId()
                && other.partnerName().equals(partner.partnerName()));
        return namesake ? getString(R.string.head_to_head_named_profile, partner.partnerName(), partner.partnerId())
                : partner.partnerName();
    }

    private void renderDoublesMatches(SinglesSeasonSource.Recap recap) {
        if (recap.doubles() == null) return;
        List<SinglesSeasonSource.DoublesResult> matches = recap.doubles();
        String name = null;
        if (screen == Screen.PARTNER) {
            var partnerships = recap.partnerships();
            var partner = partnerships.get(partnerId);
            matches = partner == null ? List.of() : partner.results();
            if (partner != null) name = partnerLabel(partner, partnerships.values());
        }
        renderMatches(matches.stream().map(SinglesSeasonSource.DoublesResult::match).collect(Collectors.toList()),
                name, R.string.season_doubles_empty);
    }

    private void renderMatches(List<MatchSummary> matches, String partner, int emptyMessage) {
        String names = partner == null ? playerName : getString(R.string.season_pair, playerName, partner);
        content.addView(label(names + " · " + getString(R.string.season_year, year), 14));
        for (MatchSummary match : matches) {
            content.addView(new MatchCard(this, match, () -> startActivity(new Intent(this, MatchActivity.class)
                    .putExtra("matchId", match.id))));
        }
        if (matches.isEmpty()) content.addView(label(getString(emptyMessage), 16));
    }

    @Override protected void renderUnavailable() {
        poster();
        addChangeProfileAction();
    }

    private void addChangeProfileAction() {
        if (fromShortcut && screen == Screen.POSTER) {
            content.addView(button(getString(R.string.my_season_change_profile),
                    () -> startActivity(MySeasonProfilePickerActivity.openPicker(this))));
        }
    }

    private void switchView(Screen destination, long partnerId) {
        screen = destination;
        this.partnerId = partnerId;
        updateDetailHeading();
        updateResultsBack();
        resetScroll();
        showSaved();
    }

    private void updateResultsBack() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (screen != Screen.POSTER && resultsBack == null) {
            resultsBack = this::onDetailBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, resultsBack);
        } else if (screen == Screen.POSTER && resultsBack != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(resultsBack);
            resultsBack = null;
        }
    }

    private LinearLayout poster() {
        LinearLayout poster = new LinearLayout(this);
        poster.setId(R.id.season_poster);
        poster.setOrientation(LinearLayout.VERTICAL);
        poster.setPadding(dp(18), dp(18), dp(18), dp(12));
        var surface = new GradientDrawable(GradientDrawable.Orientation.TR_BL,
                new int[]{getColor(R.color.season_poster_light), getColor(R.color.season_poster), getColor(R.color.season_poster)});
        surface.setCornerRadius(dp(16));
        poster.setBackground(surface);
        content.addView(poster, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.setPadding(0, 0, 0, dp(16));
        poster.addView(identity, new LinearLayout.LayoutParams(-1, -2));
        PlayerPortraitView portrait = new PlayerPortraitView(this);
        portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        var ring = new android.widget.FrameLayout(this);
        var border = new GradientDrawable();
        border.setShape(GradientDrawable.OVAL);
        border.setColor(getColor(R.color.season_accent));
        ring.setBackground(border);
        ring.setPadding(dp(2), dp(2), dp(2), dp(2));
        ring.addView(portrait, new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams portraitSize = new LinearLayout.LayoutParams(dp(67), dp(67));
        portraitSize.setMarginEnd(dp(14));
        identity.addView(ring, portraitSize);
        application.photos().bindProfile(portrait, playerId, photoUrl, application.isOnline());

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

    private Button recordButton(Screen destination, int wins, int losses) {
        boolean singles = destination == Screen.SINGLES;
        String record = getString(singles ? R.string.season_record : R.string.season_doubles_record, wins, losses);
        Button button = button(record, () -> switchView(destination, 0));
        button.setId(singles ? R.id.season_record : R.id.season_doubles_record);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setPadding(dp(10), dp(8), dp(10), dp(8));
        button.setTextColor(getColor(R.color.season_on_poster));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.season_ripple)),
                null, Presentation.shape(this, R.color.surface)));
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
        button.setCompoundDrawableTintList(ColorStateList.valueOf(getColor(R.color.season_accent)));
        button.setContentDescription(getString(singles ? R.string.season_record_action : R.string.season_doubles_action, wins, losses));
        SpannableString styled = new SpannableString(record);
        int scoreStart = record.indexOf('\n') + 1;
        styled.setSpan(new RelativeSizeSpan(1.9f), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new ForegroundColorSpan(getColor(R.color.season_accent)), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new StyleSpan(Typeface.BOLD), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(styled);
        return button;
    }
}
