package az.tabletennis;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.RotateDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import androidx.core.view.ViewCompat;
import java.io.IOException;
import java.time.Instant;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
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
    private SavedDataStore<SinglesSeasonSource.PublishedYears> yearStore;
    private SinglesSeasonSource.PublishedYears publishedYears;
    private TournamentAchievements publishedAchievements;
    private TournamentAchievementsView achievements;
    private LinearLayout highlightArea;
    private TextView catalogueDate;
    private TextView catalogueStatus;
    private TextView emptyRecord;
    private Button share;
    private PlayerPortraitView posterPortrait;
    private boolean catalogueLoading;
    private boolean catalogueRefreshFailed;
    private boolean checkPublication = true;
    private final Consumer<SavedData<TournamentCatalogue>> catalogueObserver = snapshot -> {
        publishedAchievements = TournamentAchievements.forPlayingSeasons(snapshot == null ? null : snapshot.value, playerId);
        if (publishedAchievements != null) catalogueRefreshFailed = false;
        if (screen == Screen.POSTER) renderHighlights();
    };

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

    @Override protected void addDetailActions(LinearLayout bar) {
        share = new Button(this);
        Presentation.action(share);
        share.setText(R.string.season_share);
        share.setId(R.id.season_share_action);
        share.setVisibility(View.GONE);
        bar.addView(share, new LinearLayout.LayoutParams(-2, -2));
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
        year = state == null ? currentYear() : state.getInt("year");
        yearStore = new SavedDataStore<>(this, "season-years-" + playerId, SinglesSeasonSource.PublishedYears.class);
        var storedYears = yearStore.read();
        if (storedYears != null) publishedYears = storedYears.value;
        achievements = new TournamentAchievementsView(this, state == null ? null : state.getBundle("achievements"),
                this::openTournament);
        updateResultsBack();
        int side = Math.max(0, (getResources().getDisplayMetrics().widthPixels - dp(32) - dp(640)) / 2);
        content.setPadding(side, 0, side, 0);
        select(seasonKey(), SinglesSeasonSource.Recap.class);
    }

    @Override protected void onStart() {
        super.onStart();
        if (achievements == null) return;
        application.tournamentCatalogues().observe(catalogueObserver);
        if (publishedAchievements == null && application.isOnline()) refreshCatalogue();
    }

    @Override protected void onStop() {
        if (achievements != null) application.tournamentCatalogues().removeObserver(catalogueObserver);
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (achievements != null) state.putBundle("achievements", achievements.saveBrowsingState());
        state.putInt("year", year);
        state.putString("screen", screen.name());
        state.putLong("partnerId", partnerId);
        super.onSaveInstanceState(state);
    }

    @Override protected void refreshFromAction() {
        if (application.isOnline()) {
            achievements.allowUpdates();
            refreshCatalogue();
        }
        super.refreshFromAction();
    }

    private void refreshCatalogue() {
        if (catalogueLoading) return;
        catalogueLoading = true;
        catalogueRefreshFailed = false;
        if (screen == Screen.POSTER) renderHighlights();
        application.tournamentCatalogues().refresh().whenComplete((next, failure) -> {
            if (isDestroyed()) return;
            catalogueLoading = false;
            catalogueRefreshFailed = failure != null;
            // The catalogue observer receives the saved snapshot on success.
            if (catalogueRefreshFailed && screen == Screen.POSTER) renderHighlights();
        });
    }

    @Override protected boolean needsRefresh() {
        if (checkPublication || super.needsRefresh()) return true;
        var recap = saved.value;
        if (publishedYears != null && publishedYears.refreshedAt().isAfter(recap.refreshedAt())) return true;
        // Older saved recaps lack the winning side's verified player identity for individual singles matches.
        return recap.recentWin() == null && (recap.wins() > 0 || (recap.doubles() != null && recap.doublesWins() > 0));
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
        checkPublication = false;
        int requestedYear = year;
        return fetchFromLatest(latest -> {
            var source = new SinglesSeasonSource(application.verifiedMatchesClient());
            var coverage = source.coverage(playerId);
            savePublishedYears(coverage.years(), latest);
            var recap = source.load(playerId, requestedYear, coverage);
            if (latest != null && (recap.refreshedAt().isBefore(latest.refreshedAt())
                    || (latest.doubles() != null && recap.doubles() == null)
                    || (latest.duels() != null && recap.duels() == null)))
                throw new IOException("Older or incomplete season publication");
            return recap;
        }, more);
    }

    private void savePublishedYears(SinglesSeasonSource.PublishedYears years, SinglesSeasonSource.Recap latest)
            throws IOException {
        var stored = yearStore.read();
        if ((latest != null && years.refreshedAt().isBefore(latest.refreshedAt())) || (stored != null
                && (years.refreshedAt().isBefore(stored.value.refreshedAt())
                || (stored.value.includesHistory() && !years.includesHistory()))))
            throw new IOException("Older or incomplete season coverage");
        if (stored == null || !stored.value.equals(years))
            yearStore.write(new SavedData<>(years, application.clock().millis()));
        runOnUiThread(() -> {
            if (!isDestroyed()) publishedYears = years;
        });
    }

    @Override protected String updatedLabel(long timestamp) {
        return getString(R.string.head_to_head_source_refresh, SOURCE_DAY.format(saved.value.refreshedAt()));
    }

    @Override protected void render(SinglesSeasonSource.Recap recap) {
        share.setVisibility(View.GONE);
        switch (screen) {
            case POSTER -> renderPoster(recap);
            case SINGLES -> renderMatches(recap.matches(), null, R.string.season_empty);
            case DOUBLES, PARTNER -> renderDoublesMatches(recap);
            case DUELS -> renderMatches(recap.duels() == null ? List.of() : recap.duels(), null, R.string.season_duel_empty);
        }
        addChangeProfileAction();
    }

    private int currentYear() {
        return Year.now(application.clock().withZone(SinglesSeasonSource.BAKU)).getValue();
    }

    private String seasonKey() {
        return seasonKeyPrefix() + year;
    }

    private String seasonKeyPrefix() {
        return "singles-season-" + playerId + "-";
    }

    private List<Integer> selectableYears() {
        int current = currentYear();
        var years = new TreeSet<Integer>(Comparator.reverseOrder());
        years.add(current);
        years.add(year);
        if (publishedYears != null) {
            for (int played : publishedYears.activeYears()) if (played < current) years.add(played);
        }
        if (publishedAchievements != null) {
            for (var achievement : publishedAchievements.entries) {
                int ended = achievement.date().getYear();
                if (ended < current) years.add(ended);
            }
        }
        if (!application.isOnline()) addSavedYears(years, current);
        return new ArrayList<>(years);
    }

    private void addSavedYears(TreeSet<Integer> years, int current) {
        String prefix = seasonKeyPrefix();
        for (String key : SavedDataStore.keys(this, prefix)) {
            String suffix = key.substring(prefix.length());
            if (!suffix.matches("[1-9][0-9]{0,3}")) continue;
            int cachedYear = Integer.parseInt(suffix);
            if (cachedYear >= current || years.contains(cachedYear)) continue;
            var cached = new SavedDataStore<>(this, key, SinglesSeasonSource.Recap.class).read();
            if (cached != null && cached.value.hasMatches()) years.add(cachedYear);
        }
    }

    private void addYearSelector() {
        var row = new LinearLayout(this);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        var spacing = new LinearLayout.LayoutParams(-1, -2);
        spacing.bottomMargin = dp(10);
        content.addView(row, spacing);

        TextView title = label(getString(R.string.season), 14);
        title.setTextColor(getColor(R.color.secondary));
        title.setLabelFor(R.id.season_year_selector);
        var titleSpacing = new LinearLayout.LayoutParams(-2, -2);
        titleSpacing.setMarginEnd(dp(8));
        row.addView(title, titleSpacing);

        var selector = new Button(this);
        Presentation.action(selector);
        selector.setId(R.id.season_year_selector);
        selector.setText(Integer.toString(year));
        selector.setTextColor(getColor(R.color.text));
        selector.setPaddingRelative(dp(10), 0, dp(8), 0);
        selector.setOnClickListener(this::showYearChoices);

        var outline = Presentation.shape(this, R.color.surface);
        outline.setCornerRadius(dp(9));
        outline.setStroke(dp(1), getColor(R.color.line));
        selector.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.soft)), outline, null));
        var chevron = new RotateDrawable();
        chevron.setDrawable(getDrawable(R.drawable.ic_chevron));
        chevron.setFromDegrees(90);
        chevron.setToDegrees(90);
        chevron.setLevel(10_000);
        selector.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron, null);
        selector.setCompoundDrawablePadding(dp(6));
        row.addView(selector, new LinearLayout.LayoutParams(-2, -2));
    }

    private void showYearChoices(View anchor) {
        var dropdown = new PopupMenu(this, anchor, Gravity.END);
        Menu menu = dropdown.getMenu();
        for (int available : selectableYears()) menu.add(Menu.NONE, available, Menu.NONE, Integer.toString(available));
        menu.setGroupCheckable(Menu.NONE, true, true);
        menu.findItem(year).setChecked(true);
        dropdown.setOnMenuItemClickListener(item -> {
            int selected = item.getItemId();
            if (selected != year) {
                year = selected;
                achievements = new TournamentAchievementsView(this, null, this::openTournament);
                checkPublication = true;
                openSelection(seasonKey(), SinglesSeasonSource.Recap.class);
            }
            return true;
        });
        dropdown.show();
    }

    private void renderPoster(SinglesSeasonSource.Recap recap) {
        addYearSelector();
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
        boolean hasCompetition = !recap.matches().isEmpty() || (doubles != null && !doubles.isEmpty());
        if (hasCompetition) content.addView(label(getString(R.string.season_coverage), 14));

        boolean hasDuels = recap.duels() != null && !recap.duels().isEmpty();
        emptyRecord = null;
        if (hasDuels) {
            int wins = recap.duelWins();
            int losses = recap.duels().size() - wins;
            LinearLayout panel = addRecordPanel(dp(12));
            panel.addView(recordRow(getString(R.string.duel_results), wins, losses,
                    getString(R.string.season_duel_action, wins, losses), () -> switchView(Screen.DUELS, 0)));
        } else if (!hasCompetition) {
            emptyRecord = label(getString(doubles == null ? R.string.season_empty : R.string.season_no_matches), 16);
            content.addView(emptyRecord);
        }
        addHighlights(poster);
    }

    private void addHighlights(LinearLayout poster) {
        highlightArea = new LinearLayout(this);
        highlightArea.setOrientation(LinearLayout.VERTICAL);
        poster.addView(highlightArea);
        content.addView(achievements);
        catalogueDate = label("", 13);
        catalogueDate.setTextColor(getColor(R.color.secondary));
        content.addView(catalogueDate);
        catalogueStatus = label("", 14);
        catalogueStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(catalogueStatus);
        renderHighlights();
    }

    private void renderHighlights() {
        if (highlightArea == null) return;
        var season = achievements.bind(publishedAchievements == null ? null : publishedAchievements.forSeason(year));
        boolean hasMedals = season != null && !season.entries.isEmpty();
        if (emptyRecord != null) emptyRecord.setVisibility(hasMedals ? View.GONE : View.VISIBLE);

        highlightArea.removeAllViews();
        var recap = saved == null ? null : saved.value;
        SinglesSeasonPoster.Highlight highlight = null;
        if (hasMedals) {
            var best = season.entries.get(0);
            String details = best.name() + "\n" + (best.pair() == null ? TournamentAchievementsView.DATE.format(best.date())
                    : getString(R.string.season_pair, best.pair().get(0), best.pair().get(1)));
            String title = getString(TournamentAchievementsView.placementLabel(best.medal()));
            highlight = new SinglesSeasonPoster.Highlight(title, details);
            highlightArea.addView(highlightButton(highlight, () -> openTournament(best)));
        } else if (season != null && recap != null && recap.recentWin() != null) {
            var match = recap.recentWin();
            highlight = winHighlight(match);
            highlightArea.addView(highlightButton(highlight, () -> openMatch(match)));
        }
        updateShareAction(recap, hasMedals, highlight);

        String date = season != null && season.sourceObservedAt > 0
                ? SOURCE_DAY.format(Instant.ofEpochMilli(season.sourceObservedAt)) : "";
        boolean showDate = !date.isEmpty() && (recap == null || !date.equals(SOURCE_DAY.format(recap.refreshedAt())));
        catalogueDate.setText(showDate ? getString(R.string.season_catalogue_refresh, date) : "");
        catalogueDate.setVisibility(showDate ? View.VISIBLE : View.GONE);
        boolean waitingForCatalogue = season == null && catalogueLoading;
        if (waitingForCatalogue) achievements.setVisibility(View.GONE);
        String status = waitingForCatalogue ? getString(R.string.season_catalogue_loading) : "";
        if (catalogueRefreshFailed && season != null) status = getString(R.string.season_catalogue_saved);
        catalogueStatus.setText(status);
        catalogueStatus.setVisibility(status.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateShareAction(SinglesSeasonSource.Recap recap, boolean hasMedals,
                                   SinglesSeasonPoster.Highlight highlight) {
        boolean shareable = recap != null && (recap.hasMatches() || hasMedals);
        share.setVisibility(shareable ? View.VISIBLE : View.GONE);
        share.setOnClickListener(shareable ? view -> {
            var singles = recordCopy(true, recap.wins(), recap.losses());
            var doubles = new SinglesSeasonPoster.Record(getString(R.string.season_doubles_label),
                    getString(R.string.season_doubles_unavailable));
            if (recap.doubles() != null) {
                int wins = recap.doublesWins();
                doubles = recordCopy(false, wins, recap.doubles().size() - wins);
            }
            var featured = highlight;
            if (featured == null && recap.recentWin() != null) featured = winHighlight(recap.recentWin());
            var poster = new SinglesSeasonPoster(playerName, getString(R.string.season_year, year), singles, doubles, featured);
            var portrait = posterPortrait.getDrawable() instanceof BitmapDrawable photo ? photo.getBitmap() : null;
            SinglesSeasonShare.preview(this, poster, portrait, playerId, year);
        } : null);
    }

    private SinglesSeasonPoster.Highlight winHighlight(MatchSummary match) {
        boolean leftWon = HeadToHeadSearch.winner(match.score, true) == HeadToHeadSearch.Winner.FIRST;
        String[] score = match.score.split("-", 2);
        String title = getString(R.string.season_win, score[leftWon ? 0 : 1], score[leftWon ? 1 : 0]);
        List<String> winners = leftWon ? match.left : match.right;
        List<String> opponents = leftWon ? match.right : match.left;
        String names = winners.size() == 2 ? getString(R.string.season_pair, winners.get(0), winners.get(1))
                : opponents.get(0);
        return new SinglesSeasonPoster.Highlight(title, match.eventName + "\n" + names);
    }

    private Button highlightButton(SinglesSeasonPoster.Highlight copy, Runnable action) {
        Button highlight = button(copy.text(), action);
        highlight.setId(R.id.season_highlight);
        highlight.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        highlight.setPaddingRelative(dp(10), dp(9), dp(10), dp(9));
        highlight.setTextColor(getColor(R.color.season_on_poster));
        highlight.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
        highlight.setCompoundDrawableTintList(ColorStateList.valueOf(getColor(R.color.season_accent)));
        highlight.setCompoundDrawablePadding(dp(6));
        var surface = Presentation.shape(this, R.color.season_highlight_surface);
        surface.setCornerRadius(dp(10));
        surface.setStroke(dp(1), getColor(R.color.season_outline));
        highlight.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.season_ripple)), surface, null));
        var styled = new SpannableString(highlight.getText());
        styled.setSpan(new ForegroundColorSpan(getColor(R.color.season_accent)), 0, copy.title().length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new StyleSpan(Typeface.BOLD), 0, copy.title().length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        highlight.setText(styled);
        return highlight;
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
            content.addView(new MatchCard(this, match, () -> openMatch(match)));
        }
        if (matches.isEmpty()) content.addView(label(getString(emptyMessage), 16));
    }

    private void openMatch(MatchSummary match) {
        startActivity(new Intent(this, MatchActivity.class).putExtra("matchId", match.id));
    }

    private void openTournament(TournamentAchievements.Entry entry) {
        startActivity(TournamentResultsActivity.open(this, entry.eventId(), entry.name()));
    }

    @Override protected void renderUnavailable() {
        share.setVisibility(View.GONE);
        if (screen == Screen.POSTER) addYearSelector();
        LinearLayout poster = poster();
        if (screen == Screen.POSTER) {
            emptyRecord = null;
            addHighlights(poster);
        }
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
        posterPortrait = portrait;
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
        var copy = recordCopy(singles, wins, losses);
        String record = copy.text();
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
        int scoreStart = copy.label().length() + 1;
        styled.setSpan(new RelativeSizeSpan(1.9f), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new ForegroundColorSpan(getColor(R.color.season_accent)), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new StyleSpan(Typeface.BOLD), scoreStart, record.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(styled);
        return button;
    }

    private SinglesSeasonPoster.Record recordCopy(boolean singles, int wins, int losses) {
        return new SinglesSeasonPoster.Record(getString(singles ? R.string.season_singles_label : R.string.season_doubles_label),
                getString(R.string.season_score, wins, losses));
    }
}
