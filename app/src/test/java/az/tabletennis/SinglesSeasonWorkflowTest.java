package az.tabletennis;

import static az.tabletennis.SeasonProductionFixtures.ETIBAR;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DOUBLES;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DOUBLES_DUEL;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DUELS;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_ID;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_RECAP;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_SINGLES;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_SINGLES_DUEL;
import static az.tabletennis.SinglesSeasonFixtures.HISTORICAL_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.LEAGUE;
import static az.tabletennis.SinglesSeasonFixtures.OTHER_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.PARTNER;
import static az.tabletennis.SinglesSeasonFixtures.PLAYER;
import static az.tabletennis.SinglesSeasonFixtures.RECAP;
import static az.tabletennis.SinglesSeasonFixtures.SECOND_PAIR_EVENT;
import static org.assertj.core.api.Assertions.assertThat;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import org.junit.Test;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowPopupMenu;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h500dp", application = HeadToHeadWorkflowTest.IndexFixtureApplication.class)
public class SinglesSeasonWorkflowTest extends ProductUiScenario {
    private static final String VERIFIED = "Mənbənin yenilənmə tarixi: 01.01.2027";
    private static final String RESULT = "01 Jan. 2027 · Liqa rəqibi — " + PLAYER + " · 3-2 · Komanda Liqası · Tək · Turnir";
    private static final String DOUBLES_LEAGUE = "02 Jan. 2027 · Liqa rəqibi / Rəqib tərəfdaşı — "
            + PARTNER + " / " + PLAYER + " · 3-2 · Komanda Liqası · Qoşalar · Turnir";
    private static final String CATALOGUE = "/tournaments-v1.json";
    private static final String EMPTY_CATALOGUE = "{\"version\":1,\"tournaments\":[]}";

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void sharesTheSelectedHistoricalPosterOnlineAndAfterReopeningOffline() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        prepareProfile(SeasonProductionFixtures.ELCIN_ID, SeasonProductionFixtures.ELCIN);
        SeasonProductionFixtures.publish(website);
        SeasonProductionFixtures.publishPreviousSeason(website);
        SeasonProductionFixtures.publishPodiums(website);
        openScreen();
        openSeason(SeasonProductionFixtures.ELCIN_ID, SeasonProductionFixtures.ELCIN);
        awaitText(SeasonProductionFixtures.DOUBLES_RECORD);
        String historicalHighlight = "Qələbə · 3–2\nPing Pong Club Qoşa Reytinq Turniri\nErhan Əliyev / Elçin Mustafayev";

        // act
        chooseYear(2025);
        awaitText(historicalHighlight);
        clickText("Paylaş");

        // assert
        AlertDialog preview = ShadowAlertDialog.getLatestAlertDialog();
        String summary = """
                Elçin Mustafayev
                2025 mövsümü
                Şəxsi
                0–0
                Qoşa
                3–3
                Qələbə / Məğlubiyyət
                """ + historicalHighlight;
        var image = preview.<ImageView>findViewById(R.id.season_share_image);
        assertThat(image.getContentDescription().toString()).isEqualTo(summary);

        // act
        preview.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Intent share = awaitShare();

        // assert
        Bitmap online = readSharedPoster(share, "movsum-22-2025.png");
        Bitmap displayed = ((BitmapDrawable) image.getDrawable()).getBitmap();
        assertThat(online.sameAs(displayed)).isTrue();
        assertThat(online.getPixel(133, 151)).isEqualTo(activity().getColor(R.color.soft));

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(SeasonProductionFixtures.ELCIN_ID, SeasonProductionFixtures.ELCIN);
        chooseYear(2025);
        awaitText(activity().getString(R.string.offline_saved));
        clickText("Paylaş");

        // assert
        AlertDialog savedPreview = ShadowAlertDialog.getLatestAlertDialog();
        assertThat(savedPreview.<ImageView>findViewById(R.id.season_share_image).getContentDescription().toString())
                .isEqualTo(summary);

        // act
        savedPreview.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Intent savedShare = awaitShare();

        // assert
        assertThat(readSharedPoster(savedShare, "movsum-22-2025.png").sameAs(online)).isTrue();
    }

    @Test public void browsesAndRefreshesAPreviousSeasonFromAnEmptyCurrentSeason() throws Exception {
        // arrange
        givenPublishedSeason();
        String historicalPath = "/singles-season-v1/2026/13.json";
        String dec31Result = "31 Dec. 2026 · Liqa rəqibi — " + PLAYER + " · 3-2 · Komanda Liqası · Tək · Turnir";
        var historical = new JSONObject(website.remove(RECAP).replace("Jan. 2027", "Jan. 2026")
                .replace("01 Jan. 2026", "31 Dec. 2026")).put("year", 2026);
        var coverage = new JSONObject(website.get(SinglesSeasonFixtures.INDEX))
                .put("players", new JSONObject()).put("doublesPlayers", new JSONObject())
                .put("duelPlayers", new JSONObject()).put("previousYears", new JSONObject("""
                        {"13":{"2026":{"singles":8,"doubles":0,"duels":0}}}
                        """));
        website.put(SinglesSeasonFixtures.INDEX, coverage.toString());
        website.put(CATALOGUE, EMPTY_CATALOGUE);

        // act
        openSeason(13);

        // assert
        awaitText(VERIFIED);
        assertThat(text(R.id.season_year_selector)).isEqualTo("2027");
        assertThat(visibleText()).contains("2027 mövsümü", VERIFIED, "Şəxsi\n0–0", activity().getString(R.string.season_no_matches));
        assertThat(visibleText()).doesNotContain("Paylaş");

        // act
        chooseYear(2026);

        // assert
        awaitText(activity().getString(R.string.data_unavailable));
        assertThat(visibleText()).contains("2026 mövsümü", activity().getString(R.string.retry))
                .doesNotContain(VERIFIED, "Şəxsi\n0–0", "Paylaş");

        // arrange
        website.put(historicalPath, historical.toString());

        // act
        clickText(activity().getString(R.string.retry));
        awaitText("Şəxsi\n7–1");
        clickText("Şəxsi\n7–1");
        recreateProductScreen();

        // assert
        awaitText(dec31Result);
        assertThat(visibleText()).contains(VERIFIED, PLAYER + " · 2026 mövsümü").doesNotContain(RESULT, "Paylaş");

        // arrange
        String nextRefresh = "2027-01-02T08:00:00Z";
        historical.getJSONArray("matches").getJSONObject(7).put("score", "2-3");
        website.put(historicalPath, historical.put("refreshedAt", nextRefresh).toString());
        website.put(SinglesSeasonFixtures.INDEX, coverage.put("refreshedAt", nextRefresh).toString());
        FixtureApplication.time = Clock.fixed(Instant.parse("2027-01-02T09:00:00Z"), ZoneOffset.UTC);

        // act
        recreateProductScreen();
        String updated = "Mənbənin yenilənmə tarixi: 02.01.2027";
        awaitText(updated);
        activity().onBackPressed();

        // assert
        assertThat(visibleText()).contains("2026 mövsümü", "Şəxsi\n8–0", updated).doesNotContain(VERIFIED);

        // arrange
        coverage.put("refreshedAt", "2027-01-03T08:00:00Z").put("previousYears", new JSONObject());
        coverage.getJSONObject("players").put("13", 1);
        website.put(SinglesSeasonFixtures.INDEX, coverage.toString());

        // act
        chooseYear(2027);

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains("2027", "2027 mövsümü", VERIFIED);

        // act
        PopupMenu currentYearOnly = showYears();

        // assert
        assertThat(currentYearOnly.getMenu().size()).isEqualTo(1);
        assertThat(currentYearOnly.getMenu().getItem(0).getTitle()).isEqualTo("2027");

        // act
        currentYearOnly.dismiss();

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(13);

        // assert
        assertThat(visibleText()).contains("2027 mövsümü", VERIFIED, "Şəxsi\n0–0");

        // act
        chooseYear(2026);
        clickText("Şəxsi\n8–0");

        // assert
        assertThat(visibleText()).contains(updated, activity().getString(R.string.offline_saved), PLAYER + " · 2026 mövsümü",
                dec31Result.replace("3-2", "2-3")).doesNotContain(dec31Result, VERIFIED);
    }

    @Test public void listsOnlyTheSelectedProfilesDuelAndDatedAchievementYears() throws Exception {
        // arrange
        givenPublishedSeason();
        prepareResults();
        var etibar = SeasonProductionFixtures.ETIBAR_ID;
        prepareProfile(etibar, ETIBAR);
        var matches = new HashMap<String, String>();
        SeasonProductionFixtures.publish(matches);
        var duel = new JSONObject(matches.get(ETIBAR_RECAP)).put("refreshedAt", "2026-12-31T22:00:00Z")
                .put("matches", new JSONArray());
        duel.remove("doublesMatches");
        website.put("/singles-season-v1/2026/20.json", duel.toString());
        var coverage = new JSONObject(website.get(SinglesSeasonFixtures.INDEX));
        coverage.put("previousYears", new JSONObject("""
                {"20":{"2026":{"singles":0,"doubles":0,"duels":2}},
                 "13":{"2023":{"singles":1,"doubles":0,"duels":0}}}
                """));
        website.put(SinglesSeasonFixtures.INDEX, coverage.toString());
        long catalogueDate = Instant.parse("2027-01-03T07:00:00Z").toEpochMilli();
        website.put(CATALOGUE, """
                {"version":1,"sourceObservedAt":%d,"tournaments":[
                 {"id":901,"name":"Yeni il kuboku","format":"singles","start":"2024-12-31","end":"2025-01-01",
                  "podium":{"silver":[{"id":20,"name":"Etibar Yunusov"}]}},
                 {"id":902,"name":"Başqa oyunçunun kuboku","format":"singles","start":"2022-01-01","end":"2022-01-01",
                  "podium":{"silver":[{"id":13,"name":"Etibar Yunusov"}]}}]}
                """.formatted(catalogueDate));

        // act
        openSeason(etibar, ETIBAR);
        awaitText(VERIFIED);
        awaitText("Turnir kataloqunun yenilənmə tarixi: 03.01.2027");
        PopupMenu years = showYears();

        // assert
        assertThat(years.getMenu().size()).isEqualTo(3);
        assertThat(years.getMenu().getItem(0).getTitle()).isEqualTo("2027");
        assertThat(years.getMenu().getItem(1).getTitle()).isEqualTo("2026");
        assertThat(years.getMenu().getItem(2).getTitle()).isEqualTo("2025");

        // act
        selectYear(years, 2026);
        awaitText("Duellər");
        clickText(ETIBAR_DUELS);

        // assert
        assertThat(visibleText()).contains(ETIBAR + " · 2026 mövsümü", ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL)
                .doesNotContain("League 2026", "Yeni il kuboku");

        // act
        activity().onBackPressed();
        chooseYear(2025);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("2025 mövsümü", "Şəxsi\n0–0", "Qoşa\n0–0", "Yeni il kuboku",
                "Turnir kataloqunun yenilənmə tarixi: 03.01.2027").doesNotContain("Duellər", "Başqa oyunçunun kuboku");

        // act
        clickText("2-ci yer\nYeni il kuboku\n1 yanvar 2025");
        followNavigation();

        // assert
        awaitText("Səhifə 2 B");

        // act
        back();

        // assert
        assertThat(visibleText()).contains("2025", "2025 mövsümü", "Yeni il kuboku");
    }

    @Test public void featuresTheMostRecentCompetitionWinAndOpensItsMatch() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        website.put(CATALOGUE, EMPTY_CATALOGUE);
        openScreen();
        String highlight = "Qələbə · 3–0\nTəhsil Qoşa Reytinq Turniri\nMəryəm İmanova / Etibar Yunusov";

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText(highlight);

        // act
        clickText(highlight);
        followNavigation();

        // assert
        awaitText("Təhsil Qoşa Reytinq Turniri");
        assertThat(text(R.id.match_score_left)).isEqualTo("3");
        assertThat(text(R.id.match_score_right)).isEqualTo("0");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(highlight, SeasonProductionFixtures.VERIFIED_DATE);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        assertThat(visibleText()).contains(highlight, SeasonProductionFixtures.VERIFIED_DATE,
                activity().getString(R.string.offline_saved));
    }

    @Test public void featuresTheLowerMatchIdAcrossFormatsWhenCompetitionWinsShareADay() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        website.put(CATALOGUE, EMPTY_CATALOGUE);
        website.compute(ETIBAR_RECAP, (path, body) -> body.replace("10 Feb. 2026", "04 Dec. 2026"));
        openScreen();

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText("Qələbə · 3–2\nLeague 2026\nZabit Bağırov");
    }

    @Test public void keepsLossRecordsAndOmitsTheHighlightWhenOnlyADuelWasWon() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        website.put(CATALOGUE, EMPTY_CATALOGUE);
        var recap = new JSONObject(website.get(ETIBAR_RECAP));
        recap.getJSONArray("matches").getJSONObject(0).put("score", "3-2");
        recap.getJSONArray("doublesMatches").getJSONObject(0).put("score", "0-3");
        website.put(ETIBAR_RECAP, recap.toString());
        openScreen();

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText(SeasonProductionFixtures.VERIFIED_DATE);
        assertThat(visibleText()).contains("Şəxsi\n0–2", "Qoşa\n0–1", "Duellər", "1–1");
        assertThat(activity().<View>findViewById(R.id.season_highlight)).isNull();
    }

    @Test public void featuresTheBestDatedPodiumAndRetainsTheExactPartnershipsOffline() throws Exception {
        // arrange
        prepareResults();
        long catalogueDate = Instant.parse("2027-01-02T07:00:00Z").toEpochMilli();
        website.put(CATALOGUE, """
                {"version":1,"sourceObservedAt":%d,"tournaments":[
                  {"id":905,"name":"Eyni gün kuboku","format":"singles","start":"2027-01-02","end":"2027-01-02",
                   "podium":{"gold":[{"id":13,"name":"İlqar Həsənov"}]}},
                  {"id":901,"name":"Payız Kuboku","format":"singles","start":"2026-12-31","end":"2027-01-02",
                   "podium":{"gold":[{"id":13,"name":"İlqar Həsənov"}]}},
                  {"id":900,"name":"İlk qızıl","format":"doubles","start":"2027-01-01","end":"2027-01-01",
                   "podium":{"gold":[{"id":31,"name":"Tarixi tərəfdaş"},{"id":13,"name":"İlqar Həsənov"}]}},
                  {"id":902,"name":"Şəhər Liqası","format":"doubles","start":"2027-01-12","end":"2027-01-12",
                   "podium":{"silver":[{"id":13,"name":"İlqar Həsənov"},{"id":32,"name":"Yeni tərəfdaş"}],
                             "bronze":[{"id":13,"name":"İlqar Həsənov"}]}},
                  {"id":903,"name":"Keçən ilin kuboku","format":"singles","start":"2026-12-31","end":"2026-12-31",
                   "podium":{"gold":[{"id":13,"name":"İlqar Həsənov"}]}}
                ]}
                """.formatted(catalogueDate));
        givenPublishedSeason();
        String highlight = "1-ci yer\nPayız Kuboku\n2 yanvar 2027";
        String catalogueVerified = "Turnir kataloqunun yenilənmə tarixi: 02.01.2027";

        // act
        openSeason(13);

        // assert
        awaitText(highlight);
        awaitText(VERIFIED);
        assertThat(visibleText()).contains(catalogueVerified, "Nailiyyətlər", "4 / 4 turnir", "Eyni gün kuboku",
                "İlqar Həsənov / Yeni tərəfdaş", "Tarixi tərəfdaş / İlqar Həsənov").doesNotContain("Keçən ilin kuboku");

        // act
        clickText(highlight);
        followNavigation();

        // assert
        awaitText("Səhifə 2 B");
        assertThat(visibleText()).contains("Payız Kuboku");

        // act
        back();
        clickText("2-ci yer, Şəhər Liqası, İlqar Həsənov / Yeni tərəfdaş, 12 yanvar 2027");
        followNavigation();

        // assert
        awaitText("Liqa A");
        assertThat(visibleText()).contains("Şəhər Liqası");

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(13);

        // assert
        assertThat(visibleText()).contains(VERIFIED, catalogueVerified, highlight, "İlqar Həsənov / Yeni tərəfdaş",
                "Tarixi tərəfdaş / İlqar Həsənov", activity().getString(R.string.offline_saved));
    }

    @Test public void aCatalogueRefreshCanAddActivityWithoutReplacingTheVerifiedMatchDate() throws Exception {
        // arrange
        website.put(CATALOGUE, EMPTY_CATALOGUE);
        givenPublishedSeason();
        openSeason(8014);
        awaitText("Bu mövsüm üçün dərc edilmiş şəxsi nəticə yoxdur.");
        awaitText(VERIFIED);
        website.remove(SinglesSeasonFixtures.INDEX);
        long catalogueDate = Instant.parse("2027-01-03T07:00:00Z").toEpochMilli();
        website.put(CATALOGUE, """
                {"version":1,"sourceObservedAt":%d,"tournaments":[
                  {"id":901,"name":"Yeni il kuboku","format":"singles","start":"2026-12-31","end":"2027-01-02",
                   "podium":{"silver":[{"id":8014,"name":"İlqar Həsənov"}]}}
                ]}
                """.formatted(catalogueDate));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("2-ci yer\nYeni il kuboku\n2 yanvar 2027");
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(VERIFIED, "Turnir kataloqunun yenilənmə tarixi: 03.01.2027", "Şəxsi\n0–0")
                .doesNotContain("Bu mövsüm üçün dərc edilmiş şəxsi nəticə yoxdur.");

        // arrange
        long olderDate = Instant.parse("2027-01-02T07:00:00Z").toEpochMilli();
        website.put(CATALOGUE, "{\"version\":1,\"sourceObservedAt\":%d,\"tournaments\":[]}".formatted(olderDate));

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Turnir kataloqu yenilənmədi. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains(VERIFIED, "Turnir kataloqunun yenilənmə tarixi: 03.01.2027",
                "2-ci yer\nYeni il kuboku\n2 yanvar 2027");
    }

    @Test public void confirmsTheCatalogueBeforeUsingAMatchWinAsTheHighlight() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        openScreen();

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText(SeasonProductionFixtures.VERIFIED_DATE);
        awaitText("Nailiyyət məlumatı mövcud deyil.");
        assertThat(activity().<View>findViewById(R.id.season_highlight)).isNull();

        // act
        clickText("Paylaş");

        // assert
        AlertDialog preview = ShadowAlertDialog.getLatestAlertDialog();
        assertThat(preview.<ImageView>findViewById(R.id.season_share_image).getContentDescription().toString())
                .endsWith("Qələbə · 3–0\nTəhsil Qoşa Reytinq Turniri\nMəryəm İmanova / Etibar Yunusov");
        preview.dismiss();

        // arrange
        website.put(CATALOGUE, EMPTY_CATALOGUE);

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Qələbə · 3–0\nTəhsil Qoşa Reytinq Turniri\nMəryəm İmanova / Etibar Yunusov");
        assertThat(visibleText()).doesNotContain("Nailiyyət məlumatı mövcud deyil.");
    }

    @Test public void opensBothDuelFormatsSeparatelyFromCompetitionResultsAndReopensThemOffline() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        openScreen();

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText(SeasonProductionFixtures.VERIFIED_DATE);
        assertThat(visibleText()).contains(ETIBAR_SINGLES, ETIBAR_DOUBLES, "Duellər", "1–1");

        // act
        clickText(ETIBAR_DUELS);

        // assert
        assertThat(visibleText()).contains(ETIBAR + " · 2026 mövsümü");
        assertThat(visibleText()).filteredOn(label -> label.contains(" · Duello · "))
                .containsExactly(ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL);
        assertThat(visibleText()).noneMatch(label -> label.contains(" · Turnir"));

        // act
        clickText(ETIBAR_DOUBLES_DUEL);
        followNavigation();

        // assert
        awaitText("Duello");
        assertThat(text(R.id.match_score_left)).isEqualTo("3");
        assertThat(text(R.id.match_score_right)).isEqualTo("1");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(ETIBAR + " · 2026 mövsümü", ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL);

        // arrange
        String verifiedIndex = website.get(SinglesSeasonFixtures.INDEX);
        String verifiedRecap = website.get(ETIBAR_RECAP);
        var truncatedRecap = new JSONObject(verifiedRecap);
        truncatedRecap.getJSONArray("duelMatches").remove(0);
        website.put(ETIBAR_RECAP, truncatedRecap.toString());

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(SeasonProductionFixtures.VERIFIED_DATE, ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL);

        // arrange
        var legacyIndex = new JSONObject(verifiedIndex);
        legacyIndex.remove("duelPlayers");
        var legacyRecap = new JSONObject(verifiedRecap);
        legacyRecap.remove("duelMatches");
        website.put(SinglesSeasonFixtures.INDEX, legacyIndex.toString());
        website.put(ETIBAR_RECAP, legacyRecap.toString());

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(ETIBAR_ID, ETIBAR);
        clickText(ETIBAR_DUELS);

        // assert
        assertThat(visibleText()).contains(SeasonProductionFixtures.VERIFIED_DATE, activity().getString(R.string.offline_saved),
                ETIBAR_SINGLES_DUEL, ETIBAR_DOUBLES_DUEL);
    }

    @Test public void showsDuelActivityForAPlayerWithoutCompetitionResults() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        var coverage = new JSONObject(website.get(SinglesSeasonFixtures.INDEX));
        coverage.getJSONObject("players").remove("20");
        coverage.getJSONObject("doublesPlayers").remove("20");
        website.put(SinglesSeasonFixtures.INDEX, coverage.toString());
        var recap = new JSONObject(website.get(ETIBAR_RECAP)).put("matches", new JSONArray());
        recap.remove("doublesMatches");
        website.put(ETIBAR_RECAP, recap.toString());
        openScreen();

        // act
        openSeason(ETIBAR_ID, ETIBAR);

        // assert
        awaitText(SeasonProductionFixtures.VERIFIED_DATE);
        assertThat(visibleText()).contains("Şəxsi\n0–0", "Qoşa\n0–0", "Duellər", "1–1")
                .doesNotContain(activity().getString(R.string.season_no_matches));
    }

    @Test public void opensThePublishedDoublesRecordAndFiltersBothProductionPartnerships() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        openScreen();

        // act
        openSeason(SeasonProductionFixtures.ELCIN_ID, SeasonProductionFixtures.ELCIN);

        // assert
        awaitText(SeasonProductionFixtures.VERIFIED_DATE);
        assertThat(visibleText()).contains(SeasonProductionFixtures.ELCIN_RECORD, SeasonProductionFixtures.DOUBLES_RECORD,
                "Qoşa tərəfdaşları", SeasonProductionFixtures.ERHAN, SeasonProductionFixtures.RAHIM, "3–3", "0–1");

        // act
        clickText(SeasonProductionFixtures.DOUBLES_RECORD);

        // assert
        assertThat(visibleText()).filteredOn(text -> text.contains(" · Qoşalar · Turnir")).hasSize(7);
        assertThat(visibleText()).contains(SeasonProductionFixtures.ERHAN_RESULT, SeasonProductionFixtures.RAHIM_EVENT);

        // act
        activity().onBackPressed();
        clickText(SeasonProductionFixtures.ERHAN_ROW);

        // assert
        assertThat(visibleText()).filteredOn(text -> text.contains(" · Qoşalar · Turnir")).hasSize(6);
        assertThat(visibleText()).contains(SeasonProductionFixtures.ERHAN_RESULT).doesNotContain(SeasonProductionFixtures.RAHIM_EVENT);

        // act
        clickText(SeasonProductionFixtures.ERHAN_RESULT);
        followNavigation();

        // assert
        awaitText("Ping Pong Club Qoşa Reytinq Turniri");
        assertThat(text(R.id.match_score_right)).isEqualTo("3");

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(SeasonProductionFixtures.ELCIN_ID, SeasonProductionFixtures.ELCIN);
        clickText(SeasonProductionFixtures.RAHIM_ROW);

        // assert
        assertThat(visibleText()).contains(SeasonProductionFixtures.VERIFIED_DATE, activity().getString(R.string.offline_saved));
        assertThat(visibleText()).filteredOn(text -> text.contains(" · Qoşalar · Turnir"))
                .singleElement().asString().contains(SeasonProductionFixtures.RAHIM_EVENT);
    }

    @Test public void distinguishesSameNamePartnersAndPreservesTheirSavedResultsAfterARefreshWithoutDoubles() throws Exception {
        // arrange
        givenPublishedSeason();
        SinglesSeasonFixtures.publishDoubles(website, 2027);

        // act
        openSeason(13);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Qoşa\n10–2", HISTORICAL_PARTNER_ROW, OTHER_PARTNER_ROW);

        // act
        clickText(HISTORICAL_PARTNER_ROW + " ilə. 5 qələbə, 1 məğlubiyyət.");

        // assert
        assertThat(visibleText()).filteredOn(text -> text.endsWith(" · Qoşalar · Turnir")).hasSize(6);
        assertThat(visibleText()).contains(DOUBLES_LEAGUE).noneMatch(text -> text.contains(SECOND_PAIR_EVENT));

        // arrange
        SinglesSeasonFixtures.publish(website, 2027, "2027-01-02T05:00:00Z");

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(VERIFIED, DOUBLES_LEAGUE);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(13);
        clickText(OTHER_PARTNER_ROW + " ilə. 5 qələbə, 1 məğlubiyyət.");

        // assert
        assertThat(visibleText()).contains(VERIFIED, activity().getString(R.string.offline_saved));
        assertThat(visibleText()).filteredOn(text -> text.endsWith(" · Qoşalar · Turnir"))
                .hasSize(6).anyMatch(text -> text.contains(SECOND_PAIR_EVENT)).doesNotContain(DOUBLES_LEAGUE);
    }

    @Test public void opensTheBakuSeasonAndReopensItsResultsFromDiskOffline() throws Exception {
        // arrange
        givenPublishedSeason();

        // act
        openSeason(13);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains(PLAYER, "2027 mövsümü", "Şəxsi\n7–1");

        // act
        clickText("Şəxsi\n7–1");

        // assert
        awaitText(RESULT);
        assertThat(visibleText()).filteredOn(text -> text.contains(" · Tək · Turnir")).hasSize(8);

        // act
        clickText(RESULT);
        followNavigation();

        // assert
        awaitText(LEAGUE);
        assertThat(text(R.id.match_score_right)).isEqualTo("2");

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(13);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Şəxsi\n7–1", activity().getString(R.string.offline_saved));

        // act
        clickText("Şəxsi\n7–1");

        // assert
        awaitText(RESULT);
        assertThat(visibleText()).contains(VERIFIED, activity().getString(R.string.offline_saved));
    }

    @Test public void aDifferentProfileWithTheSameNameHasItsOwnConfirmedEmptyRecord() throws Exception {
        // arrange
        givenPublishedSeason();

        // act
        openSeason(8014);

        // assert
        awaitText("Bu mövsüm üçün dərc edilmiş şəxsi nəticə yoxdur.");
        assertThat(visibleText()).contains(PLAYER, VERIFIED, "Şəxsi\n0–0");
        assertThat(activity().findViewById(R.id.retry).getVisibility()).isEqualTo(View.GONE);
    }

    @Test public void aMismatchedProfileIsUnavailableUntilRetryReturnsItsVerifiedRecord() throws Exception {
        // arrange
        givenPublishedSeason();
        String correct = website.get(RECAP);
        website.put(RECAP, correct.replace("\"playerId\":13", "\"playerId\":8014"));

        // act
        openSeason(13);

        // assert
        awaitText(activity().getString(R.string.data_unavailable));
        assertThat(visibleText()).doesNotContain(VERIFIED, "Şəxsi\n0–0", "Şəxsi\n7–1");

        // arrange
        website.put(RECAP, correct);

        // act
        clickText(activity().getString(R.string.retry));

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Şəxsi\n7–1");

        // arrange
        website.remove(RECAP);

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(VERIFIED, "Şəxsi\n7–1");
    }

    @Test public void aShardRepeatingOneMatchInPlaceOfAnotherCannotConfirmARecord() throws Exception {
        // arrange
        givenPublishedSeason();
        var shard = new JSONObject(website.get(RECAP));
        JSONArray matches = shard.getJSONArray("matches");
        matches.put(1, matches.getJSONObject(0));
        website.put(RECAP, shard.toString());

        // act
        openSeason(13);

        // assert
        awaitText(activity().getString(R.string.data_unavailable));
        assertThat(visibleText()).contains(activity().getString(R.string.retry))
                .doesNotContain(VERIFIED, "Şəxsi\n7–1", "Şəxsi\n0–0");
    }

    @Test public void thePosterAndResultsShowTheSameRefreshAndKeepItWhenAnOlderResponseArrives() throws Exception {
        // arrange
        givenPublishedSeason();
        String olderIndex = website.get(SinglesSeasonFixtures.INDEX);
        String olderRecap = website.get(RECAP);
        openSeason(13);
        awaitText(VERIFIED);
        String refreshed = "Mənbənin yenilənmə tarixi: 02.01.2027";
        var newerIndex = new JSONObject(olderIndex).put("refreshedAt", "2027-01-02T05:00:00Z");
        newerIndex.getJSONObject("players").put("13", 7);
        var newerRecap = new JSONObject(olderRecap).put("refreshedAt", "2027-01-02T05:00:00Z");
        newerRecap.getJSONArray("matches").remove(7);
        website.put(SinglesSeasonFixtures.INDEX, newerIndex.toString());
        website.put(RECAP, newerRecap.toString());

        // act
        clickText("Şəxsi\n7–1");
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(refreshed);
        assertThat(visibleText()).doesNotContain(RESULT);

        // act
        activity().onBackPressed();

        // assert
        assertThat(visibleText()).contains(refreshed, "Şəxsi\n7–0");

        // arrange
        website.put(SinglesSeasonFixtures.INDEX, olderIndex);
        website.put(RECAP, olderRecap);

        // act
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(refreshed, "Şəxsi\n7–0").doesNotContain(VERIFIED);
    }

    private void givenPublishedSeason() throws Exception {
        FixtureApplication.time = Clock.fixed(Instant.parse("2026-12-31T23:30:00Z"), ZoneOffset.UTC);
        prepareProfile(13, PLAYER);
        prepareProfile(8014, PLAYER);
        SinglesSeasonFixtures.publish(website, 2027, "2026-12-31T22:00:00Z");
        openScreen();
    }

    private void openSeason(long player) throws Exception {
        openSeason(player, PLAYER);
    }

    private void openSeason(long player, String name) throws Exception {
        openDirect(ProfileActivity.class, "playerId", player);
        awaitText(name);
        clickText("Mövsüm");
        followNavigation();
    }

    private PopupMenu showYears() {
        activity().findViewById(R.id.season_year_selector).performClick();
        return ShadowPopupMenu.getLatestPopupMenu();
    }

    private void chooseYear(int year) {
        selectYear(showYears(), year);
    }

    private void selectYear(PopupMenu menu, int year) {
        if (!menu.getMenu().performIdentifierAction(year, 0))
            throw new IllegalStateException("Unavailable season " + year);
        menu.dismiss();
    }

    private Intent awaitShare() throws InterruptedException {
        var shadow = Shadows.shadowOf(activity());
        for (int attempts = 0; attempts < 250; attempts++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Intent started = shadow.getNextStartedActivity();
            if (started != null) return started;
            Thread.sleep(20);
        }
        throw new AssertionError("The poster did not open the Android share sheet");
    }

    private Bitmap readSharedPoster(Intent chooser, String filename) throws Exception {
        assertThat(chooser.getAction()).isEqualTo(Intent.ACTION_CHOOSER);
        assertThat(chooser.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotZero();
        Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        assertThat(send.getAction()).isEqualTo(Intent.ACTION_SEND);
        assertThat(send.getType()).isEqualTo("image/png");
        Uri uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        assertThat(uri.getScheme()).isEqualTo("content");
        assertThat(send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotZero();
        assertThat(send.getClipData().getItemAt(0).getUri()).isEqualTo(uri);
        assertThat(chooser.getClipData().getItemAt(0).getUri()).isEqualTo(uri);
        var resolver = activity().getContentResolver();
        try (var metadata = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            assertThat(metadata.moveToFirst()).isTrue();
            assertThat(metadata.getString(0)).isEqualTo(filename);
        }
        try (var input = resolver.openInputStream(uri)) {
            byte[] bytes = input.readAllBytes();
            assertThat(bytes).startsWith((byte) 137, (byte) 80, (byte) 78, (byte) 71);
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            assertThat(bitmap).isNotNull();
            assertThat(bitmap.getWidth()).isEqualTo(720);
            assertThat(bitmap.getHeight()).isEqualTo(1280);
            return bitmap;
        }
    }

    private String text(int id) {
        return ((TextView) activity().findViewById(id)).getText().toString();
    }
}
