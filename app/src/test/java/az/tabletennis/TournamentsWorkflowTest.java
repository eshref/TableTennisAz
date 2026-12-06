package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.robolectric.Shadows.shadowOf;

import android.app.NotificationManager;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import androidx.core.view.ViewCompat;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.messaging.RemoteMessage;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 36}, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class TournamentsWorkflowTest extends ProductUiScenario {
    private static final String CATALOGUE = "/tournaments-v1.json";
    private static final String NEWER = "Bakı Şəxsi Kuboku 2026";
    private static final String OLDER = "Bakı Şəxsi Kuboku 2025";
    private static final String OTHER = "Gəncə Kuboku";
    private static final String DOUBLES = "Bakı Qoşa Kuboku 2026";
    private static final String OLDER_DOUBLES = "Bakı Qoşa Kuboku 2025";
    private static final String MATCH = "14 Nov. 2026 · Kubok A — Kubok B · 3-0 · " + NEWER + " · Tək · Turnir · Final";
    private static final String UNSTAGED_MATCH = "18 Nov. 2026 · Səhifə 2 A — Səhifə 2 B · 3-2 · " + NEWER + " · Tək · Turnir";
    private static final String DOUBLES_MATCH = "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
            + "Şəms Quliyeva / Işıl Əliyeva · 3-2 · " + DOUBLES + " · Qoşalar · Turnir · Final";
    private static final String DOUBLES_SEMIFINAL = "16 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
            + "Şəms Quliyeva / Işıl Əliyeva · 3-1 · " + DOUBLES + " · Qoşalar · Turnir · 1/2";
    private static final String SINGLES_RESULTS = "/matches/results/event/901";
    private static final String SINGLES_PAGE_TWO = SINGLES_RESULTS + "?page=2";
    private static final String DOUBLES_RESULTS = "/matches/results/event/905";
    private static final String DOUBLES_PAGE_TWO = DOUBLES_RESULTS + "?page=2";
    private static final String LOADING = "Məlumat yüklənir…";
    private static final String INCOMPLETE = "Saxlanmış turnir nəticələri tam deyil.";
    private static final String OFFLINE_SAVED = "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.";
    private static final String MENU_DOT = "Əsas menyunu aç, yeni turnirlər var";
    private static final String SINGLES_DOT = "Şəxsi turnirlər, yeni turnirlər var";
    private static final String DOUBLES_DOT = "Qoşa turnirlər, yeni turnirlər var";

    public static class AlertFixtureApplication extends FixtureApplication {
        @Override protected TournamentAlerts.Topic tournamentAlertTopic() {
            return subscribe -> Tasks.forResult(null);
        }
    }

    @Test @Config(sdk = {26, 36}, application = AlertFixtureApplication.class)
    public void foregroundAlertChecksTheRecentCatalogueFromRankingsAndUpdatesAVisibleListWithoutFocus() throws Exception {
        // arrange
        var application = (AlertFixtureApplication) RuntimeEnvironment.getApplication();
        String saved = tournament(907, OLDER_DOUBLES, "doubles");
        givenRecentCatalogue(application, "\"907\":100", saved);
        openScreen();
        givenAlertSubscription(application);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(1));
        var service = Robolectric.buildService(TournamentMessagingService.class).create();
        publishCatalogue("\"907\":100,\"905\":200", saved, tournament(905, DOUBLES, "doubles"));
        var release = new CountDownLatch(1);
        responses.put(CATALOGUE, () -> afterRelease(release, new MockResponse().setBody(website.get(CATALOGUE))));

        try {
            // act
            CompletableFuture.runAsync(() -> service.get().onMessageReceived(alert(905, DOUBLES)))
                    .get(3, TimeUnit.SECONDS);
            shadowOf(Looper.getMainLooper()).idle();

            // assert
            var notifications = application.getSystemService(NotificationManager.class);
            assertThat(notifications.getActiveNotifications()).singleElement()
                    .satisfies(alert -> assertThat(alert.getTag()).isEqualTo("905"));
            assertCatalogueRequest();

            // act
            try (var list = Robolectric.buildActivity(DoublesTournamentsActivity.class).setup().visible()) {
                // An unfocused split-screen activity can remain visible on Android 8 and 9.
                list.pause();
                View root = list.get().getWindow().getDecorView();
                release.countDown();

                // assert
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
                do {
                    shadowOf(Looper.getMainLooper()).idle();
                    layoutTournamentList(root);
                    if (findText(root, DOUBLES) != null) break;
                    Thread.sleep(20);
                } while (System.nanoTime() < deadline);
                assertThat(findText(root, DOUBLES)).isNotNull();
            }
        } finally {
            release.countDown();
            service.destroy();
        }
    }

    @Test @Config(sdk = {26, 36}, application = AlertFixtureApplication.class)
    public void openingTheDoublesListOnlineRetriesAnAlertDeferredOffline() throws Exception {
        // arrange
        var application = (AlertFixtureApplication) RuntimeEnvironment.getApplication();
        String saved = tournament(907, OLDER_DOUBLES, "doubles");
        givenRecentCatalogue(application, "\"907\":100", saved);
        openScreen();
        givenAlertSubscription(application);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(1));
        var service = Robolectric.buildService(TournamentMessagingService.class).create();
        var notifications = application.getSystemService(NotificationManager.class);

        try {
            // act
            service.get().onMessageReceived(alert(907, OLDER_DOUBLES));
            shadowOf(Looper.getMainLooper()).idle();

            // assert
            assertThat(notifications.getActiveNotifications()).extracting(entry -> entry.getTag()).containsExactly("907");
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();

            // arrange
            FixtureApplication.online = false;

            // act
            service.get().onMessageReceived(alert(905, DOUBLES));
            shadowOf(Looper.getMainLooper()).idle();
            openTournamentList("Qoşa turnirlər");
            layoutTournamentList();

            // assert
            assertThat(notifications.getActiveNotifications()).extracting(entry -> entry.getTag())
                    .containsExactlyInAnyOrder("905", "907");
            assertThat(visibleText()).contains(OLDER_DOUBLES, OFFLINE_SAVED).doesNotContain(DOUBLES);
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();

            // arrange
            FixtureApplication.online = true;
            publishCatalogue("\"907\":100,\"905\":200", saved, tournament(905, DOUBLES, "doubles"));

            // act
            back();
            openTournamentList("Qoşa turnirlər");

            // assert
            assertCatalogueRequest();
            awaitText(DOUBLES);
            assertThat(visibleText()).contains(OLDER_DOUBLES);

            // act
            back();
            openTournamentList("Qoşa turnirlər");

            // assert
            layoutTournamentList();
            assertThat(visibleText()).contains(DOUBLES, OLDER_DOUBLES);
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();
        } finally {
            service.destroy();
        }
    }

    private void givenRecentCatalogue(RankingsApplication application, String index, String... tournaments) throws Exception {
        publishCatalogue(index, tournaments);
        var recent = TournamentCatalogue.parse(website.get(CATALOGUE)).withDeviceHistory(null);
        new SavedDataStore<>(application, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class)
                .write(new SavedData<>(recent, application.clock().millis()));
    }

    private void givenAlertSubscription(RankingsApplication application) {
        var subscription = application.tournamentAlerts().enable();
        shadowOf(Looper.getMainLooper()).idle();
        if (!subscription.getResult()) throw new IllegalStateException("Alert subscription failed");
    }

    @Test @Config(sdk = {26, 36}, application = AlertFixtureApplication.class)
    public void failedCatalogueChecksKeepTheSavedCardsAndRetryOnListOpenAndForeground() throws Exception {
        // arrange
        var application = (AlertFixtureApplication) RuntimeEnvironment.getApplication();
        String saved = tournament(900, OLDER, "singles");
        givenRecentCatalogue(application, "\"900\":100", saved);
        openScreen();
        givenAlertSubscription(application);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(1));
        FixtureApplication.online = false;
        responses.put(CATALOGUE, () -> new MockResponse().setResponseCode(503));
        var service = Robolectric.buildService(TournamentMessagingService.class).create();
        String failure = "Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.";
        var release = new CountDownLatch(1);

        try {
            service.get().onMessageReceived(alert(901, NEWER));
            shadowOf(Looper.getMainLooper()).idle();

            // arrange
            FixtureApplication.online = true;

            // act
            openSingles();

            // assert
            assertCatalogueRequest();
            awaitText(failure);
            layoutTournamentList();
            assertThat(visibleText()).contains(OLDER).doesNotContain(NEWER);

            // act
            back();
            openSingles();

            // assert
            assertCatalogueRequest();
            awaitText(failure);
            layoutTournamentList();
            assertThat(visibleText()).contains(OLDER).doesNotContain(NEWER);

            // arrange
            publishCatalogue("\"900\":100,\"901\":200", saved, tournament(901, NEWER, "singles"));
            responses.put(CATALOGUE, () -> afterRelease(release, new MockResponse().setBody(website.get(CATALOGUE))));

            // act
            back();
            screen.pause().stop();
            screen.start().resume().visible();

            // assert
            assertCatalogueRequest();

            // act
            openSingles();
            layoutTournamentList();

            // assert
            assertThat(visibleText()).contains(OLDER).doesNotContain(NEWER);

            // act
            release.countDown();

            // assert
            awaitText(NEWER);
            assertThat(visibleText()).contains(OLDER);
        } finally {
            release.countDown();
            service.destroy();
        }
    }

    @Test @Config(sdk = {26, 36}, application = AlertFixtureApplication.class)
    public void overlappingAlertsShareACheckAndTheMissingCardArrivesOnListReopen() throws Exception {
        // arrange
        var application = (AlertFixtureApplication) RuntimeEnvironment.getApplication();
        String saved = tournament(900, OLDER, "singles");
        String first = tournament(901, NEWER, "singles");
        String second = tournament(902, OTHER, "singles");
        String late = "Sumqayıt Şəxsi Kuboku";
        String third = tournament(903, late, "singles");
        String observations = "\"900\":100,\"901\":200,\"902\":200,\"903\":200";
        givenRecentCatalogue(application, "\"900\":100", saved);
        FixtureApplication.online = false;
        openScreen();
        openSingles();
        givenAlertSubscription(application);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(1));
        FixtureApplication.online = true;
        var service = Robolectric.buildService(TournamentMessagingService.class).create();
        var main = shadowOf(Looper.getMainLooper());
        var release = new CountDownLatch(1);
        publishCatalogue(observations, saved, first);
        responses.put(CATALOGUE, () -> afterRelease(release, new MockResponse().setBody(website.get(CATALOGUE))));

        try {
            // act
            service.get().onMessageReceived(alert(901, NEWER));
            main.idle();

            // assert
            assertCatalogueRequest();

            // act
            service.get().onMessageReceived(alert(902, OTHER));
            main.idle();

            // assert
            layoutTournamentList();
            assertThat(visibleText()).contains(OLDER).doesNotContain(NEWER, OTHER, late);
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();

            // arrange
            // Let the response queue its UI update before the third alert queues its refresh callback.
            main.idle();
            release.countDown();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (main.isIdle() && System.nanoTime() < deadline) Thread.sleep(20);
            if (main.isIdle()) throw new IllegalStateException("The catalogue did not queue a UI update");

            // act
            service.get().onMessageReceived(alert(903, late));
            main.idle();

            // assert
            var notifications = application.getSystemService(NotificationManager.class);
            assertThat(notifications.getActiveNotifications()).extracting(entry -> entry.getTag())
                    .containsExactlyInAnyOrder("901", "902", "903");
            awaitText(NEWER);
            assertThat(visibleText()).contains(OLDER).doesNotContain(OTHER, late);
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();

            // arrange
            publishCatalogue(observations, saved, first, second, third);
            responses.remove(CATALOGUE);

            // act
            back();
            openSingles();

            // assert
            assertCatalogueRequest();
            awaitText(OTHER);
            assertThat(visibleText()).contains(OLDER, NEWER, late);
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();
        } finally {
            release.countDown();
            service.destroy();
        }
    }

    @Test @Config(sdk = {26, 36}, application = AlertFixtureApplication.class)
    public void backgroundAlertRefreshesRecentCatalogueOnReturnAndKeepsTheOpenListsSearch() throws Exception {
        // arrange
        var application = (AlertFixtureApplication) RuntimeEnvironment.getApplication();
        String saved = tournament(901, NEWER, "singles");
        String announced = "Bakı Şəxsi Sınaq Kuboku";
        String unmatched = "Gəncə Şəxsi Kuboku";
        String baseline = "\"901\":100";
        publishCatalogue(baseline, saved);
        openScreen();
        openSingles();
        awaitText(NEWER);
        back();
        catalogueServer.takeRequest(3, TimeUnit.SECONDS);
        givenAlertSubscription(application);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(1));
        var service = Robolectric.buildService(TournamentMessagingService.class).create();
        var release = new CountDownLatch(1);
        publishCatalogue(baseline + ",\"902\":200,\"903\":200,\"905\":200", saved,
                tournament(902, announced, "singles"), tournament(903, unmatched, "singles"),
                tournament(905, DOUBLES, "doubles"));
        responses.put(CATALOGUE, () -> afterRelease(release, new MockResponse().setBody(website.get(CATALOGUE))));

        try {
            // act
            screen.pause().stop();
            service.get().onMessageReceived(alert(902, announced));

            // assert
            var notifications = application.getSystemService(NotificationManager.class);
            assertThat(notifications.getActiveNotifications()).singleElement()
                    .satisfies(alert -> assertThat(alert.getTag()).isEqualTo("902"));
            assertThat(catalogueServer.takeRequest(250, TimeUnit.MILLISECONDS)).isNull();

            // act
            screen.start().resume().visible();

            // assert
            assertCatalogueRequest();

            // act
            openSingles();
            searchFor("Bakı Şəxsi");

            // assert
            assertThat(visibleText()).contains(NEWER).doesNotContain(announced);

            // act
            release.countDown();

            // assert
            awaitText(announced);
            assertThat(visibleText()).contains(NEWER).doesNotContain(unmatched, DOUBLES);

            // act
            searchFor("");

            // assert
            assertThat(visibleText()).contains(unmatched).doesNotContain(DOUBLES);

            // act
            clickText("☰");

            // assert
            assertThat(visibleText()).contains(DOUBLES_DOT).doesNotContain(SINGLES_DOT);

            // act
            clickText("×");
            back();
            screen.pause().stop();
            service.get().onMessageReceived(alert(905, DOUBLES));
            screen.start().resume().visible();

            // assert
            assertThat(notifications.getActiveNotifications()).extracting(entry -> entry.getTag())
                    .containsExactlyInAnyOrder("902", "905");
            assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();
        } finally {
            release.countDown();
            service.destroy();
        }
    }

    private RemoteMessage alert(long id, String name) {
        return new RemoteMessage.Builder("fixture")
                .addData("eventId", Long.toString(id))
                .addData("name", name)
                .addData("publishedAt", Long.toString(FixtureApplication.time.millis()))
                .build();
    }

    @Test public void launchChecksAfter48HoursAndOnlyNewIndexEntriesKeepDotsUntilTheirListOpens() throws Exception {
        // arrange
        String existing = tournament(901, NEWER, "singles");
        String late = tournament(906, "Gec təsnif edilmiş kubok", "singles");
        String newSingles = tournament(908, "Yeni şəxsi kubok", "singles");
        String newDoubles = tournament(909, "Yeni qoşa kubok", "doubles");
        String renamedDoubles = tournament(909, "Yenilənmiş qoşa kubok", "doubles");
        String anotherSingles = tournament(910, "Sonrakı şəxsi kubok", "singles");
        String historicalDoubles = tournament(907, OLDER_DOUBLES, "doubles");
        String baseline = "\"901\":100,\"906\":100,\"907\":100";
        String updated = baseline + ",\"908\":200,\"909\":200";
        publishCatalogue(baseline, existing, historicalDoubles);

        // act
        openScreen();

        // assert
        assertCatalogueRequest();

        // act
        openSingles();

        // assert
        awaitText(NEWER);
        assertThat(visibleText()).doesNotContain(MENU_DOT);

        // arrange
        publishCatalogue(updated, existing, historicalDoubles, newSingles, newDoubles);
        var freshnessBoundary = FixtureApplication.time.instant().plus(Duration.ofHours(48));
        FixtureApplication.time = Clock.fixed(freshnessBoundary, ZoneOffset.UTC);

        // act
        restart();
        clickText("☰");

        // assert
        assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();
        assertThat(visibleText()).doesNotContain(MENU_DOT, SINGLES_DOT, DOUBLES_DOT);

        // arrange
        FixtureApplication.time = Clock.fixed(freshnessBoundary.plusMillis(1), ZoneOffset.UTC);

        // act
        screen.pause().stop().start().resume().visible();

        // assert
        assertCatalogueRequest();
        awaitText(SINGLES_DOT);
        assertThat(visibleText()).contains(MENU_DOT, DOUBLES_DOT);

        // act
        clickText("Şəxsi turnirlər");
        followNavigation();
        clickText("☰");

        // assert
        assertThat(visibleText()).contains(MENU_DOT, DOUBLES_DOT).doesNotContain(SINGLES_DOT);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        clickText("☰");

        // assert
        assertThat(visibleText()).contains(MENU_DOT, DOUBLES_DOT).doesNotContain(SINGLES_DOT);

        // act
        clickText("Qoşa turnirlər");
        followNavigation();
        clickText("☰");

        // assert
        assertThat(visibleText()).doesNotContain(MENU_DOT, SINGLES_DOT, DOUBLES_DOT);
        assertThat(catalogueServer.takeRequest(400, TimeUnit.MILLISECONDS)).isNull();

        // arrange
        FixtureApplication.online = true;
        FixtureApplication.time = Clock.fixed(freshnessBoundary.plus(Duration.ofHours(49)), ZoneOffset.UTC);
        publishCatalogue(updated, existing, late, newSingles, renamedDoubles);

        // act
        restart();
        openTournamentList("Qoşa turnirlər");

        // assert
        assertCatalogueRequest();
        awaitText("Yenilənmiş qoşa kubok");

        // act
        clickText("☰");

        // assert
        assertThat(visibleText()).doesNotContain(MENU_DOT, SINGLES_DOT);

        // act
        clickText("Şəxsi turnirlər");
        followNavigation();

        // assert
        awaitText("Gec təsnif edilmiş kubok");
        assertThat(visibleText()).doesNotContain(MENU_DOT);

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));
        publishCatalogue(updated + ",\"910\":300", existing, late, newSingles, renamedDoubles, anotherSingles);

        // act
        restart();
        clickText("☰");

        // assert
        assertCatalogueRequest();
        awaitText(SINGLES_DOT);
        assertThat(visibleText()).contains(MENU_DOT).doesNotContain(DOUBLES_DOT);

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));
        responses.put(CATALOGUE, () -> new MockResponse().setResponseCode(503));

        // act
        restart();
        clickText("☰");

        // assert
        assertCatalogueRequest();
        assertThat(visibleText()).contains(MENU_DOT, SINGLES_DOT).doesNotContain(DOUBLES_DOT);

        // act
        clickText("Qoşa turnirlər");
        followNavigation();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("Yenilənmiş qoşa kubok", MENU_DOT);

        // act
        clickText("☰");
        clickText("Şəxsi turnirlər");
        followNavigation();

        // assert
        awaitText("Sonrakı şəxsi kubok");
        assertThat(visibleText()).doesNotContain(MENU_DOT);
    }

    @Test public void pendingDotSurvivesAnOmittedCardAndARejectedHistoryUpdate() throws Exception {
        // arrange
        String oldDoubles = tournament(901, "Tarixi qoşa kubok", "doubles");
        String updatedDoubles = tournament(901, "Yenilənmiş tarixi qoşa kubok", "doubles");
        String newSingles = tournament(902, "Yeni şəxsi kubok", "singles");
        String baseline = "\"901\":100";
        String updated = baseline + ",\"902\":200";
        publishCatalogue(baseline, oldDoubles);

        // act
        openScreen();
        openTournamentList("Qoşa turnirlər");

        // assert
        assertCatalogueRequest();
        awaitText("Tarixi qoşa kubok");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));
        publishCatalogue(updated, oldDoubles, newSingles);

        // act
        restart();
        clickText("☰");

        // assert
        assertCatalogueRequest();
        awaitText(SINGLES_DOT);

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));
        publishCatalogue(updated, updatedDoubles);

        // act
        restart();
        openTournamentList("Qoşa turnirlər");

        // assert
        assertCatalogueRequest();
        awaitText("Yenilənmiş tarixi qoşa kubok");
        assertThat(visibleText()).contains(MENU_DOT);

        // arrange
        publishCatalogue(baseline, oldDoubles);

        // act
        clickText("↻");

        // assert
        assertCatalogueRequest();
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("Yenilənmiş tarixi qoşa kubok", MENU_DOT);

        // act
        clickText("☰");

        // assert
        assertThat(visibleText()).contains(SINGLES_DOT).doesNotContain(DOUBLES_DOT);

        // act
        clickText("Şəxsi turnirlər");
        followNavigation();

        // assert
        assertThat(visibleText()).doesNotContain("Yeni şəxsi kubok", MENU_DOT);
    }

    @Test public void catalogueMedalistsStayVisibleWhenThePortraitRequestFails() throws Exception {
        // arrange
        givenPublishedTournaments();
        website.compute(CATALOGUE, (path, body) -> body.replace("\"players\":24,\"prize\":\"0 AZN\"",
                """
                "players":24,"prize":"0 AZN","podium":{
                  "gold":[{"id":4,"name":"Məzahir Həsənov","photo":"/uploads/podium-portrait.png"}],
                  "silver":[{"id":20,"name":"Etibar Yunusov"}],
                  "bronze":[{"id":877,"name":"Səid Quluzadə"}]
                }"""));
        responses.put("/uploads/podium-portrait.png", () -> new MockResponse().setResponseCode(404));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");

        // act
        openSingles();

        // assert
        awaitText(NEWER);
        layoutTournamentList();
        assertThat(requestTo("/uploads/podium-portrait.png")).isEqualTo("/uploads/podium-portrait.png");
        assertThat(visibleText()).contains("Məzahir Həsənov", "Etibar Yunusov", "Səid Quluzadə", "0 AZN");

        // act
        searchFor("baki sexsi kuboku 2025");

        // assert
        assertThat(visibleText()).contains(OLDER, "8 noyabr 2025", "Priz: —")
                .doesNotContain("Məzahir Həsənov", "Etibar Yunusov", "Səid Quluzadə");

        // act
        clickText(OLDER);
        followNavigation();

        // assert
        awaitText("Liqa A");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/902");
    }

    @Test public void menuSearchAndCardsOpenOnlyTheSelectedTournamentsPublishedResults() throws Exception {
        // arrange
        givenPublishedTournaments();
        givenSinglesStagePages();
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        requestedPaths();

        // act
        openSingles();

        // assert
        awaitText(NEWER);
        assertThat(tournamentNames()).containsExactly(NEWER, OTHER, OLDER);
        assertThat(visibleText()).contains("31 oktyabr 2026 – 15 noyabr 2026");
        assertThat(visibleText()).doesNotContain("Komanda Liqası", "Qoşa Kuboku", "Naməlum Kubok");
        assertCatalogueRequest();
        assertThat(requestedPaths()).isEmpty();

        // act
        searchFor("bAKI");

        // assert
        assertThat(tournamentNames()).containsExactly(NEWER, OLDER);
        assertThat(visibleText()).contains("14–16 noyabr 2026", "8 noyabr 2025", "24 oyunçu",
                "0 AZN", "— oyunçu", "—", "Priz: —");

        // act
        clickText(NEWER);
        followNavigation();

        // assert
        String semifinalA = singlesCard("16 Nov. 2026", "Yarımfinal A", "1/2");
        String semifinalB = singlesCard("16 Nov. 2026", "Yarımfinal B", "1/2");
        String earlierSemifinal = singlesCard("9 Nov. 2026", "Əvvəlki yarımfinal", "1/2");
        String[] otherStages = {
                "1/4", singlesCard("14 Nov. 2026", "Dörddəbir final", "1/4"),
                "1/8", singlesCard("17 Nov. 2026", "Səkkizdəbir final", "1/8"),
                "1/16", singlesCard("17 Nov. 2026", "Onaltıdabir final", "1/16"),
                "Qrup mərhələsi", "Qrup oyunu", singlesCard("17 Nov. 2026", "Qrup A", "Qrup oyunu"),
                "Mərhələ göstərilməyib", singlesCard("18 Nov. 2026", "Naməlum mərhələ", null),
                singlesCard("14 Nov. 2026", "Mərhələsiz matç", null)
        };
        String thirdPlace = singlesCard("12 Nov. 2026", "Üçüncü yer", "3-cü yer oyunu");
        awaitText(MATCH);
        String latestSemifinal = singlesCard("18 Nov. 2026", "Son yarımfinal", "1/2");
        String semifinalC = singlesCard("16 Nov. 2026", "Yarımfinal C", "1/2");
        var bothPages = new ArrayList<>(List.of("Final", MATCH, "3-cü yer oyunu", thirdPlace,
                "1/2", latestSemifinal, semifinalA, semifinalB, semifinalC, earlierSemifinal));
        bothPages.addAll(List.of(otherStages));
        assertResultRows(bothPages.toArray(String[]::new));
        assertThat(visibleText()).contains(NEWER).doesNotContain("Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/901", "/matches/results/event/901?page=2");

        // arrange
        String thirdPage = SINGLES_RESULTS + "?page=3";
        website.compute(SINGLES_PAGE_TWO, (path, body) -> body.replace("18 Nov.", "19 Nov.")
                + "<ul class='pagination'><li><a href='" + thirdPage + "'>3</a></li></ul>");
        website.put(thirdPage, "<div id='center'><div class='matches-box'>"
                + singlesResult(655, "20 Nov. 2026", "Yeni qrup matçı", "Play-in") + "</div></div>");
        String lastUpdated = updateTime();
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(10));

        // act
        clickText("↻");

        // assert
        String refreshedSemifinal = singlesCard("19 Nov. 2026", "Son yarımfinal", "1/2");
        String newGroupMatch = singlesCard("20 Nov. 2026", "Yeni qrup matçı", "Qrup oyunu");
        awaitText(newGroupMatch);
        bothPages.set(bothPages.indexOf(latestSemifinal), refreshedSemifinal);
        bothPages.add(bothPages.indexOf("Qrup oyunu") + 1, newGroupMatch);
        assertResultRows(bothPages.toArray(String[]::new));
        assertThat(updateTime()).isNotEqualTo(lastUpdated);
        assertThat(requestedPaths()).containsExactly(SINGLES_RESULTS, SINGLES_PAGE_TWO, thirdPage);

        // act
        clickText(MATCH);
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("İlqar Həsənov");
        assertThat(visibleText()).contains("Şəms Quliyeva", "3", "0");
        assertThat(requestedPaths()).containsExactly("/matches/601");

        // act
        back();
        back();

        // assert
        assertThat(tournamentNames()).containsExactly(NEWER, OLDER);
    }

    @Test public void doublesSearchOpensTheGroupPickerAndReopensSavedResultsOffline() throws Exception {
        // arrange
        givenPublishedTournaments();
        String ilqarAndAli = "İlqar Həsənov / Əli Məmmədov";
        String aliAndIlqar = "Əli Məmmədov / İlqar Həsənov";
        String shamsAndIshil = "Şəms Quliyeva / Işıl Əliyeva";
        String elchinAndErhan = "Elçin Mustafayev / Erhan Əliyev";
        String maryamAndNigar = "Məryəm İmanova / Nigar Həsənova";
        String ilqarAndGambar = "İlqar Həsənov / Qəmbər Məmmədov";
        String ayselAndTural = "Aysel Məmmədova / Tural Vəliyev";
        String hasanAndJavid = "Həsən Səfərov / Cavid Hüseynov";
        appendDoublesResults(DOUBLES_RESULTS,
                doublesGroupResult(655, "14 Nov. 2026", ilqarAndAli, shamsAndIshil, "3-2"),
                doublesGroupResult(656, "18 Nov. 2026", ilqarAndGambar, ayselAndTural, "1-3"),
                doublesGroupResult(657, "16 Nov. 2026", aliAndIlqar, elchinAndErhan, "3-1"),
                doublesGroupResult(658, "16 Nov. 2026", shamsAndIshil, elchinAndErhan, "0-3"));
        appendDoublesResults(DOUBLES_PAGE_TWO,
                doublesGroupResult(659, "17 Nov. 2026", maryamAndNigar, aliAndIlqar, "2-3"),
                doublesGroupResult(660, "17 Nov. 2026", maryamAndNigar, elchinAndErhan, "3-0"),
                doublesGroupResult(661, "17 Nov. 2026", ilqarAndGambar, hasanAndJavid, "3-2"),
                doublesGroupResult(662, "16 Nov. 2026", hasanAndJavid, ayselAndTural, "2-3"),
                doublesGroupResult(663, "19 Nov. 2026", shamsAndIshil, hasanAndJavid, "3-1"),
                doublesGroupResult(664, "18 Nov. 2026", "Işıl Əliyeva / Zaur Qasımov", "Fərid / Samir", "3-0", "Qrup C"),
                doublesGroupResult(665, "18 Nov. 2026", "Fərid / Samir", "Kənan / Aydın", "3-2", "Qrup C"));
        website.put("/matches/655", html("doubles-detail.html").getBody().readUtf8()
                .replace("15 Nov.", "14 Nov.").replace("Kupa", DOUBLES));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        requestedPaths();

        // act
        openTournamentList("Qoşa turnirlər");

        // assert
        awaitText(DOUBLES);
        assertThat(tournamentNames()).containsExactly(DOUBLES, OLDER_DOUBLES);
        assertThat(visibleText()).doesNotContain("Komanda Liqası", "Naməlum Kubok");
        assertCatalogueRequest();
        assertThat(requestedPaths()).isEmpty();

        // act
        searchFor("bAKI qosa");

        // assert
        assertThat(tournamentNames()).containsExactly(DOUBLES, OLDER_DOUBLES);
        assertThat(visibleText()).contains("15–18 noyabr 2026", "8 noyabr 2025", "8 qoşa",
                "0 AZN", "— qoşa", "Priz: —");

        // act
        searchFor("qosa kuboku 2026");

        // assert
        assertThat(tournamentNames()).containsExactly(DOUBLES);

        // act
        clickText(DOUBLES);
        followNavigation();

        // assert
        awaitText("A qrupu");
        String groupMatch = doublesGroupCard("14 Nov. 2026", ilqarAndAli, shamsAndIshil, "3-2");
        assertGroupOptions("A qrupu");
        assertDoublesGroupRows(doublesGroupCard("17 Nov. 2026", maryamAndNigar, aliAndIlqar, "2-3"),
                doublesGroupCard("17 Nov. 2026", maryamAndNigar, elchinAndErhan, "3-0"),
                doublesGroupCard("16 Nov. 2026", aliAndIlqar, elchinAndErhan, "3-1"),
                doublesGroupCard("16 Nov. 2026", shamsAndIshil, elchinAndErhan, "0-3"), groupMatch);
        assertThat(visibleText()).contains(DOUBLES).doesNotContain("Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly(DOUBLES_RESULTS, DOUBLES_PAGE_TWO);

        // act
        clickText("B qrupu");

        // assert
        String[] groupB = {
                doublesGroupCard("18 Nov. 2026", ilqarAndGambar, ayselAndTural, "1-3"),
                doublesGroupCard("17 Nov. 2026", ilqarAndGambar, hasanAndJavid, "3-2"),
                doublesGroupCard("16 Nov. 2026", hasanAndJavid, ayselAndTural, "2-3")
        };
        assertGroupOptions("B qrupu");
        assertDoublesGroupRows(groupB);

        // act
        clickText("Qrup oyunu");

        // assert
        assertGroupOptions("Qrup oyunu");
        assertDoublesGroupRows(doublesGroupCard("19 Nov. 2026", shamsAndIshil, hasanAndJavid, "3-1"));
        assertThat(requestedPaths()).isEmpty();

        // act
        clickText("A qrupu");
        clickText(groupMatch);
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("İlqar Həsənov");
        assertThat(visibleText()).contains("Əli Məmmədov", "Şəms Quliyeva", "Işıl Əliyeva",
                DOUBLES, "14 Nov. 2026 · 18:00", "3", "2");
        assertThat(requestedPaths()).containsExactly("/matches/655");

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openTournamentList("Qoşa turnirlər");
        clickText(DOUBLES);
        followNavigation();

        // assert
        assertThat(visibleText()).contains(OFFLINE_SAVED, groupMatch);
        assertGroupOptions("A qrupu");

        // act
        clickText("B qrupu");

        // assert
        assertGroupOptions("B qrupu");
        assertDoublesGroupRows(groupB);
        assertThat(requestedPaths()).isEmpty();

        // act
        EditText playerSearch = activity().findViewById(R.id.search);
        playerSearch.setText("ishil eli");

        // assert
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL, "Qrup mərhələsi", "A qrupu",
                doublesGroupCard("16 Nov. 2026", shamsAndIshil, elchinAndErhan, "0-3"), groupMatch,
                "C qrupu", doublesGroupCard("18 Nov. 2026", "Işıl Əliyeva / Zaur Qasımov", "Fərid / Samir", "3-0"),
                "Qrup oyunu",
                doublesGroupCard("19 Nov. 2026", shamsAndIshil, hasanAndJavid, "3-1"));
        assertThat(visibleText()).contains(OFFLINE_SAVED);

        // act
        playerSearch.setText("shems ishil");

        // assert
        assertResultRows();
        assertThat(visibleText()).contains("Axtarışa uyğun matç tapılmadı.");
        assertThat(requestedPaths()).isEmpty();
    }

    private void assertDoublesGroupRows(String... cards) {
        var rows = new ArrayList<>(List.of("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "C qrupu", "Qrup oyunu"));
        rows.addAll(List.of(cards));
        assertResultRows(rows.toArray(String[]::new));
    }

    @Test public void clearingSearchRestoresTheSelectedGroupAfterRefreshingResults() throws Exception {
        // arrange
        givenPublishedTournaments();
        appendDoublesResults(DOUBLES_RESULTS,
                doublesGroupResult(655, "16 Nov. 2026", "Nigar / Aysel", "Tural / Kamal", "3-2", "Qrup B"),
                doublesGroupResult(656, "16 Nov. 2026", "Kənan / Aydın", "Erhan / Elçin", "3-1", "Qrup C"));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openTournamentList("Qoşa turnirlər");
        awaitText(DOUBLES);
        clickText(DOUBLES);
        followNavigation();
        awaitText("C qrupu");
        clickText("C qrupu");
        EditText playerSearch = activity().findViewById(R.id.search);
        playerSearch.setText("kenan");
        appendDoublesResults(DOUBLES_PAGE_TWO,
                doublesGroupResult(657, "17 Nov. 2026", "Kənan / Fərid", "Məryəm / Leyla", "3-0", "Qrup A"));
        String groupA = doublesGroupCard("17 Nov. 2026", "Kənan / Fərid", "Məryəm / Leyla", "3-0");
        String groupC = doublesGroupCard("16 Nov. 2026", "Kənan / Aydın", "Erhan / Elçin", "3-1");

        // act
        clickText("↻");

        // assert
        awaitText(groupA);
        assertResultRows("Qrup mərhələsi", "A qrupu", groupA, "C qrupu", groupC);

        // act
        playerSearch.setText("");

        // assert
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "C qrupu", groupC);
        assertThat(findText(activity().getWindow().getDecorView(), "C qrupu").createAccessibilityNodeInfo()
                .isChecked()).isTrue();

        // arrange
        playerSearch.setText("kenan");
        website.compute(DOUBLES_RESULTS, (path, body) -> body.replace("Qrup C", "Qrup D"));

        // act
        clickText("↻");

        // assert
        awaitText("D qrupu");

        // act
        playerSearch.setText("");

        // assert
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "D qrupu", groupC);
        assertThat(findText(activity().getWindow().getDecorView(), "D qrupu").createAccessibilityNodeInfo()
                .isChecked()).isTrue();
    }

    @Test public void doublesPickerUsesPublishedLettersAndKeepsThemAvailableForIncompleteGroups() throws Exception {
        // arrange
        givenPublishedTournaments();
        appendDoublesResults(DOUBLES_RESULTS,
                doublesGroupResult(655, "14 Nov. 2026", "Nigar / Aysel", "Tural / Kamal", "3-2"),
                doublesGroupResult(656, "16 Nov. 2026", "Erhan / Elçin", "Həsən / Qəmbər", "3-1", "Qrup C"),
                doublesGroupResult(657, "14 Nov. 2026", "Tural / Kamal", "Fərid / Məryəm", "3-0"),
                doublesGroupResult(658, "14 Nov. 2026", "Fərid / Məryəm", "Nigar / Aysel", "3-2"),
                doublesGroupResult(659, "16 Nov. 2026", "İlqar / Əli", "Şəms / Işıl", "3-0"),
                doublesGroupResult(662, "16 Nov. 2026", "Erhan / Elçin", "Mətin / Əliyar", "3-0"),
                doublesGroupResult(663, "16 Nov. 2026", "Həsən / Qəmbər", "Mətin / Əliyar", "3-1"),
                doublesGroupResult(664, "16 Nov. 2026", "Erhan / Elçin", "İlqar / Əli", "3-0"),
                doublesGroupResult(665, "16 Nov. 2026", "Həsən / Qəmbər", "İlqar / Əli", "3-1"),
                doublesGroupResult(666, "15 Nov. 2026", "Lalə / Ləman", "Səbinə / Lətafət", "0-3", "Group D"),
                doublesGroupResult(667, "15 Nov. 2026", "Zaur / Faiq", "Rəşad / Anar", "3-0", "Group F"),
                doublesGroupResult(668, "15 Nov. 2026", "Zaur / Faiq", "Faiq / Zaur", "3-1"));
        appendDoublesResults(DOUBLES_PAGE_TWO,
                doublesGroupResult(659, "16 Nov. 2026", "Əli / İlqar", "Şəms / Işıl", "3-0", "A qrupu"),
                doublesGroupResult(660, "16 Nov. 2026", "Cavid / Kənan", "Leyla / Aydın", "3-2", "Group C"),
                doublesGroupResult(661, "17 Nov. 2026", "Elçin / Erhan", "Cavid / Kənan", "2-3"),
                doublesGroupResult(666, "15 Nov. 2026", "Lalə / Ləman", "Səbinə / Lətafət", "0-3", "Group E"));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openTournamentList("Qoşa turnirlər");
        awaitText(DOUBLES);

        // act
        clickText(DOUBLES);
        followNavigation();

        // assert
        awaitText("C qrupu");
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "C qrupu", "F qrupu", "Qrup oyunu",
                doublesGroupCard("16 Nov. 2026", "İlqar / Əli", "Şəms / Işıl", "3-0"));

        // act
        clickText("C qrupu");

        // assert
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "C qrupu", "F qrupu", "Qrup oyunu",
                doublesGroupCard("17 Nov. 2026", "Elçin / Erhan", "Cavid / Kənan", "2-3"),
                doublesGroupCard("16 Nov. 2026", "Erhan / Elçin", "Həsən / Qəmbər", "3-1"),
                doublesGroupCard("16 Nov. 2026", "Erhan / Elçin", "Mətin / Əliyar", "3-0"),
                doublesGroupCard("16 Nov. 2026", "Həsən / Qəmbər", "Mətin / Əliyar", "3-1"),
                doublesGroupCard("16 Nov. 2026", "Cavid / Kənan", "Leyla / Aydın", "3-2"));

        // act
        clickText("Qrup oyunu");

        // assert
        assertResultRows("Final", DOUBLES_MATCH, "1/2", DOUBLES_SEMIFINAL,
                "Qrup mərhələsi", "A qrupu", "B qrupu", "C qrupu", "F qrupu", "Qrup oyunu",
                doublesGroupCard("16 Nov. 2026", "Erhan / Elçin", "İlqar / Əli", "3-0"),
                doublesGroupCard("16 Nov. 2026", "Həsən / Qəmbər", "İlqar / Əli", "3-1"),
                doublesGroupCard("15 Nov. 2026", "Lalə / Ləman", "Səbinə / Lətafət", "0-3"),
                doublesGroupCard("15 Nov. 2026", "Zaur / Faiq", "Faiq / Zaur", "3-1"));
    }

    private void appendDoublesResults(String page, String... rows) {
        website.compute(page, (path, body) -> {
            var document = org.jsoup.Jsoup.parse(body);
            document.selectFirst(".matches-box").append(String.join("", rows));
            return document.outerHtml();
        });
    }

    private String doublesGroupResult(long id, String date, String left, String right, String score) {
        return doublesGroupResult(id, date, left, right, score, "Play-in");
    }

    private String doublesGroupResult(long id, String date, String left, String right, String score, String stage) {
        return """
                <div><div class='divs-header'>%s</div><div><a href='/matches/%d'><div class='match-box'>
                <div class='col-3'><div>%s</div></div><div class='col-2'><div class='center'>%s</div></div>
                <div class='col-3'><div>%s</div></div><div class='match-box-stage'>%s</div></div></a></div></div>
                """.formatted(date, id, left.replace(" / ", "</div><div>"), score,
                        right.replace(" / ", "</div><div>"), stage);
    }

    private String doublesGroupCard(String date, String left, String right, String score) {
        return date + " · " + left + " — " + right + " · " + score + " · " + DOUBLES + " · Qoşalar · Turnir · Qrup oyunu";
    }

    @Test public void firstVisitWaitsForTheLaterPageAndRetriesAfterItFails() throws Exception {
        // arrange
        givenPublishedTournaments();
        givenSinglesStagePages();
        var releaseLaterPage = new CountDownLatch(1);
        responses.put(SINGLES_PAGE_TWO, () -> afterRelease(releaseLaterPage, new MockResponse().setResponseCode(503)));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        requestedPaths();

        // act
        clickText(NEWER);
        followNavigation();

        // assert
        try {
            assertThat(server.takeRequest(3, TimeUnit.SECONDS).getPath()).isEqualTo(SINGLES_RESULTS);
            assertThat(server.takeRequest(3, TimeUnit.SECONDS).getPath()).isEqualTo(SINGLES_PAGE_TWO);
            assertThat(visibleText()).contains(LOADING).doesNotContain("Daha çox yüklə");
            assertResultRows();
            assertThat(updateTime()).isEmpty();
        } finally {
            releaseLaterPage.countDown();
        }
        String unavailable = "Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.";
        awaitText(unavailable);
        assertResultRows();
        assertThat(updateTime()).isEmpty();

        // arrange
        responses.remove(SINGLES_PAGE_TWO);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText(MATCH);
        assertThat(visibleText()).contains("Final", "1/2", "Qrup oyunu").doesNotContain(LOADING, unavailable);
        assertThat(updateTime()).isNotEmpty();
        assertThat(requestedPaths()).containsExactly(SINGLES_RESULTS, SINGLES_PAGE_TWO);
    }

    @Test public void failedRefreshAndOfflineRestartPreserveTheCatalogueAndCompleteResults() throws Exception {
        // arrange
        givenPublishedTournaments();
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        var initialCatalogueRequest = catalogueServer.takeRequest(3, TimeUnit.SECONDS);
        clickText(NEWER);
        followNavigation();
        awaitText(UNSTAGED_MATCH);
        String lastUpdated = updateTime();
        var releaseRefresh = new CountDownLatch(1);
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(10));
        website.compute(SINGLES_RESULTS, (path, body) -> body.replace("3-0", "3-2"));
        responses.put(SINGLES_PAGE_TWO, () -> afterRelease(releaseRefresh, new MockResponse().setResponseCode(503)));
        requestedPaths();

        // act
        clickText("↻");

        // assert
        try {
            assertThat(server.takeRequest(3, TimeUnit.SECONDS).getPath()).isEqualTo(SINGLES_RESULTS);
            assertThat(server.takeRequest(3, TimeUnit.SECONDS).getPath()).isEqualTo(SINGLES_PAGE_TWO);
            assertThat(visibleText()).contains(LOADING);
            assertResultRows("Final", MATCH, "Mərhələ göstərilməyib", UNSTAGED_MATCH);
            assertThat(updateTime()).isEqualTo(lastUpdated);
        } finally {
            releaseRefresh.countDown();
        }
        String savedFailure = "Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.";
        awaitText(savedFailure);
        assertResultRows("Final", MATCH, "Mərhələ göstərilməyib", UNSTAGED_MATCH);
        assertThat(updateTime()).isEqualTo(lastUpdated);

        // arrange
        back();
        requestedPaths();
        responses.put(CATALOGUE, () -> new MockResponse().setResponseCode(200).setBody(
                "{\"version\":1,\"tournaments\":[{\"id\":901,\"format\":\"singles\"}]}"));

        // act
        clickText("↻");

        // assert
        awaitText(savedFailure);
        assertThat(tournamentNames()).containsExactly(NEWER, OTHER, OLDER);
        assertThat(initialCatalogueRequest).isNotNull();
        assertThat(initialCatalogueRequest.getPath()).isEqualTo(CATALOGUE);
        assertCatalogueRequest();
        assertThat(requestedPaths()).isEmpty();

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSingles();

        // assert
        assertThat(visibleText()).contains("İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
        assertThat(tournamentNames()).containsExactly(NEWER, OTHER, OLDER);

        // act
        clickText(NEWER);
        followNavigation();

        // assert
        assertResultRows("Final", MATCH, "Mərhələ göstərilməyib", UNSTAGED_MATCH);
        assertThat(visibleText()).contains("İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
        assertThat(updateTime()).isEqualTo(lastUpdated);

        // act
        back();
        back();
        openTournamentList("Qoşa turnirlər");

        // assert
        assertThat(tournamentNames()).containsExactly(DOUBLES, OLDER_DOUBLES);
        assertThat(visibleText()).contains("8 qoşa", "İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
        assertThat(requestedPaths()).isEmpty();
        assertThat(catalogueServer.takeRequest(50, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test public void recentLegacyResultsCompleteOnOnlineOpeningAndRemainCompleteOffline() throws Exception {
        // arrange
        givenRecentLegacyTournament();

        // act
        openSelectedSinglesResults();

        // assert
        assertLegacyResultRows();
        assertThat(visibleText()).contains(INCOMPLETE, OFFLINE_SAVED).doesNotContain("Daha çox yüklə");
        String savedUpdate = updateTime();
        assertThat(savedUpdate).isNotEmpty();
        assertThat(requestedPaths()).isEmpty();

        // arrange
        back();
        FixtureApplication.online = true;

        // act
        openSelectedSinglesResults();

        // assert
        awaitText(MATCH);
        String[] completeRows = {"Final", MATCH, "1/2", singlesCard("16 Nov. 2026", "Yarımfinal A", "1/2"),
                "Qrup mərhələsi", "Qrup oyunu", singlesCard("17 Nov. 2026", "Qrup A", "Qrup oyunu")};
        assertResultRows(completeRows);
        assertThat(visibleText()).doesNotContain(INCOMPLETE);
        String completedUpdate = updateTime();
        assertThat(completedUpdate).isNotEmpty().isNotEqualTo(savedUpdate);
        assertThat(requestedPaths()).containsExactly(SINGLES_RESULTS, SINGLES_PAGE_TWO);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSingles();
        openSelectedSinglesResults();

        // assert
        assertResultRows(completeRows);
        assertThat(visibleText()).contains(OFFLINE_SAVED).doesNotContain(INCOMPLETE);
        assertThat(updateTime()).isEqualTo(completedUpdate);
        assertThat(requestedPaths()).isEmpty();
    }

    @Test public void failedLegacyCompletionKeepsSavedMatchesAvailableAfterRefreshAndOfflineRestart() throws Exception {
        // arrange
        givenRecentLegacyTournament();
        openSelectedSinglesResults();
        String savedUpdate = updateTime();
        back();
        FixtureApplication.online = true;
        var releaseLaterPage = new CountDownLatch(1);
        responses.put(SINGLES_PAGE_TWO, () -> afterRelease(releaseLaterPage, new MockResponse().setResponseCode(503)));

        // act
        openSelectedSinglesResults();

        // assert
        try {
            assertThat(server.takeRequest(3, TimeUnit.SECONDS)).as("automatic first-page request")
                    .isNotNull().extracting(RecordedRequest::getPath).isEqualTo(SINGLES_RESULTS);
            assertThat(server.takeRequest(3, TimeUnit.SECONDS)).as("automatic second-page request")
                    .isNotNull().extracting(RecordedRequest::getPath).isEqualTo(SINGLES_PAGE_TWO);
            assertThat(visibleText()).contains(LOADING, INCOMPLETE);
            assertLegacyResultRows();
            assertThat(updateTime()).isEqualTo(savedUpdate);
        } finally {
            releaseLaterPage.countDown();
        }
        String savedFailure = "Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.";
        awaitText(savedFailure);
        assertThat(visibleText()).contains(INCOMPLETE).doesNotContain(LOADING);
        assertLegacyResultRows();
        assertThat(updateTime()).isEqualTo(savedUpdate);

        // act
        clickText("↻");

        // assert
        assertThat(visibleText()).contains(LOADING, INCOMPLETE).doesNotContain(savedFailure);
        awaitText(savedFailure);
        assertThat(requestedPaths()).containsExactly(SINGLES_RESULTS, SINGLES_PAGE_TWO);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSingles();
        openSelectedSinglesResults();

        // assert
        assertLegacyResultRows();
        assertThat(visibleText()).contains(INCOMPLETE, OFFLINE_SAVED);
        assertThat(updateTime()).isEqualTo(savedUpdate);
        assertThat(requestedPaths()).isEmpty();
    }

    @Test public void singlesPlayerSearchKeepsStageAndGroupOrderAcrossTheTournament() throws Exception {
        // arrange
        givenPublishedTournaments();
        website.put(SINGLES_RESULTS, "<div id='center'><div class='matches-box'>"
                + singlesGroupResult(611, "16 Nov. 2026", "Əşrəf Səfərov", "Mahir Əliyev")
                + singlesGroupResult(612, "16 Nov. 2026", "Nigar", "Əşrəf Səfərov")
                + singlesGroupResult(613, "16 Nov. 2026", "Mahir Əliyev", "Nigar")
                + singlesGroupResult(614, "17 Nov. 2026", "Elçin", "Əşrəf Məmmədov")
                + singlesGroupResult(615, "17 Nov. 2026", "Elçin", "Tural")
                + singlesGroupResult(616, "17 Nov. 2026", "Tural", "Əşrəf Məmmədov")
                + singlesResult(617, "18 Nov. 2026", "Əşrəf Səfərov", "Final") + "</div></div>");
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        openSelectedSinglesResults();
        awaitText("B qrupu");
        clickText("B qrupu");
        requestedPaths();
        EditText playerSearch = activity().findViewById(R.id.search);

        // assert
        assertThat(playerSearch).isNotNull();
        assertThat(playerSearch.getHint().toString()).isEqualTo("Oyunçu adı ilə axtar");
        assertThat(playerSearch.getText().toString()).isEmpty();

        for (String query : List.of("esr", "eshr", "Əşr")) {
            // act
            playerSearch.setText(query);

            // assert
            assertResultRows("Final", singlesCard("18 Nov. 2026", "Əşrəf Səfərov", "Final"),
                    "Qrup mərhələsi", "A qrupu",
                    groupCard("16 Nov. 2026", "Əşrəf Səfərov", "Mahir Əliyev"),
                    groupCard("16 Nov. 2026", "Nigar", "Əşrəf Səfərov"), "B qrupu",
                    groupCard("17 Nov. 2026", "Elçin", "Əşrəf Məmmədov"),
                    groupCard("17 Nov. 2026", "Tural", "Əşrəf Məmmədov"));
        }

        // act
        playerSearch.setText("esr sef");

        // assert
        assertResultRows("Final", singlesCard("18 Nov. 2026", "Əşrəf Səfərov", "Final"), "Qrup mərhələsi", "A qrupu",
                groupCard("16 Nov. 2026", "Əşrəf Səfərov", "Mahir Əliyev"),
                groupCard("16 Nov. 2026", "Nigar", "Əşrəf Səfərov"));

        // act
        playerSearch.setText("esr mah");

        // assert
        assertThat(visibleText()).contains("esr mah", "Axtarışa uyğun matç tapılmadı.", "Axtarışı təmizlə");
        assertResultRows();

        // act
        clickText("Axtarışı təmizlə");

        // assert
        assertThat(playerSearch.getText().toString()).isEmpty();
        assertThat(findText(activity().getWindow().getDecorView(), "B qrupu").createAccessibilityNodeInfo()
                .isChecked()).isTrue();
        assertResultRows("Final", singlesCard("18 Nov. 2026", "Əşrəf Səfərov", "Final"),
                "Qrup mərhələsi", "A qrupu", "B qrupu",
                groupCard("17 Nov. 2026", "Elçin", "Əşrəf Məmmədov"), groupCard("17 Nov. 2026", "Elçin", "Tural"),
                groupCard("17 Nov. 2026", "Tural", "Əşrəf Məmmədov"));
        assertThat(requestedPaths()).isEmpty();

        // act
        playerSearch.setText("esr");
        back();
        openSelectedSinglesResults();

        // assert
        assertThat(activity().<EditText>findViewById(R.id.search).getText().toString()).isEmpty();
        assertThat(visibleText()).contains(groupCard("16 Nov. 2026", "Mahir Əliyev", "Nigar"));
    }

    @Test public void singlesGroupPickerUsesAllPublishedPagesAndReopensSavedResultsOffline() throws Exception {
        // arrange
        givenPublishedTournaments();
        website.put(SINGLES_RESULTS, """
                <div id='center'><div class='matches-box'>
                """ + singlesResult(601, "18 Nov. 2026", "Finalçı", "Final")
                + singlesGroupResult(609, "19 Nov. 2026", "Erhan", "Nigar")
                + singlesGroupResult(610, "12 Nov. 2026", "İlqar Həsənov", "Şəms Quliyeva")
                + singlesGroupResult(611, "17 Nov. 2026", "Elçin", "Erhan")
                + singlesGroupResult(612, "16 Nov. 2026", "Məryəm", "İlqar Həsənov")
                + singlesGroupResult(613, "18 Nov. 2026", "Həsən", "Aysel")
                + singlesResult(614, "19 Nov. 2026", "Mərhələsiz", "")
                + "</div></div><ul class='pagination'><li><a href='" + SINGLES_PAGE_TWO + "'>2</a></li></ul>");
        website.put(SINGLES_PAGE_TWO, "<div id='center'><div class='matches-box'>"
                + singlesGroupResult(615, "15 Nov. 2026", "Məryəm", "Nigar")
                + singlesGroupResult(616, "17 Nov. 2026", "Erhan", "Fərid")
                + singlesGroupResult(617, "16 Nov. 2026", "Nigar", "Şəms Quliyeva")
                + singlesGroupResult(618, "17 Nov. 2026", "Fərid", "Elçin")
                + singlesGroupResult(619, "16 Nov. 2026", "Şəms Quliyeva", "Məryəm")
                + singlesGroupResult(620, "18 Nov. 2026", "Kənan", "Leyla")
                + singlesGroupResult(621, "14 Nov. 2026", "Fərid Məmmədov", "Fərid Məmmədov")
                + singlesGroupResult(622, "14 Nov. 2026", "Fərid Məmmədov", "Cavid")
                + singlesGroupResult(623, "14 Nov. 2026", "Fərid Məmmədov", "Samir")
                + singlesGroupResult(624, "14 Nov. 2026", "Cavid", "Samir")
                + singlesGroupResult(625, "13 Nov. 2026", "Rəşad Əliyev", "Aydın")
                + singlesGroupResult(626, "13 Nov. 2026", "Aydın", "Səbinə")
                + singlesGroupResult(627, "13 Nov. 2026", "Səbinə", "Rəşad Əliyev")
                + singlesGroupResult(628, "13 Nov. 2026", "Rəşad Əliyev", "Vüsal")
                + singlesGroupResult(629, "13 Nov. 2026", "Vüsal", "Murad")
                + singlesGroupResult(630, "13 Nov. 2026", "Murad", "Rəşad Əliyev") + "</div></div>");
        website.put("/matches/610", html("singles-detail.html").getBody().readUtf8()
                .replace("16 Nov.", "12 Nov.").replace("Duello", NEWER));
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        requestedPaths();

        // act
        openSelectedSinglesResults();

        // assert
        awaitText("A qrupu");
        String[] groupA = {
                groupCard("16 Nov. 2026", "Məryəm", "İlqar Həsənov"),
                groupCard("16 Nov. 2026", "Nigar", "Şəms Quliyeva"),
                groupCard("16 Nov. 2026", "Şəms Quliyeva", "Məryəm"),
                groupCard("15 Nov. 2026", "Məryəm", "Nigar"),
                groupCard("12 Nov. 2026", "İlqar Həsənov", "Şəms Quliyeva")
        };
        assertSinglesGroupRows(groupA);
        assertGroupOptions("A qrupu");
        assertThat(requestedPaths()).containsExactly(SINGLES_RESULTS, SINGLES_PAGE_TWO);

        // act
        clickText("B qrupu");

        // assert
        assertGroupOptions("B qrupu");
        assertSinglesGroupRows(groupCard("17 Nov. 2026", "Elçin", "Erhan"),
                groupCard("17 Nov. 2026", "Erhan", "Fərid"), groupCard("17 Nov. 2026", "Fərid", "Elçin"));

        // act
        clickText("Qrup oyunu");

        // assert
        assertGroupOptions("Qrup oyunu");
        assertSinglesGroupRows(groupCard("19 Nov. 2026", "Erhan", "Nigar"),
                groupCard("18 Nov. 2026", "Həsən", "Aysel"), groupCard("18 Nov. 2026", "Kənan", "Leyla"),
                groupCard("14 Nov. 2026", "Fərid Məmmədov", "Fərid Məmmədov"),
                groupCard("14 Nov. 2026", "Fərid Məmmədov", "Cavid"),
                groupCard("14 Nov. 2026", "Fərid Məmmədov", "Samir"), groupCard("14 Nov. 2026", "Cavid", "Samir"),
                groupCard("13 Nov. 2026", "Rəşad Əliyev", "Aydın"), groupCard("13 Nov. 2026", "Aydın", "Səbinə"),
                groupCard("13 Nov. 2026", "Səbinə", "Rəşad Əliyev"), groupCard("13 Nov. 2026", "Rəşad Əliyev", "Vüsal"),
                groupCard("13 Nov. 2026", "Vüsal", "Murad"), groupCard("13 Nov. 2026", "Murad", "Rəşad Əliyev"));
        assertThat(requestedPaths()).isEmpty();

        // act
        clickText("A qrupu");
        clickText(groupA[4]);
        followNavigation();

        // assert
        awaitText("İlqar Həsənov");
        assertThat(visibleText()).contains("Matç haqqında", NEWER, "12 Nov. 2026", "Şəms Quliyeva", "3", "1");
        assertThat(requestedPaths()).containsExactly("/matches/610");

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSingles();
        openSelectedSinglesResults();

        // assert
        assertThat(visibleText()).contains(OFFLINE_SAVED);
        assertGroupOptions("A qrupu");
        assertSinglesGroupRows(groupA);
        assertThat(requestedPaths()).isEmpty();
    }

    private void assertSinglesGroupRows(String... cards) {
        var rows = new ArrayList<>(List.of("Final", singlesCard("18 Nov. 2026", "Finalçı", "Final"),
                "Qrup mərhələsi", "A qrupu", "B qrupu", "Qrup oyunu"));
        rows.addAll(List.of(cards));
        rows.addAll(List.of("Mərhələ göstərilməyib", singlesCard("19 Nov. 2026", "Mərhələsiz", null)));
        assertResultRows(rows.toArray(String[]::new));
    }

    private void assertGroupOptions(String checked) {
        View root = activity().getWindow().getDecorView();
        View heading = findText(root, "Qrup mərhələsi");
        assertThat(ViewCompat.isAccessibilityHeading(heading)).isTrue();
        for (String label : List.of("A qrupu", "B qrupu", "Qrup oyunu")) {
            View option = findText(root, label);
            var accessibility = option.createAccessibilityNodeInfo();
            assertThat(accessibility.isCheckable()).isTrue();
            assertThat(accessibility.isChecked()).isEqualTo(label.equals(checked));
        }
    }

    @Test public void completeLegacySinglesResultsWithoutWebsiteOrderShowUnassignedMatchesOffline() throws Exception {
        // arrange
        givenPublishedTournaments();
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        var event = new EventCatalog.Event(901, NEWER);
        var legacy = new ResultsFeed(List.of(
                savedGroupMatch(611, "17 Nov. 2026", "Elçin", "Erhan"),
                savedGroupMatch(616, "17 Nov. 2026", "Erhan", "Fərid"),
                savedGroupMatch(618, "17 Nov. 2026", "Fərid", "Elçin"),
                savedGroupMatch(610, "16 Nov. 2026", "İlqar Həsənov", "Şəms Quliyeva"),
                savedGroupMatch(612, "16 Nov. 2026", "Şəms Quliyeva", "Məryəm"),
                savedGroupMatch(619, "16 Nov. 2026", "Məryəm", "İlqar Həsənov")),
                new EventCatalog(List.of(event)), List.of(WebsiteSource.eventResultsPage(event)), List.of(), null);
        new SavedDataStore<>(activity(), "tournament-results-901", ResultsFeed.class)
                .write(new SavedData<>(legacy, FixtureApplication.time.millis()));
        FixtureApplication.online = false;
        requestedPaths();

        // act
        openSelectedSinglesResults();

        // assert
        assertResultRows("Qrup mərhələsi", "Qrup oyunu",
                groupCard("17 Nov. 2026", "Elçin", "Erhan"), groupCard("17 Nov. 2026", "Erhan", "Fərid"),
                groupCard("17 Nov. 2026", "Fərid", "Elçin"), groupCard("16 Nov. 2026", "İlqar Həsənov", "Şəms Quliyeva"),
                groupCard("16 Nov. 2026", "Şəms Quliyeva", "Məryəm"), groupCard("16 Nov. 2026", "Məryəm", "İlqar Həsənov"));
        assertThat(visibleText()).contains(OFFLINE_SAVED).doesNotContain(INCOMPLETE);
        assertThat(requestedPaths()).isEmpty();
    }

    private MatchSummary savedGroupMatch(long id, String date, String left, String right) {
        return new MatchSummary(id, List.of(left), List.of(right), date, "3-1", 901, NEWER, false, false, TournamentStage.GROUP);
    }

    private void givenRecentLegacyTournament() throws Exception {
        givenPublishedTournaments();
        var finalPage = org.jsoup.Jsoup.parse(website.get(SINGLES_RESULTS));
        finalPage.select(".pagination").remove();
        website.put(SINGLES_PAGE_TWO, finalPage.outerHtml());
        website.put(SINGLES_RESULTS, "<div id='center'><div class='matches-box'>"
                + singlesResult(611, "17 Nov. 2026", "Qrup A", "Play-in")
                + singlesResult(628, "16 Nov. 2026", "Yarımfinal A", "1/2")
                + "</div></div><ul class='pagination'><li><a href='" + SINGLES_PAGE_TWO + "'>2</a></li></ul>");
        var event = new EventCatalog.Event(901, NEWER);
        var group = new MatchSummary(611, List.of("Qrup A"), List.of("Rəqib"), "17 Nov. 2026", "3-2",
                901, NEWER, false, false, TournamentStage.GROUP);
        var semifinal = new MatchSummary(628, List.of("Yarımfinal A"), List.of("Rəqib"), "16 Nov. 2026", "3-1",
                901, NEWER, false, false, TournamentStage.SEMIFINAL);
        var pending = new ResultsFeed.Page(SINGLES_PAGE_TWO, 901, NEWER, false);
        var partial = new ResultsFeed(List.of(group, semifinal), new EventCatalog(List.of(event)),
                List.of(WebsiteSource.eventResultsPage(event)), List.of(pending), null);
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        new SavedDataStore<>(activity(), "results-events-901", ResultsFeed.class)
                .write(new SavedData<>(partial, FixtureApplication.time.millis()));
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofMinutes(10));
        FixtureApplication.online = false;
        requestedPaths();
    }

    private void openSelectedSinglesResults() throws Exception {
        clickText(NEWER);
        followNavigation();
    }

    private void assertLegacyResultRows() {
        String group = "17 Nov. 2026 · Qrup A — Rəqib · 3-2 · " + NEWER + " · Tək · Turnir · Qrup oyunu";
        assertResultRows("1/2", singlesCard("16 Nov. 2026", "Yarımfinal A", "1/2"), "Qrup mərhələsi", "Qrup oyunu", group);
    }

    private void givenPublishedTournaments() throws Exception {
        prepareResults();
        publishStage("/matches/results/event/901", 601, "Final");
        website.compute("/matches/results/event/901?page=2", (path, body) -> body.replace("16 Nov.", "18 Nov."));
        website.put("/matches/601", html("singles-detail.html").getBody().readUtf8()
                .replace("16 Nov.", "14 Nov.").replace("Duello", NEWER).replace(">1<", ">0<"));
        var doublesPage = org.jsoup.Jsoup.parse(html("duels.html").getBody().readUtf8());
        doublesPage.select("a[href='/matches/502']").remove();
        String doubles = doublesPage.outerHtml().replace("Duello", DOUBLES);
        website.put("/matches/results/event/905", doubles.replace("/matches/501", "/matches/507")
                .replace("15 Nov.", "16 Nov.").replace("3-2", "3-1")
                + "<ul class='pagination'><li><a href='/matches/results/event/905?page=2'>&gt;</a></li></ul>");
        publishStage("/matches/results/event/905", 507, "1/2");
        website.put("/matches/results/event/905?page=2", doubles);
        publishStage("/matches/results/event/905?page=2", 501, "Final");
        website.put("/matches/501", html("doubles-detail.html").getBody().readUtf8());
        website.put(CATALOGUE, """
                {"version":1,"tournaments":[
                  {"id":902,"name":"Bakı Şəxsi Kuboku 2025","format":"singles","start":"2025-11-08","end":"2025-11-08"},
                  {"id":903,"name":"Gəncə Kuboku","format":"singles","start":"2026-10-31","end":"2026-11-15"},
                  {"id":906,"name":"Naməlum Kubok","format":"unknown","start":"2026-11-18","end":"2026-11-18"},
                  {"id":904,"name":"Komanda Liqası","format":"team","start":"2026-11-18","end":"2026-11-18"},
                  {"id":907,"name":"Bakı Qoşa Kuboku 2025","format":"doubles","start":"2025-11-08","end":"2025-11-08"},
                  {"id":905,"name":"Bakı Qoşa Kuboku 2026","format":"doubles","start":"2026-11-15","end":"2026-11-18","pairs":8,"prize":"0 AZN"},
                  {"id":901,"name":"Bakı Şəxsi Kuboku 2026","format":"singles","start":"2026-11-14","end":"2026-11-16","players":24,"prize":"0 AZN"}
                ]}
                """);
    }

    private void givenSinglesStagePages() {
        String path = "/matches/results/event/901";
        String nextPath = path + "?page=2";
        var secondPage = org.jsoup.Jsoup.parse(website.get(path));
        secondPage.select(".pagination").remove();
        secondPage.selectFirst(".matches-box")
                .prepend(singlesResult(608, "16 Nov. 2026", "Yarımfinal C", "1/2"))
                .append(singlesResult(613, "18 Nov. 2026", "Son yarımfinal", "1/2"));
        website.put(nextPath, secondPage.outerHtml());
        website.put(path, "<div id='center'><div class='matches-box'>"
                + singlesResult(611, "17 Nov. 2026", "Qrup A", "Play-in")
                + singlesResult(614, "9 Nov. 2026", "Əvvəlki yarımfinal", "1/2")
                + singlesResult(615, "14 Nov. 2026", "Mərhələsiz matç", "")
                + singlesResult(628, "16 Nov. 2026", "Yarımfinal A", "1/2")
                + singlesResult(616, "12 Nov. 2026", "Üçüncü yer", "3-cü yer oyunu")
                + singlesResult(612, "16 Nov. 2026", "Yarımfinal B", "1/2")
                + singlesResult(617, "17 Nov. 2026", "Onaltıdabir final", "1/16")
                + singlesResult(618, "14 Nov. 2026", "Dörddəbir final", "1/4")
                + singlesResult(619, "18 Nov. 2026", "Naməlum mərhələ", "Dəstək oyunu")
                + singlesResult(620, "17 Nov. 2026", "Səkkizdəbir final", "1/8")
                + "</div></div><ul class='pagination'><li><a href='" + nextPath + "'>2</a></li></ul>");
    }

    private String singlesGroupResult(long id, String date, String left, String right) {
        return singlesResult(id, date, left, right, "Play-in");
    }

    private String groupCard(String date, String left, String right) {
        return date + " · " + left + " — " + right + " · 3-1 · " + NEWER + " · Tək · Turnir · Qrup oyunu";
    }

    private String singlesResult(long id, String date, String player, String stage) {
        return singlesResult(id, date, player, "Rəqib", stage);
    }

    private String singlesResult(long id, String date, String left, String right, String stage) {
        String stageMarkup = stage.isEmpty() ? "" : "<div class='match-box-stage'>" + stage + "</div>";
        return """
                <div><div class='divs-header'>%s</div><div><a href='/matches/%d'><div class='match-box'>
                <div class='col-3'><div>%s</div></div><div class='col-2'><div class='center'>3-1</div></div>
                <div class='col-3'><div>%s</div></div>%s</div></a></div></div>
                """.formatted(date, id, left, right, stageMarkup);
    }

    private String singlesCard(String date, String player, String stage) {
        return date + " · " + player + " — Rəqib · 3-1 · " + NEWER + " · Tək · Turnir"
                + (stage == null ? "" : " · " + stage);
    }

    private MockResponse afterRelease(CountDownLatch release, MockResponse response) {
        try {
            if (release.await(15, TimeUnit.SECONDS)) return response;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return new MockResponse().setResponseCode(500);
    }

    private String updateTime() {
        return ((android.widget.TextView) activity().findViewById(R.id.updated)).getText().toString();
    }

    private void publishCatalogue(String index, String... tournaments) {
        website.put(CATALOGUE, "{\"version\":1,\"firstListed\":{" + index + "},\"tournaments\":["
                + String.join(",", tournaments) + "]}");
    }

    private String tournament(long id, String name, String format) {
        return """
                {"id":%d,"name":"%s","format":"%s","start":"2026-11-15","end":"2026-11-15"}
                """.formatted(id, name, format);
    }

    private void assertCatalogueRequest() throws InterruptedException {
        var request = catalogueServer.takeRequest(3, TimeUnit.SECONDS);
        assertThat(request).isNotNull();
        assertThat(request.getPath()).isEqualTo(CATALOGUE);
    }

    private void openSingles() throws Exception {
        openTournamentList("Şəxsi turnirlər");
    }

    private void openTournamentList(String title) throws Exception {
        clickText("☰");
        clickText(title);
        followNavigation();
    }

    private void searchFor(String query) {
        ((EditText) activity().findViewById(R.id.search)).setText(query);
        layoutTournamentList();
    }

    private void assertResultRows(String... expected) {
        List<String> headings = List.of("Final", "3-cü yer oyunu", "1/2", "1/4", "1/8", "1/16", "Qrup mərhələsi", "Qrup oyunu",
                "Mərhələ göstərilməyib");
        var rowsWithDates = new ArrayList<String>();
        for (String row : expected) {
            rowsWithDates.add(row);
            int dateEnd = row.indexOf(" · ");
            if (dateEnd >= 0) rowsWithDates.add(row.substring(0, dateEnd));
        }
        assertThat(visibleText()).filteredOn(text -> headings.contains(text) || text.matches("[A-Z]+ qrupu")
                || text.matches("\\d{1,2} [A-Z][a-z]{2}\\.? \\d{4}( · .*)?"))
                .containsExactlyElementsOf(rowsWithDates);
    }

    private List<String> tournamentNames() {
        layoutTournamentList();
        return visibleText().stream().filter(List.of(NEWER, OTHER, OLDER, DOUBLES, OLDER_DOUBLES)::contains)
                .collect(java.util.stream.Collectors.toList());
    }

    private void layoutTournamentList() {
        layoutTournamentList(activity().getWindow().getDecorView());
    }

    private void layoutTournamentList(View root) {
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(411, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(891, android.view.View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 411, 891);
    }
}
