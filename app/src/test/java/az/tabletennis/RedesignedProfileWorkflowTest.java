package az.tabletennis;

import static az.tabletennis.AmateurProfileFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.time.Clock;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class RedesignedProfileWorkflowTest extends ProductUiScenario {
    @Test public void searchOpensTheRedesignedProfileAndSavesOnlyUsableResults() throws Exception {
        // arrange
        website.put("/players?level=amateur&scope=all", AMATEURS);
        website.put("/players?level=pro&scope=all", PROFESSIONALS);
        website.put("/players/12", profile(12, PLAYER));
        website.put("/players/11", profile(11, OPPONENT));
        website.put("/matches/results/player/11", EMPTY_HISTORY);
        website.put("/api/getPlayerPoints?id=12", "[{\"day\":\"31.12\",\"point\":435.55}]");
        website.put("/matches/601", TEAM_DETAIL);
        website.put("/matches/603", TEAM_DETAIL.replace("/players/12", "/players/99"));
        String incompleteHistory = PublishedResultsFixtures.page("", "");
        website.put(HISTORY, incompleteHistory);

        // act
        openScreen();

        // assert
        awaitText(RANKING_ROW);

        // act
        activity().<EditText>findViewById(R.id.search).setText("ilqar");
        shadowOf(Looper.getMainLooper()).idle();
        clickText(RANKING_ROW);
        followNavigation();

        // assert
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
        assertThat(updated()).isEmpty();
        assertThat(activity().findViewById(R.id.retry).isShown()).isTrue();

        // arrange
        website.put(HISTORY, PROFILE_HISTORY);
        website.put(OLDER_HISTORY, PROFILE_OLDER_HISTORY);

        // act
        activity().findViewById(R.id.retry).performClick();

        // assert
        awaitText(TEAM_MATCH);
        assertThat(visibleText()).contains(PLAYER, "800.75 xal", "#2", FIRST_MATCH)
                .noneMatch(text -> text.contains("Eyni ada rəqib") || text.contains("Başqa oyunçu") || text.contains("XƏZƏR-ŞÜA"));
        String initialUpdate = updated();
        assertThat(initialUpdate).startsWith("Son uğurlu yenilənmə: ");

        // act
        activity().findViewById(R.id.profile_history_action).performClick();
        followNavigation();

        // assert
        awaitText("31.12 — 435.55 xal");

        // act
        back();
        activity().findViewById(R.id.match_history_more).performClick();

        // assert
        awaitText(OLDER_MATCH);
        assertThat(visibleText()).contains(FIRST_MATCH, TEAM_MATCH, initialUpdate);
        assertThat(activity().<View>findViewById(R.id.match_history_more)).isNull();

        // act
        clickText(TEAM_MATCH);
        followNavigation();

        // assert
        awaitText(OPPONENT);
        assertThat(activity().<TextView>findViewById(R.id.match_score_left).getText()).hasToString("3");
        assertThat(activity().<TextView>findViewById(R.id.match_score_right).getText()).hasToString("1");

        // act
        clickText(OPPONENT);
        followNavigation();

        // assert
        awaitText(OPPONENT);
        assertThat(visibleText()).contains("950 xal", "Mövqe mövcud deyil", "Matç tarixçəsi yoxdur.");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(2));

        // act
        back();
        back();
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Məlumat yeniləndi.");
        String refreshed = updated();
        assertThat(refreshed).startsWith("Son uğurlu yenilənmə: ").isNotEqualTo(initialUpdate);
        assertThat(visibleText()).contains(FIRST_MATCH, TEAM_MATCH, OLDER_MATCH);

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(2));
        website.put("/players?level=amateur&scope=all", AMATEURS.replace("800.75", "810.75"));
        website.put(OLDER_HISTORY, PROFILE_OLDER_HISTORY.replace(PLAYER, "Başqa oyunçu"));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("800.75 xal", FIRST_MATCH, TEAM_MATCH, OLDER_MATCH, refreshed);

        // arrange
        FixtureApplication.online = false;
        server.shutdown();

        // act
        restart();

        // assert
        awaitText(RANKING_ROW);

        // act
        clickText(RANKING_ROW);
        followNavigation();

        // assert
        assertThat(visibleText()).contains(PLAYER, "800.75 xal", "#2", TEAM_MATCH, OLDER_MATCH, refreshed);
    }

    private String updated() { return activity().<TextView>findViewById(R.id.updated).getText().toString(); }
}
