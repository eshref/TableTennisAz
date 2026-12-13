package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;

import android.widget.TextView;
import java.util.Arrays;
import java.util.Collection;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters;
import org.robolectric.annotation.Config;

@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class RankingsFailureTest extends RankingsUiScenario {
    private final int statusCode;
    private final String responseBody;

    public RankingsFailureTest(String scenario, int statusCode, String responseBody) {
        this.statusCode = statusCode;
        this.responseBody = responseBody;
    }

    @Parameters(name = "{0}") public static Collection<Object[]> unusableResponses() {
        return Arrays.asList(new Object[][] {
                {"access denied", 403, "Forbidden"},
                {"changed markup", 200, "<html><body>Sign in to continue</body></html>"},
                {"partially malformed list", 200, AmateurProfileFixtures.AMATEURS.replace("<strong>550</strong>", "<strong>?</strong>")},
                {"missing ranking row", 200, AmateurProfileFixtures.AMATEURS.replaceFirst("(?s)<a[^>]+data-place='2'>.*?</a>", "")},
                {"active players only", 200, AmateurProfileFixtures.AMATEURS.replace("id='ranking-results'",
                        "id='ranking-results' data-active-since='2026-09-13T12:00:00'")},
                {"wrong category", 200, "<select id='category-filter'><option selected value='pro'>Peşəkarlar</option></select>"
                        + AmateurProfileFixtures.PROFESSIONALS},
                {"conflicting source identity", 200, "<div class='ranking-page-list'>"
                        + "<a href='/players/12'><div class='rank-name'>İlqar Həsənov</div><div class='rank-points'>800 Xal</div></a>"
                        + "<a href='/players/12'><div class='rank-name'>İlqar Həsənov</div><div class='rank-points'>801 Xal</div></a></div>"}
        });
    }

    @Test public void unavailableFirstVisitAndFailedRefreshNeverInventOrReplaceSavedRankings() throws Exception {
        // arrange
        server.enqueue(new MockResponse().setResponseCode(statusCode).setBody(responseBody));

        // act
        openScreen();

        // assert
        awaitText("Həvəskar reytinqini yükləmək üçün internetə qoşulub yenidən cəhd edin.");
        assertThat(((TextView) screen.get().findViewById(R.id.updated)).getText().toString()).isEmpty();
        assertThat(screen.get().findViewById(R.id.retry).isShown()).isTrue();
        assertThat(screen.get().findViewById(R.id.retry).isEnabled()).isTrue();
        assertThat(visibleText()).noneMatch(text -> text.matches("\\d+\\. .* — \\d+ xal"));

        // arrange
        server.enqueue(html("amateur.html"));

        // act
        screen.get().findViewById(R.id.retry).performClick();

        // assert
        awaitText("1. İlqar Həsənov — 800 xal");
        assertThat(visibleText()).contains("Məlumat yeniləndi.");
        String successfulUpdate = ((TextView) screen.get().findViewById(R.id.updated)).getText().toString();
        assertThat(successfulUpdate).startsWith("Son uğurlu yenilənmə: ");

        // arrange
        server.enqueue(new MockResponse().setResponseCode(statusCode).setBody(responseBody));

        // act
        screen.get().findViewById(R.id.refresh).performClick();

        // assert
        awaitText("Yeniləmək mümkün olmadı. Saxlanmış reytinq göstərilir.");
        assertThat(visibleText()).contains("1. İlqar Həsənov — 800 xal", "3. Işıl Əliyeva — 600 xal");
        assertThat(((TextView) screen.get().findViewById(R.id.updated)).getText().toString()).isEqualTo(successfulUpdate);

        // act
        screen.pause().stop().destroy();
        FixtureApplication.online = false;
        server.shutdown();
        openScreen();

        // assert
        awaitText("İnternet bağlantısı yoxdur. Saxlanmış məlumat göstərilir.");
        assertThat(visibleText()).contains("1. İlqar Həsənov — 800 xal", "3. Işıl Əliyeva — 600 xal");
        assertThat(((TextView) screen.get().findViewById(R.id.updated)).getText().toString()).isEqualTo(successfulUpdate);
    }
}
