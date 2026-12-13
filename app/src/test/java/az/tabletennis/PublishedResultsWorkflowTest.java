package az.tabletennis;

import static az.tabletennis.PublishedResultsFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

import android.widget.TextView;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class PublishedResultsWorkflowTest extends ProductUiScenario {
    @Test public void duelsCanRetryPageOpenBothMatchFormatsAndPreserveTheLastSuccessfulRefresh() throws Exception {
        // arrange
        String duels = "/matches/duellos";
        String next = "<ul class='pagination'><li class='disabled'><a href='?page=1'>1</a></li>"
                + "<li><a href='?page=2'>2</a></li><li><a href='?page=2'>&gt;</a></li></ul>";
        String firstDay = day("2026-11-16", "16 Nov. 2026", SINGLES_DUEL);
        String secondDay = day("2026-11-15", "15 Nov. 2026", DOUBLES_DUEL);
        String olderDay = day("2026-10-31", "31 Oct. 2026",
                row(490, "Duello", "", List.of("Kamal Əliyev"), 1, 4, List.of("Leyla Qasımova")));
        website.put(duels, page(firstDay + secondDay, next));
        website.put(duels + "?page=2", page(secondDay + olderDay, ""));
        website.put("/matches/502", SINGLES_DETAIL);
        website.put("/matches/501", DOUBLES_DETAIL);
        responses.put(duels, () -> new MockResponse().setResponseCode(503));
        String singles = "16 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · Duello · Tək · Duel";
        String doubles = "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Duello · Qoşalar · Duel";
        String older = "31 Oct. 2026 · Kamal Əliyev — Leyla Qasımova · 1-4 · Duello · Tək · Duel";

        // act
        openScreen();
        activity().findViewById(R.id.open_menu).performClick();
        clickText("Duellər");
        followNavigation();

        // assert
        awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
        assertThat(visibleText()).contains("Yenidən cəhd et");

        // arrange
        responses.remove(duels);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText(singles);
        assertThat(visibleText()).contains(doubles, "Daha çox yüklə").doesNotContain(older);
        String originalUpdate = updatedText();
        assertThat(originalUpdate).startsWith("Son uğurlu yenilənmə:");

        // act
        clickText("Daha çox yüklə");

        // assert
        awaitText(older);
        assertThat(visibleText()).contains(singles, originalUpdate).doesNotContain("Daha çox yüklə");
        assertThat(visibleText().stream().filter(doubles::equals)).containsExactly(doubles);

        // act
        clickText(singles);
        followNavigation();

        // assert
        awaitText("İlqar Həsənov");
        assertScore("3", "1");
        assertThat(visibleText()).contains("Şəms Quliyeva");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(singles, doubles, older);

        // act
        clickText(doubles);
        followNavigation();

        // assert
        awaitText("Işıl Əliyeva");
        assertScore("3", "2");
        assertThat(visibleText()).contains("İlqar Həsənov", "Əli Məmmədov", "Şəms Quliyeva");

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(1));

        // act
        back();
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Məlumat yeniləndi.");
        String refreshed = updatedText();
        assertThat(refreshed).startsWith("Son uğurlu yenilənmə:").isNotEqualTo(originalUpdate);
        assertThat(visibleText()).contains(singles, doubles, older);

        // arrange
        FixtureApplication.time = Clock.offset(FixtureApplication.time, Duration.ofHours(1));
        website.put(duels, page(firstDay.replace("Şəms Quliyeva", "Yalnız ilk səhifədə"), next));
        String malformedScore = day("2026-10-31", "31 Oct. 2026",
                "<a class='match-row' href='/matches/490'><span class='match-board'></span></a>");
        String missingMatch = secondDay.replace("1 matç", "2 matç");
        String unrecognizedDay = secondDay.replace("class='match-day'", "class='unknown-layout'");
        List<String> unusablePages = List.of(page("", ""), page(malformedScore, ""),
                page(missingMatch, ""), page(olderDay + unrecognizedDay, ""));

        for (String unusable : unusablePages) {
            // arrange
            website.put(duels + "?page=2", unusable);

            // act
            activity().findViewById(R.id.refresh).performClick();

            // assert
            awaitText("Yeniləmək mümkün olmadı. Saxlanmış məlumat göstərilir.");
            assertThat(visibleText()).contains(singles, doubles, older, refreshed).doesNotContain("Yalnız ilk səhifədə");
        }

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        activity().findViewById(R.id.open_menu).performClick();
        clickText("Duellər");
        followNavigation();

        // assert
        assertThat(visibleText()).contains(singles, doubles, older, refreshed);
    }

    @Test public void completedTournamentsShowTheirPublishedStagesGroupsAndOlderResults() throws Exception {
        // arrange
        website.put("/tournaments-v1.json", """
                {"version":1,"tournaments":[
                  {"id":901,"name":"Payız Kuboku","format":"singles","start":"2026-11-14","end":"2026-11-16"},
                  {"id":905,"name":"Qoşa Kuboku","format":"doubles","start":"2026-11-14","end":"2026-11-16"}
                ]}
                """);
        String singles = "/matches/results/event/901";
        String doubles = "/matches/results/event/905";
        String singlesFinal = row(502, "Payız Kuboku", "Final", List.of("İlqar Həsənov"), 3, 1, List.of("Şəms Quliyeva"));
        String singlesGroup = row(601, "Payız Kuboku", "Play-in", List.of("Kamal Əliyev"), 3, 0, List.of("Nigar Həsənova"));
        String doublesFinal = row(501, "Qoşa Kuboku", "Final", List.of("İlqar Həsənov", "Əli Məmmədov"),
                3, 2, List.of("Şəms Quliyeva", "Işıl Əliyeva"));
        String doublesGroupA = row(602, "Qoşa Kuboku", "Group A", List.of("Kamal Əliyev", "Nigar Həsənova"),
                1, 3, List.of("İlqar Həsənov", "Əli Məmmədov"));
        String doublesGroupB = row(603, "Qoşa Kuboku", "Group B", List.of("Şəms Quliyeva", "Işıl Əliyeva"),
                3, 0, List.of("Tural Vəliyev", "Leyla Qasımova"));
        String next = "<ul class='pagination'><li><a href='" + singles + "?page=2'>2</a></li></ul>";
        website.put(singles, page(day("2026-11-16", "16 Nov. 2026", singlesFinal), next));
        website.put(singles + "?page=2", page(day("2026-11-14", "14 Nov. 2026", singlesGroup), ""));
        website.put(doubles, page(day("2026-11-15", "15 Nov. 2026", doublesFinal)
                + day("2026-11-14", "14 Nov. 2026", doublesGroupA, doublesGroupB), ""));
        website.put("/matches/502", SINGLES_DETAIL.replace("Duello", "Payız Kuboku"));
        website.put("/matches/501", DOUBLES_DETAIL.replace("Duello", "Qoşa Kuboku"));
        String singlesCard = "16 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · Payız Kuboku · Tək · Turnir · Final";
        String groupACard = "14 Nov. 2026 · Kamal Əliyev / Nigar Həsənova — İlqar Həsənov / Əli Məmmədov · 1-3 · Qoşa Kuboku · Qoşalar · Turnir · Qrup oyunu";
        String groupBCard = "14 Nov. 2026 · Şəms Quliyeva / Işıl Əliyeva — Tural Vəliyev / Leyla Qasımova · 3-0 · Qoşa Kuboku · Qoşalar · Turnir · Qrup oyunu";
        String doublesCard = "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Qoşa Kuboku · Qoşalar · Turnir · Final";

        // act
        openScreen();
        clickText("☰");
        clickText("Şəxsi turnirlər");
        followNavigation();

        // assert
        awaitText("Payız Kuboku");

        // act
        clickText("Payız Kuboku");
        followNavigation();

        // assert
        awaitText(singlesCard);
        assertThat(visibleText()).contains("Final",
                "14 Nov. 2026 · Kamal Əliyev — Nigar Həsənova · 3-0 · Payız Kuboku · Tək · Turnir · Qrup oyunu");
        assertThat(requestedPaths()).containsSubsequence(singles, singles + "?page=2");

        // act
        clickText(singlesCard);
        followNavigation();

        // assert
        awaitText("Şəms Quliyeva");
        assertScore("3", "1");

        // act
        back();
        back();
        back();
        clickText("☰");
        clickText("Qoşa turnirlər");
        followNavigation();

        // assert
        awaitText("Qoşa Kuboku");

        // act
        clickText("Qoşa Kuboku");
        followNavigation();

        // assert
        awaitText(doublesCard);
        assertThat(visibleText()).contains("Final", "A qrupu", "B qrupu", groupACard).doesNotContain(groupBCard);

        // act
        clickText("B qrupu");

        // assert
        assertThat(visibleText()).contains(groupBCard).doesNotContain(groupACard);

        // act
        clickText(doublesCard);
        followNavigation();

        // assert
        awaitText("Işıl Əliyeva");
        assertScore("3", "2");

        // act
        back();

        // assert
        assertThat(visibleText()).contains(doublesCard, groupBCard).doesNotContain(groupACard);
    }

    private String updatedText() {
        return ((TextView) activity().findViewById(R.id.updated)).getText().toString();
    }

    private void assertScore(String left, String right) {
        assertThat(((TextView) activity().findViewById(R.id.match_score_left)).getText().toString()).isEqualTo(left);
        assertThat(((TextView) activity().findViewById(R.id.match_score_right)).getText().toString()).isEqualTo(right);
    }
}
