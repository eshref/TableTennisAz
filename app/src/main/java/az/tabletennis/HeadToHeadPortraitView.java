package az.tabletennis;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import az.tabletennis.HeadToHeadSearch.Player;
import java.util.List;
import java.util.Objects;

/** A display-only portrait for either side of a head-to-head comparison. */
final class HeadToHeadPortraitView extends FrameLayout {
    private final RankingsApplication application;
    private List<Player> players = List.of();
    private String photoUrl;
    private boolean online;

    HeadToHeadPortraitView(Context context) {
        super(context);
        application = (RankingsApplication) context.getApplicationContext();
        setId(android.R.id.icon);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setVisibility(GONE);
    }

    void show(List<Player> players, String photoUrl, boolean online) {
        if (this.players.equals(players) && Objects.equals(this.photoUrl, photoUrl) && this.online == online) return;
        this.players = players;
        this.photoUrl = photoUrl;
        this.online = online;
        setVisibility(players.isEmpty() ? GONE : VISIBLE);
        if (players.isEmpty()) return;

        View portrait = getChildAt(0);
        PlayerPhotos photos = application.photos();
        if (players.size() == 1) {
            PlayerPortraitView single = portrait instanceof PlayerPortraitView existing
                    ? existing : replacePortrait(new PlayerPortraitView(getContext()));
            photos.bindProfile(single, players.get(0).id(), photoUrl, online);
        } else {
            DoublesPortraitView pair = portrait instanceof DoublesPortraitView existing
                    ? existing : replacePortrait(new DoublesPortraitView(getContext()));
            photos.bindProfile(pair.first, players.get(0).id(), null, online);
            photos.bindProfile(pair.second, players.get(1).id(), null, online);
        }
    }

    private <T extends View> T replacePortrait(T portrait) {
        removeAllViews();
        portrait.setId(NO_ID);
        addView(portrait, new LayoutParams(-1, -1));
        return portrait;
    }
}
