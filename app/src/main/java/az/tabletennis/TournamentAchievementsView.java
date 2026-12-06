package az.tabletennis;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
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
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("az"));

    private final Consumer<TournamentAchievements.Entry> open;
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
        setOrientation(VERTICAL);
        setPadding(0, dp(22), 0, dp(12));

        TextView title = Presentation.label(context, context.getString(R.string.tournament_achievements), 20);
        title.setTypeface(null, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(title, true);
        addView(title);

        rows = new LinearLayout(context);
        rows.setOrientation(VERTICAL);
        addView(rows, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        note = Presentation.label(context, "", 14);
        note.setTextColor(context.getColor(R.color.secondary));
        addView(note);

        more = new Button(context);
        more.setId(R.id.achievements_more);
        more.setText(R.string.load_more);
        Presentation.action(more);
        more.setOnClickListener(view -> {
            browsing = true;
            revealed = Math.min(entries.size(), revealed + NEXT_PAGE_SIZE);
            appendRows();
        });
        addView(more, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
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

    void bind(TournamentAchievements achievements) {
        // Keep the browsed rows in place if the catalogue changes before Back.
        if (browsing) return;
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
    }

    private void appendRows() {
        int end = Math.min(revealed, entries.size());
        for (int index = rows.getChildCount(); index < end; index++) {
            LayoutParams spacing = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            spacing.bottomMargin = dp(6);
            rows.addView(row(entries.get(index)), spacing);
        }
        more.setVisibility(end < entries.size() ? VISIBLE : GONE);
    }

    private LinearLayout row(TournamentAchievements.Entry entry) {
        Context context = getContext();
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(context.getColor(R.color.line)),
                Presentation.shape(context, R.color.surface), null));

        int placementResource;
        int fill;
        int ink;
        switch (entry.medal()) {
            case GOLD -> {
                placementResource = R.string.achievement_first_place;
                fill = R.color.podium_gold;
                ink = R.color.podium_on_gold;
            }
            case SILVER -> {
                placementResource = R.string.achievement_second_place;
                fill = R.color.podium_silver;
                ink = R.color.podium_on_silver;
            }
            default -> {
                placementResource = R.string.achievement_third_place;
                fill = R.color.podium_bronze;
                ink = R.color.podium_on_bronze;
            }
        }
        TextView numeral = Presentation.label(context, Integer.toString(entry.medal().place), 17);
        numeral.setId(R.id.achievement_medal);
        numeral.setGravity(Gravity.CENTER);
        numeral.setMinWidth(dp(34));
        numeral.setMinHeight(dp(34));
        numeral.setPadding(dp(6), 0, dp(6), 0);
        numeral.setTypeface(null, Typeface.BOLD);
        numeral.setTextColor(context.getColor(ink));
        numeral.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        GradientDrawable medal = new GradientDrawable();
        medal.setShape(GradientDrawable.OVAL);
        medal.setColor(context.getColor(fill));
        numeral.setBackground(medal);
        LayoutParams medalSpacing = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        medalSpacing.setMarginEnd(dp(12));
        row.addView(numeral, medalSpacing);

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(VERTICAL);
        info.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView name = Presentation.label(context, entry.name(), 16);
        name.setTypeface(null, Typeface.BOLD);
        name.setPadding(0, 0, 0, 0);
        info.addView(name);
        String announcement = context.getString(placementResource) + ", " + entry.name();
        if (entry.date() != null) {
            String date = DATE.format(entry.date());
            TextView when = Presentation.label(context, date, 13);
            when.setPadding(0, dp(2), 0, 0);
            when.setTextColor(context.getColor(R.color.secondary));
            info.addView(when);
            announcement += ", " + date;
        }
        row.addView(info, new LayoutParams(0, WRAP_CONTENT, 1));
        row.setContentDescription(announcement);
        row.setFocusable(true);
        row.setOnClickListener(view -> {
            browsing = true;
            open.accept(entry);
        });
        return row;
    }

    private int dp(int value) { return Presentation.dp(getContext(), value); }
}
