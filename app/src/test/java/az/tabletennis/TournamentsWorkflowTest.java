package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;

import android.widget.EditText;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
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
    private static final String DOUBLES_THIRD_PLACE = "16 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
            + "Şəms Quliyeva / Işıl Əliyeva · 3-1 · " + DOUBLES + " · Qoşalar · Turnir · 3-cü yer oyunu";
    private static final String MENU_DOT = "Əsas menyunu aç, yeni turnirlər var";
    private static final String SINGLES_DOT = "Şəxsi turnirlər, yeni turnirlər var";
    private static final String DOUBLES_DOT = "Qoşa turnirlər, yeni turnirlər var";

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
                "Qrup oyunu", singlesCard("17 Nov. 2026", "Qrup A", "Qrup oyunu"),
                "Mərhələ göstərilməyib", singlesCard("18 Nov. 2026", "Naməlum mərhələ", null),
                singlesCard("14 Nov. 2026", "Mərhələsiz matç", null)
        };
        String thirdPlace = singlesCard("12 Nov. 2026", "Üçüncü yer", "3-cü yer oyunu");
        awaitText(semifinalA);
        var firstPage = new ArrayList<>(List.of("3-cü yer oyunu", thirdPlace, "1/2", semifinalA, semifinalB, earlierSemifinal));
        firstPage.addAll(List.of(otherStages));
        assertResultRows(firstPage.toArray(String[]::new));
        assertThat(visibleText()).contains(NEWER, "Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/901");

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText(MATCH);
        String latestSemifinal = singlesCard("18 Nov. 2026", "Son yarımfinal", "1/2");
        String semifinalC = singlesCard("16 Nov. 2026", "Yarımfinal C", "1/2");
        var bothPages = new ArrayList<>(List.of("Final", MATCH, "3-cü yer oyunu", thirdPlace,
                "1/2", latestSemifinal, semifinalA, semifinalB, semifinalC, earlierSemifinal));
        bothPages.addAll(List.of(otherStages));
        assertResultRows(bothPages.toArray(String[]::new));
        assertThat(visibleText()).doesNotContain("Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/901?page=2");

        // arrange
        website.compute("/matches/results/event/901?page=2", (path, body) -> body.replace("18 Nov.", "19 Nov."));

        // act
        clickText("↻");

        // assert
        String refreshedSemifinal = singlesCard("19 Nov. 2026", "Son yarımfinal", "1/2");
        awaitText(refreshedSemifinal);
        bothPages.set(bothPages.indexOf(latestSemifinal), refreshedSemifinal);
        assertResultRows(bothPages.toArray(String[]::new));
        assertThat(requestedPaths()).containsExactly("/matches/results/event/901", "/matches/results/event/901?page=2");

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

    @Test public void doublesSearchShowsPairsAndOpensTheSelectedTournamentsPublishedResults() throws Exception {
        // arrange
        givenPublishedTournaments();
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
        awaitText(DOUBLES_MATCH);
        assertResultRows("Final", DOUBLES_MATCH);
        assertThat(visibleText()).contains(DOUBLES, "Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/905");

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText(DOUBLES_THIRD_PLACE);
        assertResultRows("Final", DOUBLES_MATCH, "3-cü yer oyunu", DOUBLES_THIRD_PLACE);
        assertThat(visibleText()).doesNotContain("Daha çox yüklə");
        assertThat(requestedPaths()).containsExactly("/matches/results/event/905?page=2");

        // act
        clickText(DOUBLES_MATCH);
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("İlqar Həsənov");
        assertThat(visibleText()).contains("Əli Məmmədov", "Işıl Əliyeva", "3", "2");
        assertThat(requestedPaths()).containsExactly("/matches/501");
    }

    @Test public void failedRefreshAndOfflineRestartPreserveTheCatalogueAndLoadedMatchPages() throws Exception {
        // arrange
        givenPublishedTournaments();
        openScreen();
        awaitText("1. İlqar Həsənov — 800 xal");
        openSingles();
        awaitText(NEWER);
        assertCatalogueRequest();
        clickText(NEWER);
        followNavigation();
        awaitText(MATCH);
        clickText("Daha çox yüklə");
        awaitText(UNSTAGED_MATCH);
        back();
        requestedPaths();
        responses.put(CATALOGUE, () -> new MockResponse().setResponseCode(200).setBody(
                "{\"version\":1,\"tournaments\":[{\"id\":901,\"format\":\"singles\"}]}"));

        // act
        clickText("↻");

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
        assertThat(tournamentNames()).containsExactly(NEWER, OTHER, OLDER);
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

    private void givenPublishedTournaments() throws Exception {
        prepareResults();
        publishStage("/matches/results/event/901", 601, "Final");
        website.compute("/matches/results/event/901?page=2", (path, body) -> body.replace("16 Nov.", "18 Nov."));
        website.put("/matches/601", html("singles-detail.html").getBody().readUtf8()
                .replace("16 Nov.", "14 Nov.").replace("Duello", NEWER).replace(">1<", ">0<"));
        var doublesPage = org.jsoup.Jsoup.parse(html("duels.html").getBody().readUtf8());
        doublesPage.select("a[href='/matches/502']").remove();
        String doubles = doublesPage.outerHtml().replace("Duello", DOUBLES);
        website.put("/matches/results/event/905", doubles
                + "<ul class='pagination'><li><a href='/matches/results/event/905?page=2'>&gt;</a></li></ul>");
        publishStage("/matches/results/event/905", 501, "Final");
        website.put("/matches/results/event/905?page=2", doubles.replace("/matches/501", "/matches/507")
                .replace("15 Nov.", "16 Nov.").replace("3-2", "3-1"));
        publishStage("/matches/results/event/905?page=2", 507, "3-cü yer oyunu");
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

    private String singlesResult(long id, String date, String player, String stage) {
        String stageMarkup = stage.isEmpty() ? "" : "<div class='match-box-stage'>" + stage + "</div>";
        return """
                <div><div class='divs-header'>%s</div><div><a href='/matches/%d'><div class='match-box'>
                <div class='col-3'><div>%s</div></div><div class='col-2'><div class='center'>3-1</div></div>
                <div class='col-3'><div>Rəqib</div></div>%s</div></a></div></div>
                """.formatted(date, id, player, stageMarkup);
    }

    private String singlesCard(String date, String player, String stage) {
        return date + " · " + player + " — Rəqib · 3-1 · " + NEWER + " · Tək · Turnir"
                + (stage == null ? "" : " · " + stage);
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
        List<String> headings = List.of("Final", "3-cü yer oyunu", "1/2", "1/4", "1/8", "1/16", "Qrup oyunu",
                "Mərhələ göstərilməyib");
        var rowsWithDates = new ArrayList<String>();
        for (String row : expected) {
            rowsWithDates.add(row);
            int dateEnd = row.indexOf(" · ");
            if (dateEnd >= 0) rowsWithDates.add(row.substring(0, dateEnd));
        }
        assertThat(visibleText()).filteredOn(text -> headings.contains(text)
                || text.matches("\\d{1,2} [A-Z][a-z]{2}\\.? \\d{4}( · .*)?"))
                .containsExactlyElementsOf(rowsWithDates);
    }

    private List<String> tournamentNames() {
        layoutTournamentList();
        return visibleText().stream().filter(List.of(NEWER, OTHER, OLDER, DOUBLES, OLDER_DOUBLES)::contains)
                .collect(java.util.stream.Collectors.toList());
    }

    private void layoutTournamentList() {
        android.view.View root = activity().getWindow().getDecorView();
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(411, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(891, android.view.View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 411, 891);
    }
}
