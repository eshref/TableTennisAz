package az.tabletennis;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;

final class LeagueFixtureCard extends LinearLayout {
    LeagueFixtureCard(Context context, LeagueResultsSource.TeamFixture fixture, Runnable open) {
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
            setContentDescription(fixture.date() + " · " + fixture.home() + " " + fixture.score() + " " + fixture.away());
        } else {
            setBackground(surface);
        }

        var date = Presentation.label(context, fixture.date(), 13);
        date.setTextColor(context.getColor(R.color.secondary));
        if (open != null) {
            date.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            date.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        addView(date, new LayoutParams(-1, -2));
        var row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        var home = Presentation.label(context, fixture.home(), 16);
        var score = Presentation.label(context, fixture.score(), 20);
        score.setTypeface(null, Typeface.BOLD);
        score.setPadding(dp(8), 0, dp(8), 0);
        var away = Presentation.label(context, fixture.away(), 16);
        away.setGravity(Gravity.END);
        if (open != null) {
            home.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            score.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            away.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        row.addView(home, new LayoutParams(0, -2, 1));
        row.addView(score, new LayoutParams(-2, -2));
        row.addView(away, new LayoutParams(0, -2, 1));
        addView(row, new LayoutParams(-1, -2));
    }

    @Override public CharSequence getAccessibilityClassName() {
        return isClickable() ? android.widget.Button.class.getName() : super.getAccessibilityClassName();
    }

    private int dp(int value) { return Presentation.dp(getContext(), value); }
}
