package az.tabletennis;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

final class TournamentAchievementsView extends LinearLayout {
    private static final int FIRST_PAGE_SIZE = 4;
    private static final int NEXT_PAGE_SIZE = 5;
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("az"));

    private final Consumer<TournamentAchievements.Entry> open;
    private final TextView count;
    private final LinearLayout rows;
    private final TextView note;
    private final Button more;
    private List<TournamentAchievements.Entry> entries = Collections.emptyList();
    private TournamentAchievements displayed;
    private boolean browsing;
    private int revealed;

    TournamentAchievementsView(Context context, Bundle state, Consumer<TournamentAchievements.Entry> open) {
        super(context);
        this.open = open;
        revealed = state == null ? FIRST_PAGE_SIZE : state.getInt("revealed", FIRST_PAGE_SIZE);
        setId(R.id.tournament_achievements_section);
        setOrientation(VERTICAL);
        setPadding(0, dp(14), 0, dp(10));

        LinearLayout header = new LinearLayout(context);
        header.setPadding(0, 0, 0, dp(7));
        TextView title = Presentation.label(context, context.getString(R.string.tournament_achievements), 18);
        title.setTypeface(null, Typeface.BOLD);
        title.setPaddingRelative(0, 0, dp(8), 0);
        ViewCompat.setAccessibilityHeading(title, true);
        header.addView(title, new LayoutParams(0, WRAP_CONTENT, 1));
        count = Presentation.label(context, "", 13);
        count.setId(R.id.achievements_count);
        count.setTextColor(context.getColor(R.color.secondary));
        count.setPadding(0, 0, 0, 0);
        count.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(count);
        addView(header, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        rows = new LinearLayout(context);
        rows.setOrientation(VERTICAL);
        GradientDrawable surface = Presentation.shape(context, R.color.surface);
        surface.setCornerRadius(dp(10));
        surface.setStroke(dp(1), context.getColor(R.color.line));
        rows.setBackground(surface);
        rows.setClipToOutline(true);
        rows.setPadding(dp(1), dp(1), dp(1), dp(1));
        GradientDrawable divider = new GradientDrawable();
        divider.setColor(context.getColor(R.color.line));
        divider.setSize(0, dp(1));
        rows.setDividerDrawable(divider);
        rows.setDividerPadding(dp(10));
        rows.setShowDividers(SHOW_DIVIDER_MIDDLE);
        addView(rows, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        note = Presentation.label(context, "", 14);
        note.setTextColor(context.getColor(R.color.secondary));
        addView(note);

        more = new Button(context, null, android.R.attr.borderlessButtonStyle);
        more.setId(R.id.achievements_more);
        more.setText(R.string.load_more);
        more.setAllCaps(false);
        more.setTextSize(14);
        more.setTypeface(null, Typeface.BOLD);
        more.setTextColor(context.getColor(R.color.primary));
        more.setMinHeight(dp(48));
        more.setMinimumHeight(dp(48));
        more.setOnClickListener(view -> {
            browsing = true;
            revealed = Math.min(entries.size(), revealed + NEXT_PAGE_SIZE);
            appendRows();
        });
        LayoutParams moreSpacing = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        moreSpacing.topMargin = dp(2);
        addView(more, moreSpacing);
        if (state != null && state.getSerializable("displayed") instanceof TournamentAchievements snapshot) {
            bind(snapshot);
            browsing = true;
        }
    }

    Bundle saveBrowsingState() {
        Bundle state = new Bundle();
        state.putInt("revealed", revealed);
        if (browsing) state.putSerializable("displayed", displayed);
        return state;
    }

    void allowUpdates() { browsing = false; }

    TournamentAchievements bind(TournamentAchievements achievements) {
        // Keep the browsed rows in place if the catalogue changes before Back.
        if (browsing) return displayed;
        displayed = achievements;
        boolean unavailable = achievements == null;
        boolean incomplete = !unavailable && achievements.incomplete;
        List<TournamentAchievements.Entry> next = unavailable ? Collections.emptyList() : achievements.entries;
        setVisibility(unavailable || incomplete || !next.isEmpty() ? VISIBLE : GONE);
        note.setVisibility(unavailable || incomplete ? VISIBLE : GONE);
        note.setText(unavailable ? R.string.tournament_achievements_unavailable : R.string.tournament_achievements_incomplete);
        if (!entries.equals(next)) {
            entries = next;
            rows.removeAllViews();
        }
        appendRows();
        return displayed;
    }

    private void appendRows() {
        int end = Math.min(revealed, entries.size());
        for (int index = rows.getChildCount(); index < end; index++) {
            rows.addView(row(entries.get(index)), new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
        rows.setVisibility(end > 0 ? VISIBLE : GONE);
        count.setVisibility(end > 0 ? VISIBLE : GONE);
        if (end > 0) count.setText(getContext().getString(R.string.tournament_achievements_count, end, entries.size()));
        more.setVisibility(end < entries.size() ? VISIBLE : GONE);
    }

    private LinearLayout row(TournamentAchievements.Entry entry) {
        Context context = getContext();
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(55));
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(context.getColor(R.color.soft)),
                null, new ColorDrawable(android.graphics.Color.WHITE)));

        int fill;
        int ink;
        switch (entry.medal()) {
            case GOLD -> {
                fill = R.color.achievement_gold;
                ink = R.color.achievement_on_gold;
            }
            case SILVER -> {
                fill = R.color.achievement_silver;
                ink = R.color.achievement_on_silver;
            }
            default -> {
                fill = R.color.achievement_bronze;
                ink = R.color.achievement_on_bronze;
            }
        }

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(VERTICAL);
        info.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView name = Presentation.label(context, entry.name(), 14);
        name.setTypeface(null, Typeface.BOLD);
        name.setPadding(0, 0, 0, 0);
        info.addView(name);
        String announcement = context.getString(placementLabel(entry.medal())) + ", " + entry.name();
        if (entry.pair() != null) {
            String pair = context.getString(R.string.season_pair, entry.pair().get(0), entry.pair().get(1));
            TextView partners = Presentation.label(context, pair, 13);
            partners.setPadding(0, dp(2), 0, 0);
            info.addView(partners);
            announcement += ", " + pair;
        }
        if (entry.date() != null) {
            String date = DATE.format(entry.date());
            TextView when = Presentation.label(context, date, 12);
            when.setPadding(0, dp(2), 0, 0);
            when.setTextColor(context.getColor(R.color.secondary));
            info.addView(when);
            announcement += ", " + date;
        }
        row.addView(info, new LayoutParams(0, WRAP_CONTENT, 1));
        LayoutParams medalSpacing = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        medalSpacing.setMarginStart(dp(8));
        row.addView(numberedMedal(entry.medal().place, context.getColor(fill), context.getColor(ink)), medalSpacing);
        row.setContentDescription(announcement);
        row.setFocusable(true);
        row.setOnClickListener(view -> {
            browsing = true;
            open.accept(entry);
        });
        return row;
    }

    static int placementLabel(TournamentCatalogue.Medal medal) {
        return switch (medal) {
            case GOLD -> R.string.achievement_first_place;
            case SILVER -> R.string.achievement_second_place;
            case BRONZE -> R.string.achievement_third_place;
        };
    }

    private LinearLayout numberedMedal(int place, int fill, int ink) {
        Context context = getContext();
        LinearLayout placement = new LinearLayout(context);
        placement.setOrientation(VERTICAL);
        placement.setGravity(Gravity.CENTER_HORIZONTAL);
        placement.setMinimumWidth(dp(32));
        placement.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        ImageView ribbon = new ImageView(context);
        ribbon.setImageResource(R.drawable.ic_achievement_ribbon);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        ribbon.setImageTintList(ColorStateList.valueOf(night ? fill : ink));
        placement.addView(ribbon, new LayoutParams(dp(20), dp(14)));

        TextView numeral = Presentation.label(context, Integer.toString(place), 13);
        numeral.setId(R.id.achievement_medal);
        numeral.setGravity(Gravity.CENTER);
        numeral.setIncludeFontPadding(false);
        numeral.setPadding(0, 0, 0, 0);
        numeral.setTypeface(null, Typeface.BOLD);
        numeral.setTextColor(ink);
        GradientDrawable face = new GradientDrawable();
        face.setShape(GradientDrawable.OVAL);
        face.setColor(fill);
        face.setStroke(dp(1), ink);
        numeral.setBackground(face);
        int faceSize = Math.max(dp(26), (int) Math.ceil(numeral.getPaint().getFontSpacing()) + dp(6));
        LayoutParams facePosition = new LayoutParams(faceSize, faceSize);
        facePosition.topMargin = -dp(6);
        placement.addView(numeral, facePosition);
        return placement;
    }

    private int dp(int value) { return Presentation.dp(getContext(), value); }
}
