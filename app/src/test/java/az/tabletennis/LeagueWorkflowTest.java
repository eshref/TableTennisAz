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

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okio.Buffer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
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

    @Test public void completedFixtureShowsBothMatchFormatsAndBackReturnsToItsSeasonResults() throws Exception {
        // arrange
        website.put(INDEX_PATH, index());
        website.put(LATEST_PATH, latest());
        website.put(HISTORICAL_PATH, historical());
        website.put(LeagueFixtures.RESULTS_2025, LeagueFixtures.firstResults());
        website.put("/matches/13114", LeagueFixtures.mixedFixtureMatch());

        // act
        openLeagues();

        // assert
        awaitText("XƏZƏR-ŞÜA");

        // act
        clickText(LATEST_SEASON);
        selectSeason(1);

        // assert
        awaitText("SUPERNOVA");

        // act
        openResults();

        // assert
        awaitText("17 Apr. 2025");
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "TƏHSİL", "3–6", "VİTTA")
                .doesNotContain("Qadir İbrahimov");

        // act
        clickText(LeagueFixtures.MIXED_FIXTURE);
        followNavigation();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "TƏHSİL", "3–6", "VİTTA", "Qadir İbrahimov",
                "Marina Kuvayeva", "Nurlan Paşayev\nQadir İbrahimov", "Yaşar Mövlanov\nMarina Kuvayeva",
                "Tək · Turnir", "Qoşalar · Turnir");

        // act
        clickText("17 Apr. 2025 · Nurlan Paşayev / Qadir İbrahimov — Yaşar Mövlanov / Marina Kuvayeva"
                + " · 0-3 · Komanda liqası 2025 · Qoşalar · Turnir");
        followNavigation();

        // assert
        awaitText("Nurlan Paşayev");
        assertThat(visibleText()).contains("Yaşar Mövlanov", "0", "3");
        assertThat(requestTo("/matches/13114")).isEqualTo("/matches/13114");

        // act
        back();
        recreateProductScreen();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "3–6", "Nurlan Paşayev\nQadir İbrahimov");

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa nəticələri", HISTORICAL_SEASON, "TƏHSİL", "3–6", "VİTTA");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "SUPERNOVA");
    }

    @Test public void scoreOnlyFixtureAndStandaloneMatchRemainAvailableInTheSameSeason() throws Exception {
        // arrange
        website.put(INDEX_PATH, index().replace(season(260, HISTORICAL_SEASON, "Finished"),
                season(252, LeagueFixtures.SEASON_2024, "Finished")));
        website.put(LATEST_PATH, latest());
        website.put("/events/252", historical().replace(HISTORICAL_SEASON, LeagueFixtures.SEASON_2024));
        website.put(LeagueFixtures.RESULTS_2024, LeagueFixtures.scoreOnlyAndStandaloneResults());
        website.put("/matches/24101", LeagueFixtures.standaloneMatch());

        // act
        openLeagues();

        // assert
        awaitText("XƏZƏR-ŞÜA");

        // act
        clickText(LATEST_SEASON);
        selectSeason(1);

        // assert
        awaitText("SUPERNOVA");

        // act
        openResults();

        // assert
        awaitText("BTTC N1");
        assertThat(visibleText()).contains(LeagueFixtures.SEASON_2024, "28 Feb. 2024", "5–4", "FAN", "Akif Zeynalov");

        // act
        clickText("28 Feb. 2024 · BTTC N1 5–4 FAN");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("BTTC N1", "5–4", "FAN", "Bu görüş üçün fərdi matçlar dərc edilməyib.")
                .doesNotContain("Akif Zeynalov");

        // act
        back();
        clickText("27 Feb. 2024 · Akif Zeynalov — Əzim Poladxanov · 3-2 · Komanda liqası 2024 · Tək · Turnir");
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("Akif Zeynalov");
        assertThat(visibleText()).contains("Əzim Poladxanov", "3", "2");
        assertThat(requestTo("/matches/24101")).isEqualTo("/matches/24101");

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa nəticələri", LeagueFixtures.SEASON_2024, "5–4", "Akif Zeynalov");
    }

    @Test public void earlierPagesSurviveFailedRefreshAndOfflineReentryWithLastSuccessfulUpdate() throws Exception {
        // arrange
        website.put(INDEX_PATH, index().replace(season(677, LATEST_SEASON, "Finished"), ""));
        website.put(HISTORICAL_PATH, historical());
        String path = LeagueFixtures.RESULTS_2025;
        website.put(path, LeagueFixtures.firstResults());
        website.put(path + "?page=2", LeagueFixtures.secondResults());
        website.put(path + "?page=3", LeagueFixtures.thirdResults());

        // act
        openLeagues();

        // assert
        awaitText("SUPERNOVA");

        // act
        openResults();

        // assert
        awaitText("TƏHSİL");
        String updated = updateTime();

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText("EVEREST");
        assertThat(visibleText()).containsSequence("25 Feb. 2025", "EVEREST", "7–2", "AKM")
                .contains("TƏHSİL", updated).doesNotContain("ZƏFƏR");

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText("ZƏFƏR");
        assertThat(visibleText()).containsSequence("10 Jan. 2025", "ZƏFƏR", "7–2", "BİRLİK")
                .contains("TƏHSİL", "EVEREST", updated)
                .doesNotContain("Daha çox yüklə");
        assertThat(updated).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        website.put(path, LeagueFixtures.firstResults().replace("3-6", "4-5"));
        responses.put(path + "?page=2", () -> new MockResponse().setResponseCode(503));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("3–6", "EVEREST", "ZƏFƏR", updated).doesNotContain("4–5");

        // arrange
        FixtureApplication.online = false;
        restart();

        // act
        clickText("☰");
        clickText("Liqalar");
        followNavigation();
        openResults();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "3–6", "EVEREST", "ZƏFƏR", updated,
                "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");

        // act
        clickText(LeagueFixtures.MIXED_FIXTURE);
        followNavigation();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "3–6", "Qadir İbrahimov", "Nurlan Paşayev\nQadir İbrahimov");
    }

    @Test public void pagingAfterRecreationKeepsTheUpdateTimeOfTheRefreshThatFinishedFirst() throws Exception {
        // arrange
        website.put(INDEX_PATH, index().replace(season(677, LATEST_SEASON, "Finished"), ""));
        website.put(HISTORICAL_PATH, historical());
        String path = LeagueFixtures.RESULTS_2025;
        website.put(path, LeagueFixtures.firstResults());
        website.put(path + "?page=2", LeagueFixtures.secondResults());

        // act
        openLeagues();

        // assert
        awaitText("SUPERNOVA");

        // act
        openResults();

        // assert
        awaitText("3–6");
        String before = updateTime();
        assertThat(before).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));
        var requested = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        responses.put(path, () -> {
            requested.countDown();
            try { release.await(10, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            return new MockResponse().setBody(LeagueFixtures.firstResults().replace("3-6", "4-5"));
        });
        try {
            // act
            activity().findViewById(R.id.refresh).performClick();

            // assert
            assertThat(requested.await(5, TimeUnit.SECONDS)).isTrue();

            // act
            recreateProductScreen();
            clickText("Daha çox yüklə");
        } finally {
            release.countDown();
        }

        // assert
        awaitText("EVEREST");
        assertThat(visibleText()).contains("4–5");
        assertThat(updateTime()).startsWith("Son uğurlu yenilənmə: ").isNotEqualTo(before);
    }

    @Test public void upcomingFixturesShowPublishedTeamsAndStartTimeForTheSelectedSeason() throws Exception {
        // arrange
        website.put(LeagueFixtures.UPCOMING_2025, LeagueFixtures.upcomingFixtures());
        givenHistoricalResults();

        // act
        clickText("Növbəti matçlar");
        followNavigation();

        // assert
        awaitText("FREDOMAX 666");
        assertThat(visibleText()).containsSequence(HISTORICAL_SEASON, "19 Apr. 2025", "SUPERNOVA", "14:30",
                "FREDOMAX 666", "AKM", "EVEREST");

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa nəticələri", HISTORICAL_SEASON, "3–6");
    }

    @Test public void aPublishedEmptyScheduleIsAvailableEvenWhenSeasonResultsFailToLoad() throws Exception {
        // arrange
        website.put(INDEX_PATH, index());
        website.put(LATEST_PATH, latest());
        responses.put(LeagueFixtures.RESULTS_2026, () -> new MockResponse().setResponseCode(503));
        website.put(LeagueFixtures.UPCOMING_2026, LeagueFixtures.emptySchedule());
        openLeagues();
        awaitText("XƏZƏR-ŞÜA");
        openResults();
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");

        // act
        clickText("Növbəti matçlar");
        followNavigation();

        // assert
        awaitText("Planlaşdırılmış matçlar mövcud deyil.");
        assertThat(visibleText()).contains(LATEST_SEASON).doesNotContain("Yenidən cəhd et");
        assertThat(updateTime()).startsWith("Son uğurlu yenilənmə: ");
    }

    @Test public void retrySavesTheScheduleAndAnUnusableRefreshLeavesItAvailableOffline() throws Exception {
        // arrange
        responses.put(LeagueFixtures.UPCOMING_2025, () -> new MockResponse().setResponseCode(503));
        givenHistoricalResults();

        // act
        clickText("Növbəti matçlar");
        followNavigation();

        // assert
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
        assertThat(visibleText()).contains("Yenidən cəhd et").doesNotContain("Planlaşdırılmış matçlar mövcud deyil.");
        assertThat(updateTime()).isEmpty();

        // arrange
        responses.remove(LeagueFixtures.UPCOMING_2025);
        website.put(LeagueFixtures.UPCOMING_2025, LeagueFixtures.upcomingFixtures());

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("14:30");
        String lastSuccessful = updateTime();
        assertThat(lastSuccessful).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));
        website.put(LeagueFixtures.UPCOMING_2025, "<div id='center'><div class='matches-box'></div></div>");

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("SUPERNOVA", "FREDOMAX 666", "14:30", lastSuccessful);

        // arrange
        FixtureApplication.online = false;

        // act
        back();
        clickText("Növbəti matçlar");
        followNavigation();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "SUPERNOVA", "FREDOMAX 666", "14:30", lastSuccessful,
                "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
    }

    @Test public void aboutShowsThePublishedInformationForEachSelectedSeason() throws Exception {
        // arrange
        givenHistoricalStandings();
        clickText("SUPERNOVA");

        // act
        openAbout();

        // assert
        awaitText("Bakı, Tbilisi pr. 12");
        assertThat(visibleText()).contains("Liqa haqqında", HISTORICAL_SEASON)
                .containsSequence("Başlama tarixi", "09.12.2024", "Bitmə tarixi", "19.04.2025", "Oyunçu sayı", "49")
                .containsSequence("Ümumi mükafat", "3000 AZN", "1-ci yer", "1500 AZN", "2-ci yer", "900 AZN",
                        "3-cü yer", "600 AZN")
                .containsSequence("Keçirilmə yeri", "Baku Table Tennis Club", "Bakı, Tbilisi pr. 12");
        assertThat(visibleText()).anySatisfy(text -> assertThat(text)
                .startsWith("Sayca 4-cü olan bu ənənəvi yarış")
                .contains("Həvəskar və Veteran stolüstü tennisçilər icmasının")
                .containsPattern("(?U)töhfədir\\.\\s*\\n+\\s*Bu layihəni")
                .endsWith("Hər bir komandaya uğurlar!"));

        // act
        back();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "Liqa sıralaması", ROSTER_PLAYER);

        // act
        clickText(HISTORICAL_SEASON);
        selectSeason(0);
        awaitText("XƏZƏR-ŞÜA");
        openAbout();

        // assert
        awaitText("12.01.2026");
        assertThat(visibleText()).contains(LATEST_SEASON, "Başlama tarixi", "Oyunçu sayı", "46")
                .doesNotContain("Bitmə tarixi", "Ümumi mükafat", "1-ci yer", "Mövsüm haqqında",
                        "Keçirilmə yeri", "Finished", "Yenidən cəhd et", "Şəkillər");
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void galleryReachesAdditionalPhotosAndBackKeepsTheGalleryAndSeason() throws Exception {
        // arrange
        givenHistoricalStandings();
        website.put(LeagueFixtures.GALLERY_2025, LeagueFixtures.firstGalleryPage());
        website.put(LeagueFixtures.GALLERY_2025 + "?page=2", LeagueFixtures.secondGalleryPage());
        var published = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888);
        published.eraseColor(0xff008577);
        var encoded = new ByteArrayOutputStream();
        published.compress(Bitmap.CompressFormat.PNG, 100, encoded);
        responses.put(LeagueFixtures.LATER_PHOTO, () -> new MockResponse().setHeader("Content-Type", "image/png")
                .setHeader("Cache-Control", "public, max-age=3600").setBody(new Buffer().write(encoded.toByteArray())));
        openAbout();
        awaitText("Bakı, Tbilisi pr. 12");

        // act
        clickText("Şəkillər");
        followNavigation();

        // assert
        awaitText("Daha çox yüklə");
        assertThat(findText(activity().getWindow().getDecorView(), "Şəkil 1")).isNotNull();

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText("Məlumat yeniləndi.");
        assertThat(visibleText()).contains(HISTORICAL_SEASON).doesNotContain("Daha çox yüklə");
        assertThat(findText(activity().getWindow().getDecorView(), "Şəkil 1")).isNotNull();
        assertThat(findText(activity().getWindow().getDecorView(), "Şəkil 3")).isNotNull();

        // act
        clickText("Şəkil 2");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("Şəkil 2", HISTORICAL_SEASON).doesNotContain("Şəkil 1");
        assertThat(requestTo(LeagueFixtures.LATER_PHOTO)).isEqualTo(LeagueFixtures.LATER_PHOTO);
        assertThat(awaitEnlargedPhoto().getPixel(10, 10)).isEqualTo(0xff008577);

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Qalereya", HISTORICAL_SEASON);
        assertThat(findText(activity().getWindow().getDecorView(), "Şəkil 2")).isNotNull();

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa haqqında", HISTORICAL_SEASON, "Bakı, Tbilisi pr. 12", "Şəkillər");

        // arrange
        FixtureApplication.online = false;
        responses.put(LeagueFixtures.LATER_PHOTO, () -> new MockResponse().setResponseCode(503));

        // act
        clickText("Şəkillər");
        followNavigation();
        clickText("Şəkil 2");
        followNavigation();

        // assert
        assertThat(awaitEnlargedPhoto().getPixel(10, 10)).isEqualTo(0xff008577);
    }

    @Test public void savedInformationFromBeforeTheGalleryKeepsItsFactsAndDiscoversInlinePhotosOnline() throws Exception {
        // arrange
        String season = LeagueFixtures.SEASON_2024;
        website.put(INDEX_PATH, index().replace(season(260, HISTORICAL_SEASON, "Finished"),
                season(252, season, "Finished")));
        website.put(LATEST_PATH, latest());
        website.put("/events/252", LeagueFixtures.seasonWithInlinePhotos());
        var application = org.robolectric.RuntimeEnvironment.getApplication();
        try (var input = getClass().getResourceAsStream("/fixtures/legacy-league-about-252");
             var output = application.openFileOutput("saved-league-about-252", android.content.Context.MODE_PRIVATE)) {
            input.transferTo(output);
        }
        openLeagues();
        awaitText("XƏZƏR-ŞÜA");
        clickText(LATEST_SEASON);
        selectSeason(1);
        awaitText("BTTC N1");
        FixtureApplication.online = false;

        // act
        openAbout();

        // assert
        assertThat(visibleText()).contains(season, "19.01.2024", "50",
                "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.").doesNotContain("Şəkillər");

        // arrange
        FixtureApplication.online = true;

        // act
        back();
        openAbout();
        awaitText("Şəkillər");
        clickText("Şəkillər");
        followNavigation();

        // assert
        awaitText(season);
        assertThat(visibleText()).contains("Qalereya").doesNotContain("Daha çox yüklə");
        assertThat(findText(activity().getWindow().getDecorView(), "Şəkil 1")).isNotNull();
    }

    @Test public void aboutRetriesAndKeepsTheLastSuccessfulInformationOffline() throws Exception {
        // arrange
        givenHistoricalStandings();
        responses.put(HISTORICAL_PATH, () -> new MockResponse().setResponseCode(503));

        // act
        openAbout();

        // assert
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
        assertThat(updateTime()).isEmpty();

        // arrange
        responses.remove(HISTORICAL_PATH);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("Bakı, Tbilisi pr. 12");
        String lastSuccessful = updateTime();
        assertThat(lastSuccessful).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(2));
        website.put(HISTORICAL_PATH, index());

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "1500 AZN", "Bakı, Tbilisi pr. 12", lastSuccessful);

        // arrange
        FixtureApplication.online = false;

        // act
        back();
        openAbout();

        // assert
        assertThat(visibleText()).contains(HISTORICAL_SEASON, "1500 AZN", "Bakı, Tbilisi pr. 12", lastSuccessful,
                "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
    }

    @Test public void aboutShowsTheRegulationsWhenThePublishedDescriptionLinksToAnArticle() throws Exception {
        // arrange
        String archivedSeason = "Komanda liqası 2022 #1";
        website.put(INDEX_PATH, index().replace(season(260, HISTORICAL_SEASON, "Finished"),
                season(32, archivedSeason, "Finished")));
        website.put(LATEST_PATH, latest());
        var archivedPage = org.jsoup.Jsoup.parse(historical().replace(HISTORICAL_SEASON, archivedSeason));
        archivedPage.selectFirst(".post-body").html("""
                <p><a href="https://www.tabletennis.az/posts/5"><b>https://www.tabletennis.az/posts/5</b></a><br></p>
                """);
        website.put("/events/32", archivedPage.outerHtml());
        website.put("/posts/5", """
                <div id="center">
                  <div class="divs-header-big">Liqa turnirinin əsasnaməsi</div>
                  <div class="post"><p>1. Turnirin məqsəd və vəzifələri:</p><p>Stolüstü tennisi təbliğ etmək.</p></div>
                </div>
                """);
        openLeagues();
        awaitText("XƏZƏR-ŞÜA");
        clickText(LATEST_SEASON);
        selectSeason(1);
        awaitText("SUPERNOVA");

        // act
        openAbout();

        // assert
        awaitText("Bakı, Tbilisi pr. 12");
        assertThat(visibleText()).contains(archivedSeason).anySatisfy(text -> assertThat(text)
                .startsWith("Liqa turnirinin əsasnaməsi")
                .contains("1. Turnirin məqsəd və vəzifələri:")
                .endsWith("Stolüstü tennisi təbliğ etmək."));
    }

    @Test public void galleryEraCacheDiscoversThePublishedChannelAndBackRestoresTheSeason() throws Exception {
        // arrange
        website.put(INDEX_PATH, LeagueFixtures.indexIncluding2024());
        website.put(LATEST_PATH, latest());
        website.put("/events/252", LeagueFixtures.seasonWithChannel());
        var app = (RankingsApplication) org.robolectric.RuntimeEnvironment.getApplication();
        var information = new LeagueAboutSource.Information("19.01.2024", "", "50", "",
                new ArrayList<>(), "", "", "", new LeagueGallerySource.Publication(new ArrayList<>(), false));
        new SavedDataStore<>(app, "league-about-252", LeagueAboutSource.Information.class)
                .write(new SavedData<>(information, app.clock().millis()));
        openLeagues();
        awaitText(LATEST_SEASON);
        clickText(LATEST_SEASON);
        selectSeason(2);
        awaitText("BTTC N1");
        FixtureApplication.online = false;

        // act
        openAbout();

        // assert
        assertThat(visibleText()).contains("19.01.2024", "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.")
                .doesNotContain("YouTube kanalı");
        assertThat(updateTime()).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        FixtureApplication.online = true;
        back();

        // act
        openAbout();

        // assert
        awaitText("YouTube kanalı");
        assertThat(visibleText()).contains("19.01.2024");

        // act
        clickText("YouTube kanalı");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("Kanal", "https://www.youtube.com/@bakutabletennisclub917");
        android.webkit.WebView browser = activity().findViewById(R.id.league_media_web);
        assertThat(org.robolectric.Shadows.shadowOf(browser).getLastLoadedUrl()).isEqualTo(LeagueFixtures.CHANNEL_2024);

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa haqqında", LeagueFixtures.SEASON_2024, "19.01.2024");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(LeagueFixtures.SEASON_2024, "BTTC N1");
    }

    @Test public void specificVideosOpenThePlayerAndAnUnavailableClipHasAUsableReturn() throws Exception {
        // arrange
        givenHistoricalStandings();
        website.put(HISTORICAL_PATH, LeagueFixtures.seasonWithVideos("missing"));
        openAbout();
        awaitText("09.12.2024");

        // act
        clickText("Videoya bax 1");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("Video", HISTORICAL_SEASON)
                .doesNotContain("Kanal", "Videonu açmaq mümkün olmadı.");
        assertThat(activity().<android.view.View>findViewById(R.id.league_media_web))
                .isInstanceOf(android.webkit.WebView.class);

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa haqqında", HISTORICAL_SEASON, "Videoya bax 2")
                .doesNotContain("Videoya bax 3");

        // act
        clickText("Videoya bax 2");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("Video", HISTORICAL_SEASON, "Videonu açmaq mümkün olmadı.");

        // act
        back();

        // assert
        assertThat(visibleText()).contains("Liqa haqqında", HISTORICAL_SEASON, "Videoya bax 2");
    }

    private void openAbout() throws Exception {
        clickText("Liqa haqqında");
        followNavigation();
    }

    private Bitmap awaitEnlargedPhoto() throws InterruptedException {
        ImageView image = activity().findViewById(R.id.league_photo);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (image.getDrawable() == null && System.nanoTime() < deadline) {
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(20);
        }
        assertThat(image.getDrawable()).isInstanceOf(BitmapDrawable.class);
        return ((BitmapDrawable) image.getDrawable()).getBitmap();
    }

    private void givenHistoricalResults() throws Exception {
        website.put(LeagueFixtures.RESULTS_2025, LeagueFixtures.firstResults());
        givenHistoricalStandings();
        openResults();
        awaitText("3–6");
    }

    private void givenHistoricalStandings() throws Exception {
        website.put(INDEX_PATH, index());
        website.put(LATEST_PATH, latest());
        website.put(HISTORICAL_PATH, historical());
        openLeagues();
        awaitText("XƏZƏR-ŞÜA");
        clickText(LATEST_SEASON);
        selectSeason(1);
        awaitText("SUPERNOVA");
    }

    private void openResults() throws Exception {
        clickText("Nəticələr");
        followNavigation();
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
