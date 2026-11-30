package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.widget.EditText;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters;
import org.robolectric.annotation.Config;

@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class DoublesSearchWorkflowTest extends DoublesUiScenario {
    private static final String FIRST_MATCH = "2. Mahir Əliyev / Əşrəf Səfərov — 800 xal";
    private static final String SECOND_MATCH = "4. Əşrəf Məmmədov / Mahir Əliyev — 800 xal";
    private final String query;
    private final List<String> expectedPairs;

    public DoublesSearchWorkflowTest(String query, List<String> expectedPairs) {
        this.query = query;
        this.expectedPairs = expectedPairs;
    }

    @Parameters(name = "{0}") public static List<Object[]> queries() {
        List<String> bothPairs = List.of(FIRST_MATCH, SECOND_MATCH);
        return List.of(
                new Object[]{"Mahir Əşrəf", bothPairs},
                new Object[]{"Mah Əş", bothPairs},
                new Object[]{"Mah Esh", bothPairs},
                new Object[]{"Əşrəf Mahir", bothPairs},
                new Object[]{"Əş Mah", bothPairs},
                new Object[]{"Esh Mah", bothPairs},
                new Object[]{"mAH eS", bothPairs},
                new Object[]{"Mah Əshrəf", bothPairs},
                new Object[]{"  Mahir /\t Əşrəf  ", bothPairs},
                new Object[]{"Mah Əli", bothPairs},
                new Object[]{"ahir şrəf", bothPairs},
                new Object[]{"Mah Esh Memmedov", List.of(SECOND_MATCH)},
                new Object[]{"GOYUSHLU cingiz", List.of("1. Mahir Quliyev / Çingiz Göyüşlü — 850 xal")},
                new Object[]{"GULCIN agayeva", List.of("3. Əşrəf Səfərov / Gülçin Ağayeva — 800 xal")});
    }

    @Test public void searchShowsExactlyTheMatchingPairsInPublishedOrder() throws Exception {
        // arrange
        website.put("/players/duos", "<div id='center'><div class='ranking-page-list'>"
                + pairRow(110, 1, 850) + pairRow(220, 2, 800) + pairRow(330, 3, 800)
                + pairRow(440, 4, 800) + "</div></div>");
        website.put("/api/getDuoInfo?id=110", pairInfo(110, 21, "Mahir Quliyev", 22, "Çingiz Göyüşlü"));
        website.put("/api/getDuoInfo?id=220", pairInfo(220, 23, "Mahir Əliyev", 24, "Əşrəf Səfərov"));
        website.put("/api/getDuoInfo?id=330", pairInfo(330, 24, "Əşrəf Səfərov", 25, "Gülçin Ağayeva"));
        website.put("/api/getDuoInfo?id=440", pairInfo(440, 26, "Əşrəf Məmmədov", 23, "Mahir Əliyev"));
        openScreen();
        clickText("Qoşalar");
        awaitText(FIRST_MATCH);

        // act
        activity().<EditText>findViewById(R.id.search).setText(query);
        shadowOf(Looper.getMainLooper()).idle();

        // assert
        assertThat(visibleText()).filteredOn(text -> text.matches("\\d+\\. .+ / .+ — \\d+ xal"))
                .containsExactlyElementsOf(expectedPairs);
    }
}
