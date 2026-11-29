package az.tabletennis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import java.util.concurrent.CompletableFuture;

public final class LeagueGalleryActivity extends SavedScreen<LeagueGallerySource.Gallery> {
    private static final String SEASON_ID = "seasonId";
    private static final String SEASON_NAME = "seasonName";
    private static final String PUBLICATION = "publication";
    private long seasonId;
    private String seasonName;
    private LeagueGallerySource.Publication publication;
    private LeagueGallerySource source;
    private LeaguePhotoView.Loader thumbnails;

    static Intent open(Activity context, long seasonId, String seasonName, LeagueGallerySource.Publication photos) {
        return new Intent(context, LeagueGalleryActivity.class).putExtra(SEASON_ID, seasonId)
                .putExtra(SEASON_NAME, seasonName).putExtra(PUBLICATION, photos);
    }

    @SuppressWarnings("deprecation")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        seasonId = getIntent().getLongExtra(SEASON_ID, 0);
        seasonName = getIntent().getStringExtra(SEASON_NAME);
        if (seasonId <= 0 || seasonName == null
                || !(getIntent().getSerializableExtra(PUBLICATION) instanceof LeagueGallerySource.Publication photos)) {
            finish();
            return;
        }
        publication = photos;
        source = new LeagueGallerySource(application.websiteClient());
        thumbnails = new LeaguePhotoView.Loader(application.leaguePhotoClient(), 384, 3);
        select("league-gallery-" + seasonId, LeagueGallerySource.Gallery.class);
    }

    @Override protected int detailTitle() { return R.string.league_gallery; }

    @Override protected CompletableFuture<SavedData<LeagueGallerySource.Gallery>> request(
            LeagueGallerySource.Gallery previous, boolean more) {
        return fetchFromLatest(latest -> source.load(seasonId, publication, latest, more), more);
    }

    @Override protected void render(LeagueGallerySource.Gallery gallery) {
        content.addView(label(seasonName, 20));
        if (gallery.photos().isEmpty()) content.addView(label(getString(R.string.league_photos_empty), 16));
        for (int start = 0; start < gallery.photos().size(); start += 2) {
            var row = new LinearLayout(this);
            for (int index = start; index < Math.min(start + 2, gallery.photos().size()); index++) {
                var photo = gallery.photos().get(index);
                String title = getString(R.string.league_photo_number, index + 1);
                var tile = new LeaguePhotoView(this, thumbnails, photo.thumbnail(), application.isOnline(), true);
                tile.setContentDescription(title);
                tile.setOnClickListener(view -> startActivity(LeaguePhotoActivity.open(this, seasonName, title, photo.large())));
                tile.setFocusable(true);
                var layout = new LinearLayout.LayoutParams(0, dp(144), 1);
                layout.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(tile, layout);
            }
            if (row.getChildCount() == 1) row.setWeightSum(2);
            content.addView(row);
        }
        if (gallery.nextPage() != 0) {
            var more = button(getString(R.string.load_more), () -> refresh(true));
            more.setEnabled(application.isOnline() && !isLoading());
            content.addView(more);
        }
    }

    @Override protected void onDestroy() {
        if (thumbnails != null) thumbnails.close();
        super.onDestroy();
    }
}
