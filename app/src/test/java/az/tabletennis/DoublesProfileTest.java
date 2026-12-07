package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class DoublesProfileTest extends DoublesUiScenario {
    @Test public void profilesKeepExactPodiumFinishesThroughFailedRefreshAndOfflineReopen() throws Exception {
        // arrange
        prepareDoubles();
        website.put("/api/getDuoInfo?id=110", pairInfo(110, 13, "Əli Məmmədov", 12, "İlqar Həsənov")
                .replace("}", ",\"firstPlaceCount\":0,\"secondPlaceCount\":1,\"thirdPlaceCount\":2}"));
        website.compute("/api/getDuoInfo?id=220", (path, body) -> body.replace("}",
                ",\"firstPlaceCount\":1,\"secondPlaceCount\":0,\"thirdPlaceCount\":0}"));
        for (long id : new long[] {110, 220}) {
            website.put("/matches/results/duo/" + id, pairHistory("<div class='no-info'>Matç yoxdur</div>"));
        }
        website.put("/tournaments-v1.json", """
                {"version":1,"tournaments":[
                  {"id":901,"name":"Payız Kuboku","format":"doubles","start":"2026-10-19","end":"2026-10-20",
                   "podium":{"silver":[{"id":12,"name":"İlqar Həsənov"},{"id":13,"name":"Əli Məmmədov"}]}},
                  {"id":902,"name":"Şəhər Kuboku","format":"doubles","start":"2026-10-19","end":"2026-10-20",
                   "podium":{"gold":[{"id":13,"name":"Əli Məmmədov"},{"id":12,"name":"İlqar Həsənov"}],
                             "bronze":[{"id":13,"name":"Əli Məmmədov"}]}},
                  {"id":903,"name":"Yay Kuboku","format":"doubles","start":"2026-07-01","end":"2026-07-01",
                   "podium":{"bronze":[{"id":12,"name":"İlqar Həsənov"},{"id":13,"name":"Əli Məmmədov"}]}},
                  {"id":904,"name":"Başqa qoşanın kuboku","format":"doubles","start":"2026-11-01","end":"2026-11-01",
                   "podium":{"gold":[{"id":12,"name":"İlqar Həsənov"},{"id":11,"name":"Şəms Quliyeva"}]}}
                ]}
                """);

        // act
        openDirect(PairResultsActivity.class, "pairId", 110);

        // assert
        awaitText("Payız Kuboku");
        assertThat(visibleText()).containsSubsequence("Qoşanın medalları", "Bürünc medal: 2", "Nailiyyətlər",
                "Payız Kuboku", "Şəhər Kuboku", "Yay Kuboku", "Tarixçə")
                .contains("20 oktyabr 2026", "1 iyul 2026", "Qızıl medal: 0", "Bəzi turnirlər siyahıda yoxdur.")
                .doesNotContain("Başqa qoşanın kuboku", "Nailiyyət məlumatı mövcud deyil.");
        var screen = activity().getWindow().getDecorView();
        assertThat(findText(screen, "2-ci yer, Payız Kuboku, 20 oktyabr 2026")).isNotNull();
        assertThat(findText(screen, "1-ci yer, Şəhər Kuboku, 20 oktyabr 2026")).isNotNull();
        assertThat(findText(screen, "3-cü yer, Yay Kuboku, 1 iyul 2026")).isNotNull();

        // act
        back();
        openDirect(PairResultsActivity.class, "pairId", 220);

        // assert
        awaitText("Başqa qoşanın kuboku");
        assertThat(visibleText()).doesNotContain("Payız Kuboku", "Şəhər Kuboku", "Yay Kuboku",
                "Bəzi turnirlər siyahıda yoxdur.");

        // arrange
        website.compute("/tournaments-v1.json", (path, body) -> body.replace("2026-07-01", "2026-07-02"));

        // act
        back();
        openDirect(PairResultsActivity.class, "pairId", 110);
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("2 iyul 2026");
        awaitText(activity().getString(R.string.refresh_success));
        assertThat(visibleText()).doesNotContain("1 iyul 2026");

        // arrange
        responses.put("/tournaments-v1.json", () -> new MockResponse().setResponseCode(503));
        responses.put("/api/getDuoInfo?id=110", () -> new MockResponse().setResponseCode(503));
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));

        // act
        back();
        openDirect(PairResultsActivity.class, "pairId", 110);

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("Payız Kuboku", "Şəhər Kuboku", "Yay Kuboku", "2 iyul 2026", "Bürünc medal: 2");

        // arrange
        FixtureApplication.online = false;

        // act
        back();
        openDirect(PairResultsActivity.class, "pairId", 110);

        // assert
        assertThat(visibleText()).contains("Payız Kuboku", "Şəhər Kuboku", "Yay Kuboku", "2 iyul 2026", "Bürünc medal: 2",
                "Bəzi turnirlər siyahıda yoxdur.", "Matç tarixçəsi");
    }

    @Test public void selectedPartnershipShowsPublishedStandingAndOwnMedalsAfterOfflineRestart() throws Exception {
        // arrange
        prepareDoubles();
        website.compute("/api/getDuoInfo?id=110", (path, body) -> body.replace("}",
                ",\"firstPlaceCount\":9,\"secondPlaceCount\":8,\"thirdPlaceCount\":7}"));
        website.compute("/api/getDuoInfo?id=220", (path, body) -> body.replace("}",
                ",\"firstPlaceCount\":3,\"secondPlaceCount\":0,\"thirdPlaceCount\":1}"));
        website.put("/matches/results/duo/220", pairHistory("<div class='no-info'>Matç yoxdur</div>"));
        openScreen();

        // assert
        awaitText("1. İlqar Həsənov — 800 xal");

        // act
        clickText("Qoşalar");

        // assert
        awaitText("2. İlqar Həsənov / Şəms Quliyeva — 800 xal");

        // act
        clickText("2. İlqar Həsənov / Şəms Quliyeva — 800 xal");
        followNavigation();

        // assert
        awaitText("Matç tarixçəsi yoxdur.");
        assertThat(visibleText()).contains("Qoşanın profili", "İlqar Həsənov", "Şəms Quliyeva", "800 xal",
                "Reytinqdə yer: #2", "Qızıl medal: 3", "Gümüş medal: 0", "Bürünc medal: 1");
        String updated = ((android.widget.TextView) activity().findViewById(R.id.updated)).getText().toString();

        // arrange
        FixtureApplication.online = false;
        FixtureApplication.time = java.time.Clock.offset(FixtureApplication.time, java.time.Duration.ofDays(365));
        server.shutdown();

        // act
        restart();
        clickText("Qoşalar");

        // assert
        awaitText("2. İlqar Həsənov / Şəms Quliyeva — 800 xal");

        // act
        clickText("2. İlqar Həsənov / Şəms Quliyeva — 800 xal");
        followNavigation();

        // assert
        assertThat(visibleText()).contains(updated, "800 xal", "Reytinqdə yer: #2",
                "Qızıl medal: 3", "Gümüş medal: 0", "Bürünc medal: 1", "Matç tarixçəsi yoxdur.");
        assertThat(activity().findViewById(R.id.refresh).isEnabled()).isFalse();
    }

    @Test public void cachedIdentityRefreshesMissingAndZeroMedalsWhileStandingFollowsTheLatestSavedRanking() throws Exception {
        // arrange
        prepareDoubles();
        website.put("/matches/results/duo/110", pairHistory("<div class='no-info'>Matç yoxdur</div>"));
        openScreen();

        // assert
        awaitText("1. İlqar Həsənov — 800 xal");

        // act
        clickText("Qoşalar");

        // assert
        awaitText("1. İlqar Həsənov / Əli Məmmədov — 800 xal");

        // act
        clickText("1. İlqar Həsənov / Əli Məmmədov — 800 xal");
        followNavigation();

        // assert
        awaitText("Matç tarixçəsi yoxdur.");
        assertThat(visibleText()).contains("Qızıl medal: məlumat mövcud deyil",
                "Gümüş medal: məlumat mövcud deyil", "Bürünc medal: məlumat mövcud deyil",
                "Nailiyyət məlumatı mövcud deyil.");
        requestedPaths();

        // arrange
        website.compute("/api/getDuoInfo?id=110", (path, body) -> body.replace("}",
                ",\"firstPlaceCount\":0,\"secondPlaceCount\":0,\"thirdPlaceCount\":0}"));
        FixtureApplication.time = java.time.Clock.offset(FixtureApplication.time, java.time.Duration.ofMinutes(1));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Qızıl medal: 0");
        assertThat(visibleText()).contains("Gümüş medal: 0", "Bürünc medal: 0").doesNotContain("Nailiyyətlər");
        assertThat(requestedPaths()).contains("/api/getDuoInfo?id=110").doesNotContain("/players/duos");

        // arrange
        website.put("/api/getDuoInfo?id=110", pairInfo(110, 13, "Əli Məmmədov", 12, "İlqar Həsənov")
                .replace("}", ",\"firstPlaceCount\":4,\"secondPlaceCount\":null}"));
        FixtureApplication.time = java.time.Clock.offset(FixtureApplication.time, java.time.Duration.ofMinutes(1));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Qızıl medal: 4");
        assertThat(visibleText()).contains("Gümüş medal: məlumat mövcud deyil", "Bürünc medal: məlumat mövcud deyil",
                "Nailiyyətlər", "Bəzi turnirlər siyahıda yoxdur.");
        String profileUpdated = ((android.widget.TextView) activity().findViewById(R.id.updated)).getText().toString();

        // arrange
        website.put("/players/duos", "<div id='center'><div class='ranking-page-list'>"
                + pairRow(220, 1, 900) + pairRow(330, 2, 850) + pairRow(110, 4, 801) + "</div></div>");
        FixtureApplication.time = java.time.Clock.offset(FixtureApplication.time, java.time.Duration.ofMinutes(1));

        // act
        back();
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("4. İlqar Həsənov / Əli Məmmədov — 801 xal, 3 pillə geriləyib");
        requestedPaths();

        // act
        clickText("4. İlqar Həsənov / Əli Məmmədov — 801 xal, 3 pillə geriləyib");
        followNavigation();

        // assert
        assertThat(visibleText()).contains(profileUpdated, "Qızıl medal: 4");
        assertThat(activity().<android.widget.TextView>findViewById(R.id.profile_points).getText().toString()).isEqualTo("801");
        assertThat(activity().findViewById(R.id.profile_points).getContentDescription().toString()).isEqualTo("801 xal");
        assertThat(activity().<android.widget.TextView>findViewById(R.id.pair_position).getText().toString()).isEqualTo("#4");
        assertThat(activity().findViewById(R.id.pair_position).getContentDescription().toString()).isEqualTo("Reytinqdə yer: #4");
        assertThat(requestedPaths()).isEmpty();
    }

    @Test public void preProfileSavedIdentitiesRankingsAndResultsRemainReadableAndGainMedalsWithoutLosingPages() throws Exception {
        // arrange
        for (String key : new String[] {"duo-110", "doubles-ranking", "duo-results-110"}) {
            try (var input = getClass().getResourceAsStream("/fixtures/legacy-" + key);
                 var output = org.robolectric.RuntimeEnvironment.getApplication()
                         .openFileOutput("saved-" + key, android.content.Context.MODE_PRIVATE)) {
                input.transferTo(output);
            }
        }
        FixtureApplication.online = false;
        openScreen();

        // act
        clickText("Qoşalar");

        // assert
        awaitText("2. İlqar Həsənov / Əli Məmmədov — 800 xal");

        // act
        clickText("2. İlqar Həsənov / Əli Məmmədov — 800 xal");
        followNavigation();

        // assert
        assertThat(visibleText()).contains("800 xal", "Reytinqdə yer: #2", "Qızıl medal: məlumat mövcud deyil",
                "Bu cihazda qoşa üçün reytinq müşahidəsi hələ saxlanmayıb. Qoşa yenilənmiş reytinqdə göründükdə ilk qeyd əlavə olunacaq.",
                "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Kupa · Qoşalar · Turnir",
                "Daha çox yüklə");
        assertThat(activity().<android.view.View>findViewById(R.id.chart)).isNull();
        java.util.ArrayList<android.view.View> pagination = new java.util.ArrayList<>();
        activity().getWindow().getDecorView().findViewsWithText(pagination, "Daha çox yüklə", android.view.View.FIND_VIEWS_WITH_TEXT);
        assertThat(pagination).singleElement().satisfies(view -> assertThat(view.isEnabled()).isFalse());

        // arrange
        FixtureApplication.online = true;
        website.put("/api/getDuoInfo?id=110", pairInfo(110, 12, "İlqar Həsənov", 13, "Əli Məmmədov")
                .replace("}", ",\"firstPlaceCount\":5,\"secondPlaceCount\":2,\"thirdPlaceCount\":1}"));
        website.put("/matches/results/duo/110", pairHistory(pairResult(501, "15 Nov. 2026", "Kupa"))
                + "<ul class='pagination'><li><a href='/matches/results/duo/110?page=2'>2</a></li></ul>");
        website.put("/matches/results/duo/110?page=2", pairHistory(pairResult(502, "14 Nov. 2026", "Duello")));

        // act
        closeProductScreens();
        openDirect(PairResultsActivity.class, "pairId", 110);
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Qızıl medal: 5");
        assertThat(visibleText()).contains("15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Kupa · Qoşalar · Turnir",
                "Daha çox yüklə");
        // Legacy portraits discover optional metadata independently of the mutable medal refresh.
        assertThat(requestedPaths()).containsExactlyInAnyOrder("/api/getDuoInfo?id=110", "/api/getDuoInfo?id=110",
                "/matches/results/duo/110");

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText("14 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Duello · Qoşalar · Duel");
        assertThat(visibleText()).contains("Qızıl medal: 5", "Gümüş medal: 2", "Bürünc medal: 1")
                .doesNotContain("Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/duo/110?page=2");
    }
}
