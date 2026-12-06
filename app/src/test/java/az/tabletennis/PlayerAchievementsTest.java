package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;

import android.view.View;
import android.widget.TextView;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class PlayerAchievementsTest extends ProductUiScenario {
    @Test public void showsWebsiteMedalsWithCatalogueDatesBetweenTheTwoHistories() throws Exception {
        // arrange
        prepareProfile(12, "İlqar Həsənov");
        publishAchievements("4", medal(903, "Tarixi kubok", "3-cü yer")
                + medal(901, "Payız Kuboku", "2-ci yer") + medal(905, "Şəhər Kuboku", "1-ci yer")
                + medal(902, "Yaz Kuboku", "1-ci yer"));
        website.put("/tournaments-v1.json", """
                {"version":1,"tournaments":[
                  {"id":905,"name":"Şəhər Kuboku","format":"singles","start":"2026-10-20","end":"2026-10-20"},
                  {"id":901,"name":"Catalogue title","format":"singles","start":"2026-10-19","end":"2026-10-20"},
                  {"id":902,"name":"Yaz Kuboku","format":"singles","start":"2026-11-14","end":"2026-11-14"}
                ]}
                """);

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        awaitText("20 oktyabr 2026");
        assertThat(visibleText()).containsSubsequence("Xal tarixçəsi", "Nailiyyətlər",
                "Yaz Kuboku", "14 noyabr 2026", "Payız Kuboku", "20 oktyabr 2026",
                "Şəhər Kuboku", "20 oktyabr 2026", "Tarixi kubok", "Matç tarixçəsi");
        assertMedal("1-ci yer, Yaz Kuboku, 14 noyabr 2026", "1");
        assertMedal("2-ci yer, Payız Kuboku, 20 oktyabr 2026", "2");
        assertMedal("3-cü yer, Tarixi kubok", "3");
    }

    @Test public void pagingAchievementsKeepsOrderAndSurvivesResultsNavigationAndHistoryPaging() throws Exception {
        // arrange
        prepareProfile(12, "İlqar Həsənov");
        prepareResults();
        List<String> names = List.of("Turnir 1", "Turnir 2", "Turnir 3", "Turnir 4", "Turnir 5", "Turnir 6",
                "Turnir 7", "Turnir 8", "Payız Kuboku", "Turnir 10", "Turnir 11");
        StringBuilder rows = new StringBuilder();
        for (int index = 0; index < names.size(); index++) {
            rows.append(medal(index == 8 ? 901 : 920 + index, names.get(index), "1-ci yer"));
        }
        publishAchievements("11", rows.toString());
        website.compute("/matches/results/player/12", (path, body) -> body
                + "<ul class='pagination'><li><a href='/matches/results/player/12?page=2'>2</a></li></ul>");
        website.put("/matches/results/player/12?page=2", html("history.html").getBody().readUtf8()
                .replace("/matches/501", "/matches/511").replace("/matches/502", "/matches/512")
                .replace("Kupa", "Köhnə Kupa"));
        CountDownLatch publishDate = new CountDownLatch(1);
        responses.put("/tournaments-v1.json", () -> {
            try {
                if (!publishDate.await(10, TimeUnit.SECONDS)) return new MockResponse().setResponseCode(503);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return new MockResponse().setResponseCode(503);
            }
            return new MockResponse().setBody("""
                    {"version":1,"tournaments":[
                      {"id":930,"name":"Turnir 11","format":"singles","start":"2026-11-20","end":"2026-11-20"}
                    ]}
                    """);
        });

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        awaitText("Turnir 4");
        assertThat(shownTournaments(names)).containsExactlyElementsOf(names.subList(0, 4));
        assertThat(visibleText()).containsSubsequence("Nailiyyətlər", "4 / 11 turnir", "Turnir 1")
                .doesNotContain("Köhnə Kupa");

        // act
        activity().findViewById(R.id.achievements_more).performClick();

        // assert
        assertThat(shownTournaments(names)).containsExactlyElementsOf(names.subList(0, 9));
        assertThat(visibleText()).contains("9 / 11 turnir").doesNotContain("4 / 11 turnir", "Köhnə Kupa");

        // act
        clickText("1-ci yer, Payız Kuboku");
        followNavigation();

        // assert
        awaitText("Kubok A");
        assertThat(visibleText()).contains("Payız Kuboku", "Səhifə 2 B");

        // arrange
        publishDate.countDown();

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        awaitText("20 noyabr 2026");
        assertThat(shownTournaments(names)).containsExactly("Turnir 11", "Turnir 1", "Turnir 2", "Turnir 3");

        // act
        back();
        back();
        recreateProductScreen();

        // assert
        assertThat(shownTournaments(names)).containsExactlyElementsOf(names.subList(0, 9));

        // act
        activity().findViewById(R.id.match_history_more).performClick();

        // assert
        awaitText("Köhnə Kupa");
        assertThat(shownTournaments(names)).containsExactlyElementsOf(names.subList(0, 9));
        assertThat(visibleText()).contains("9 / 11 turnir");

        // act
        activity().findViewById(R.id.achievements_more).performClick();

        // assert
        assertThat(shownTournaments(names)).containsExactlyElementsOf(names);
        assertThat(activity().findViewById(R.id.achievements_more).isShown()).isFalse();
        assertThat(visibleText()).contains("11 / 11 turnir").doesNotContain("9 / 11 turnir", "Daha çox yüklə");
    }

    @Test public void incompleteListShowsVerifiedRowsAndTheNoteEvenWhenNoRowIsUsable() throws Exception {
        // arrange
        prepareProfile(12, "İlqar Həsənov");
        publishAchievements("3", medal(901, "Payız Kuboku", "2-ci yer")
                + medal(901, "Dublikat", "2-ci yer") + medal(902, "Sıralanmayan", "4-cü yer"));

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        awaitText("Bəzi turnirlər siyahıda yoxdur.");
        assertThat(visibleText()).contains("1 / 1 turnir", "Payız Kuboku")
                .doesNotContain("1 / 3 turnir", "Dublikat", "Sıralanmayan");

        // arrange
        publishAchievements("3", medal(902, "Sıralanmayan", "4-cü yer"));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Məlumat yeniləndi.");
        assertThat(visibleText()).contains("Nailiyyətlər", "Bəzi turnirlər siyahıda yoxdur.", "Matç tarixçəsi")
                .doesNotContain("1 / 1 turnir", "Payız Kuboku", "Sıralanmayan", "Daha çox yüklə");
    }

    @Test public void aLegacyProfileShowsUnavailableUntilTheWebsiteConfirmsZero() throws Exception {
        // arrange
        prepareProfile(12, "İlqar Həsənov");
        try (var input = getClass().getResourceAsStream("/fixtures/legacy-player-profile-12");
             var output = org.robolectric.RuntimeEnvironment.getApplication()
                     .openFileOutput("saved-profile-12", android.content.Context.MODE_PRIVATE)) {
            input.transferTo(output);
        }
        FixtureApplication.online = false;

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        assertThat(visibleText()).contains("800 xal", "Nailiyyətlər", "Nailiyyət məlumatı mövcud deyil.",
                "14 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · Liqa · Tək · Turnir");

        // arrange
        FixtureApplication.online = true;
        publishAchievements("0", "<div class='no-info'>Oyunçunun hələlik heç bir nailiyyəti sistemdə yoxdur.</div>");

        // act
        back();
        openDirect(ProfileActivity.class, "playerId", 12);
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Məlumat yeniləndi.");
        assertThat(visibleText()).contains("800 xal", "Matç tarixçəsi")
                .doesNotContain("Nailiyyətlər", "Nailiyyət məlumatı mövcud deyil.");
    }

    @Test public void savedAchievementsAndDatesRemainThroughUnavailableMarkupFailedRefreshAndOfflineReopen() throws Exception {
        // arrange
        prepareProfile(12, "İlqar Həsənov");
        publishAchievements("1", medal(901, "Payız Kuboku", "2-ci yer"));
        website.put("/tournaments-v1.json", """
                {"version":1,"tournaments":[
                  {"id":901,"name":"Payız Kuboku","format":"singles","start":"2026-10-19","end":"2026-10-20"}
                ]}
                """);

        // act
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        awaitText("20 oktyabr 2026");
        assertThat(visibleText()).contains("Payız Kuboku", "800 xal");

        // arrange
        publishAchievements("2", "");
        website.compute("/players/12", (path, body) -> body
                .replace("<div class=\"divs-header-big\">NAİLİYYƏTLƏR</div><div></div>", ""));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Məlumat yeniləndi.");
        assertThat(visibleText()).contains("Payız Kuboku", "20 oktyabr 2026", "Bəzi turnirlər siyahıda yoxdur.", "Matç tarixçəsi");

        // arrange
        responses.put("/players/12", () -> new MockResponse().setResponseCode(503));
        responses.put("/tournaments-v1.json", () -> new MockResponse().setResponseCode(503));
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(49));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("Payız Kuboku", "20 oktyabr 2026", "Matç tarixçəsi");

        // arrange
        FixtureApplication.online = false;

        // act
        back();
        openDirect(ProfileActivity.class, "playerId", 12);

        // assert
        assertThat(visibleText()).contains("Payız Kuboku", "20 oktyabr 2026", "800 xal", "Matç tarixçəsi");
    }

    private void assertMedal(String announcement, String number) {
        View row = findText(activity().getWindow().getDecorView(), announcement);
        assertThat(row).isNotNull();
        TextView medal = row.findViewById(R.id.achievement_medal);
        assertThat(medal.getText().toString()).isEqualTo(number);
    }

    private List<String> shownTournaments(List<String> names) {
        return visibleText().stream().filter(names::contains).toList();
    }

    private void publishAchievements(String count, String rows) {
        website.put("/players/12", """
                <div id="center"><div class="player-block"><div class="name-div">İlqar Həsənov</div>
                <div class="player-info"><div class="trophies-count"><span class="list-left">Nailiyyət sayı</span>
                <span class="list-right">%s</span></div></div></div><div id="chart-user-id">12</div>
                <div class="divs-header-big">NAİLİYYƏTLƏR</div><div>%s</div></div>
                """.formatted(count, rows));
    }

    private String medal(int event, String name, String place) {
        return """
                <div><a href="/events/%d"><div class="tournament-block"><div class="tournament-head-info">
                <div class="tournament-title">%s</div>
                <div class="tournament-start-date"><span>Yer</span><div><span>%s</span></div></div>
                </div></div></a></div>
                """.formatted(event, name, place);
    }
}
