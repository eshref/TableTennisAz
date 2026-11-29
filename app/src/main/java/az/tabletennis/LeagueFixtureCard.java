package az.tabletennis;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;

final class LeagueFixtureCard extends LinearLayout {
    LeagueFixtureCard(Context context, LeagueResultsSource.TeamFixture fixture, Runnable open) {
        this(context, fixture.date(), fixture.home(), fixture.score(), fixture.away(), open);
    }

    LeagueFixtureCard(Context context, LeagueUpcomingSource.Fixture fixture) {
        this(context, fixture.date(), fixture.home(), fixture.time(), fixture.away(), null);
    }

    private LeagueFixtureCard(Context context, String date, String home, String middle, String away, Runnable open) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(6), dp(12), dp(6));
        LayoutParams spacing = new LayoutParams(-1, -2);
        spacing.bottomMargin = dp(10);
        setLayoutParams(spacing);
        var surface = Presentation.shape(context, R.color.surface);
        surface.setStroke(dp(1), context.getColor(R.color.line));
        if (open != null) {
            setBackground(new RippleDrawable(ColorStateList.valueOf(context.getColor(R.color.soft)), surface, null));
            setFocusable(true);
            setOnClickListener(view -> open.run());
            setContentDescription(date + " · " + home + " " + middle + " " + away);
        } else {
            setBackground(surface);
        }

        if (!date.isEmpty()) {
            var dateLabel = Presentation.label(context, date, 13);
            dateLabel.setTextColor(context.getColor(R.color.secondary));
            if (open != null) {
                dateLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
                setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
                dateLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            addView(dateLabel, new LayoutParams(-1, -2));
        }
        var row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        var homeLabel = Presentation.label(context, home, 16);
        var middleLabel = Presentation.label(context, middle, 20);
        middleLabel.setTypeface(null, Typeface.BOLD);
        middleLabel.setPadding(dp(8), 0, dp(8), 0);
        var awayLabel = Presentation.label(context, away, 16);
        awayLabel.setGravity(Gravity.END);
        if (open != null) {
            homeLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            middleLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            awayLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        row.addView(homeLabel, new LayoutParams(0, -2, 1));
        if (!middle.isEmpty()) row.addView(middleLabel, new LayoutParams(-2, -2));
        row.addView(awayLabel, new LayoutParams(0, -2, 1));
        addView(row, new LayoutParams(-1, -2));
    }

    @Override public CharSequence getAccessibilityClassName() {
        return isClickable() ? android.widget.Button.class.getName() : super.getAccessibilityClassName();
    }

    private int dp(int value) { return Presentation.dp(getContext(), value); }
}
