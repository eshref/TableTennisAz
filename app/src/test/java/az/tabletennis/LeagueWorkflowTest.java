package az.tabletennis;

import static az.tabletennis.LeagueFixtures.HISTORICAL_PATH;
import static az.tabletennis.LeagueFixtures.HISTORICAL_SEASON;
import static az.tabletennis.LeagueFixtures.INDEX_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_SEASON;
import static az.tabletennis.LeagueFixtures.ROSTER_PLAYER;
import static az.tabletennis.LeagueFixtures.historical;
import static az.tabletennis.LeagueFixtures.index;
import static az.tabletennis.LeagueFixtures.latest;
import static az.tabletennis.LeagueFixtures.season;
import static az.tabletennis.LeagueFixtures.standings;
import static org.assertj.core.api.Assertions.assertThat;

import android.widget.ListView;
import android.widget.TextView;
import java.time.Clock;
import java.time.Duration;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, application = RankingsUiScenario.FixtureApplication.class)
public class LeagueWorkflowTest extends ProductUiScenario {
    @Test public void newestFinishedSeasonOpensAndTiedStandingsKeepPublishedOrderAfterSwitching() throws Exception {
        // arrange
        website.put(INDEX_PATH, index());
        website.put(LATEST_PATH, latest());
        website.put(HISTORICAL_PATH, historical());

        // act
        openLeagues();

        // assert
        awaitText("XƏZƏR-ŞÜA");
        assertThat(visibleText()).contains(LATEST_SEASON, "Finished").doesNotContain("SUPERNOVA");

        // act
        clickText(LATEST_SEASON);

        // assert
        ListView options = seasonOptions();
        assertThat(options.getAdapter().getCount()).isEqualTo(2);
        assertThat(options.getAdapter().getItem(0)).isEqualTo(LATEST_SEASON);
        assertThat(options.getAdapter().getItem(1)).isEqualTo(HISTORICAL_SEASON);

        // act
        selectSeason(1);

        // assert
        awaitText("FREDOMAX 666");
        assertThat(visibleText()).containsSequence("SUPERNOVA", "15", "5", "5", "49", "41",
                "FREDOMAX 666", "15", "5", "5", "46", "44")
                .contains(HISTORICAL_SEASON, "Finished").doesNotContain("XƏZƏR-ŞÜA", "#", "Yeri", ROSTER_PLAYER);
    }

    @Test public void newestInProgressSeasonWinsOverFinishedSeasonsAndRosterReturnsFromPlayerProfile() throws Exception {
        // arrange
        String newestInProgress = "League 2025 · Spring";
        String olderInProgress = "League 2024 · Autumn";
        website.put(INDEX_PATH, index(season(288, newestInProgress, "In progress"),
                season(278, olderInProgress, "In progress")));
        website.put("/events/288", standings(newestInProgress));
        website.put(LATEST_PATH, latest());
        website.put(HISTORICAL_PATH, historical());
        prepareProfile(74, ROSTER_PLAYER);

        // act
        openLeagues();

        // assert
        awaitText("Sıralama hələ dərc edilməyib.");
        assertThat(visibleText()).contains(newestInProgress, "In progress");

        // act
        clickText(newestInProgress);

        // assert
        ListView options = seasonOptions();
        assertThat(options.getAdapter().getCount()).isEqualTo(4);
        assertThat(options.getAdapter().getItem(1)).isEqualTo(HISTORICAL_SEASON);
        assertThat(options.getAdapter().getItem(2)).isEqualTo(newestInProgress);
        assertThat(options.getAdapter().getItem(3)).isEqualTo(olderInProgress);

        // act
        selectSeason(1);

        // assert
        awaitText("SUPERNOVA");

        // act
        clickText("SUPERNOVA");

        // assert
        assertThat(visibleText()).contains(ROSTER_PLAYER, "Şərmin Şirinova").doesNotContain("Elçin Mustafayev");
        assertThat(findText(activity().getWindow().getDecorView(), "Şərmin Şirinova").isClickable()).isFalse();

        // act
        clickText(ROSTER_PLAYER);
        followNavigation();

        // assert
        awaitText(ROSTER_PLAYER);
        assertThat(((TextView) activity().findViewById(R.id.profile_name)).getText().toString()).isEqualTo(ROSTER_PLAYER);
        assertThat(requestTo("/players/74")).isEqualTo("/players/74");

        // act
        back();
        recreateProductScreen();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, ROSTER_PLAYER, "Şərmin Şirinova");

        // act
        clickText("SUPERNOVA");

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "SUPERNOVA").doesNotContain(ROSTER_PLAYER);
    }

    @Test public void failedFirstLoadCanRetryAndFailedRefreshKeepsEachSeasonOfflineWithItsOwnTimestamp() throws Exception {
        // arrange
        website.put(INDEX_PATH, index());
        website.put(LATEST_PATH, latest());
        website.put(HISTORICAL_PATH, historical());
        responses.put(LATEST_PATH, () -> new MockResponse().setResponseCode(503));

        // act
        openLeagues();

        // assert
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
        assertThat(updateTime()).isEmpty();
        assertThat(activity().findViewById(R.id.refresh).isEnabled()).isTrue();

        // arrange
        responses.remove(LATEST_PATH);

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("XƏZƏR-ŞÜA");
        String latest = updateTime();
        assertThat(latest).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));
        website.put(INDEX_PATH, index().replace(season(260, HISTORICAL_SEASON, "Finished"),
                season(260, HISTORICAL_SEASON, "In progress")));

        // act
        clickText(LATEST_SEASON);
        selectSeason(1);

        // assert
        awaitText("SUPERNOVA");
        String historical = updateTime();
        assertThat(historical).startsWith("Son uğurlu yenilənmə: ").isNotEqualTo(latest);
        assertThat(visibleText()).contains("In progress");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));
        website.put(HISTORICAL_PATH, standings(HISTORICAL_SEASON));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("SUPERNOVA", "FREDOMAX 666", historical);

        // arrange
        back();
        FixtureApplication.online = false;

        // act
        clickText("☰");
        clickText("Liqalar");
        followNavigation();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "SUPERNOVA", historical,
                "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");

        // act
        clickText(HISTORICAL_SEASON);
        selectSeason(0);

        // assert
        assertThat(visibleText()).contains(LATEST_SEASON, "XƏZƏR-ŞÜA", latest).doesNotContain(historical, "SUPERNOVA");
        assertThat(activity().findViewById(R.id.refresh).isEnabled()).isFalse();
    }

    private void openLeagues() throws Exception {
        openScreen();
        clickText("☰");
        clickText("Liqalar");
        followNavigation();
    }

    private ListView seasonOptions() {
        return ShadowAlertDialog.getLatestAlertDialog().getListView();
    }

    private void selectSeason(int position) {
        ListView options = seasonOptions();
        options.performItemClick(null, position, options.getItemIdAtPosition(position));
    }

    private String updateTime() {
        return ((TextView) activity().findViewById(R.id.updated)).getText().toString();
    }
}
