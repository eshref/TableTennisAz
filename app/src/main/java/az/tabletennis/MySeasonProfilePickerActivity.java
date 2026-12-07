package az.tabletennis;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.util.List;

public final class MySeasonProfilePickerActivity extends Activity {
    private RankingsApplication application;
    private EditText query;
    private Button search;
    private TextView status;
    private LinearLayout results;

    static Intent openShortcut(Context context) {
        SharedPreferences choice = profileChoice(context);
        long id = choice.getLong("playerId", 0);
        if (id <= 0) return openPicker(context);
        return SinglesSeasonActivity.open(context, id, choice.getString("playerName", null),
                choice.getString("photoUrl", null), true);
    }

    static Intent openPicker(Context context) {
        return new Intent(context, MySeasonProfilePickerActivity.class);
    }

    private static SharedPreferences profileChoice(Context context) {
        return context.getSharedPreferences("my-season-profile", MODE_PRIVATE);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        application = (RankingsApplication) getApplication();
        Presentation.systemBars(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background));
        root.setFocusableInTouchMode(true);
        int padding = Presentation.dp(this, 16);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(padding + insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    padding + insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.addView(Presentation.detailToolbar(this, getString(R.string.my_season_choose_profile)));

        LinearLayout form = new LinearLayout(this);
        form.setGravity(Gravity.CENTER_VERTICAL);
        query = new EditText(this);
        query.setId(R.id.search);
        query.setHint(R.string.search_hint);
        query.setSingleLine(true);
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            searchProfiles();
            return true;
        });
        form.addView(query, new LinearLayout.LayoutParams(0, -2, 1));
        search = new Button(this);
        search.setText(R.string.head_to_head_search);
        Presentation.action(search);
        search.setOnClickListener(view -> searchProfiles());
        form.addView(search);
        root.addView(form);

        status = Presentation.label(this, "", 14);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(View.GONE);
        root.addView(status);
        ScrollView scroll = new ScrollView(this);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestFocus();
    }

    private void searchProfiles() {
        if (!search.isEnabled()) return;
        String name = query.getText().toString().trim();
        results.removeAllViews();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(), 0);
        if (name.codePointCount(0, name.length()) < 3) {
            showStatus(R.string.head_to_head_short_query);
            return;
        }
        if (!application.isOnline()) {
            showStatus(R.string.head_to_head_directory_failed);
            return;
        }
        showStatus(R.string.data_loading);
        search.setEnabled(false);
        query.setEnabled(false);
        application.rankingsWorker.execute(() -> {
            try {
                var profiles = new HeadToHeadSearch(application.websiteClient()).findPlayers(name);
                runOnUiThread(() -> showProfiles(profiles));
            } catch (IOException failure) {
                runOnUiThread(() -> showProfiles(null));
            }
        });
    }

    private void showProfiles(List<HeadToHeadSearch.Suggestion> profiles) {
        if (isFinishing() || isDestroyed()) return;
        search.setEnabled(true);
        query.setEnabled(true);
        if (profiles == null || profiles.isEmpty()) {
            showStatus(profiles == null ? R.string.head_to_head_directory_failed : R.string.no_matches);
            return;
        }
        status.setVisibility(View.GONE);
        for (var profile : profiles) {
            var player = profile.player();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(Presentation.dp(this, 8), 0, 0, 0);
            row.setBackground(Presentation.shape(this, R.color.surface));
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            PlayerPortraitView portrait = new PlayerPortraitView(this);
            portrait.setId(android.R.id.icon);
            portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int size = Presentation.dp(this, 36);
            var photo = new LinearLayout.LayoutParams(size, size);
            photo.setMarginEnd(Presentation.dp(this, 10));
            row.addView(portrait, photo);
            application.photos().bindProfile(portrait, player.id(), profile.photoUrl(), application.isOnline());

            Button choice = new Button(this);
            choice.setText(profile.hasNamesake(profiles)
                    ? getString(R.string.head_to_head_named_profile, player.name(), player.id()) : player.name());
            choice.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            choice.setPaddingRelative(0, Presentation.dp(this, 6), Presentation.dp(this, 12), Presentation.dp(this, 6));
            Presentation.action(choice);
            choice.setOnClickListener(view -> chooseProfile(profile));
            row.setOnClickListener(view -> choice.performClick());
            row.setFocusable(false);
            row.addView(choice, new LinearLayout.LayoutParams(0, -2, 1));
            results.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void showStatus(int message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private void chooseProfile(HeadToHeadSearch.Suggestion profile) {
        var player = profile.player();
        profileChoice(this).edit().putLong("playerId", player.id()).putString("playerName", player.name())
                .putString("photoUrl", profile.photoUrl()).apply();
        // Replace the previous shortcut recap when changing profiles so Back returns to the main screen.
        startActivity(SinglesSeasonActivity.open(this, player.id(), player.name(), profile.photoUrl(), true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }
}
