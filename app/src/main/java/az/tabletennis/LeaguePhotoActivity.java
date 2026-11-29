package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import androidx.core.view.ViewCompat;

public final class LeaguePhotoActivity extends Activity {
    private LeaguePhotoView.Loader photos;

    static Intent open(Activity context, String season, String title, String path) {
        return new Intent(context, LeaguePhotoActivity.class).putExtra("season", season)
                .putExtra("title", title).putExtra("path", path);
    }

    @SuppressWarnings("deprecation")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String season = getIntent().getStringExtra("season");
        String number = getIntent().getStringExtra("title");
        if (season == null || number == null) {
            finish();
            return;
        }
        Presentation.systemBars(this);
        var root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background));
        int padding = Presentation.dp(this, 16);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(padding + insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    padding + insets.getSystemWindowInsetRight(), padding + insets.getSystemWindowInsetBottom());
            return insets;
        });

        var toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        var back = new Button(this);
        Presentation.action(back);
        back.setText("‹");
        back.setTextSize(28);
        back.setContentDescription(getString(R.string.back));
        back.setPadding(0, 0, 0, 0);
        back.setOnClickListener(view -> finish());
        toolbar.addView(back, new LinearLayout.LayoutParams(Presentation.dp(this, 48), -2));
        var title = Presentation.label(this, number, 22);
        ViewCompat.setAccessibilityHeading(title, true);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(toolbar);
        root.addView(Presentation.label(this, season, 18));

        var application = (RankingsApplication) getApplication();
        photos = new LeaguePhotoView.Loader(application.leaguePhotoClient(), 1600, 1);
        var photo = new LeaguePhotoView(this, photos, getIntent().getStringExtra("path"), application.isOnline(), false);
        root.addView(photo, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onDestroy() {
        if (photos != null) photos.close();
        super.onDestroy();
    }
}
