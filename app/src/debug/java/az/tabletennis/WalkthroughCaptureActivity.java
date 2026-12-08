package az.tabletennis;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;

/** Opens fixed, public examples for capture on the temporary workflow branch. */
public final class WalkthroughCaptureActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String destination = getIntent().getStringExtra("destination");
        if ("clipboard-name".equals(destination)) {
            String name = getIntent().getStringExtra("name");
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard != null && name != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("Walkthrough search", name));
            }
            finish();
            return;
        }
        Intent target = destination == null ? null : switch (destination) {
            case "singles-final" -> new Intent(this, MatchActivity.class).putExtra("matchId", 30837L);
            case "doubles-final" -> new Intent(this, MatchActivity.class).putExtra("matchId", 30405L);
            case "singles-event" -> TournamentResultsActivity.open(this, 938, "Ping Pong Club Şəxsi Reytinq Turniri");
            case "doubles-event" -> TournamentResultsActivity.open(this, 925, "Ping Pong Club Qoşa Reytinq Turniri");
            case "singles-profile" -> new Intent(this, ProfileActivity.class).putExtra("playerId", 13L);
            case "doubles-profile" -> new Intent(this, PairResultsActivity.class).putExtra("pairId", 584L);
            default -> null;
        };
        if (target != null) startActivity(target);
        finish();
    }
}
