package az.tabletennis;

import static org.assertj.core.api.Assertions.assertThat;

import android.util.Log;
import android.widget.TextView;
import java.util.Arrays;
import java.util.Collection;
import okhttp3.mockwebserver.MockResponse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = 26, qualifiers = "w411dp-h891dp", application = RankingsUiScenario.FixtureApplication.class)
public class RankingsFailureTest extends RankingsUiScenario {
    private final MockResponse response;
    private final String detail;

    public RankingsFailureTest(String scenario, MockResponse response, String detail) {
        this.response = response;
        this.detail = detail;
    }

    @Parameters(name = "{0}") public static Collection<Object[]> unusableResponses() {
        return Arrays.asList(new Object[][] {
                {"access denied", new MockResponse().setResponseCode(403), "Website HTTP 403"},
                {"access denied via Cloudflare", new MockResponse().setResponseCode(403).setHeader("Server", "cloudflare"),
                        "Website HTTP 403 via Cloudflare"},
                {"Cloudflare challenge", new MockResponse().setResponseCode(403).setHeader("Server", "cloudflare")
                        .setHeader("CF-Mitigated", "challenge"), "Website HTTP 403 (Cloudflare challenge)"},
                {"changed markup", new MockResponse().setBody("<html><body>Sign in to continue</body></html>"),
                        "Missing source rankings"},
                {"partially malformed list", new MockResponse().setBody(
                        AmateurProfileFixtures.AMATEURS.replace("<strong>550</strong>", "<strong>?</strong>")), "Unusable source ranking row"},
                {"missing ranking row", new MockResponse().setBody(
                        AmateurProfileFixtures.AMATEURS.replaceFirst("(?s)<a[^>]+data-place='2'>.*?</a>", "")), "Incomplete source rankings"},
                {"active players only", new MockResponse().setBody(AmateurProfileFixtures.AMATEURS.replace("id='ranking-results'",
                        "id='ranking-results' data-active-since='2026-09-13T12:00:00'")), "Unexpected source ranking selection"},
                {"wrong category", new MockResponse().setBody("<select id='category-filter'><option selected value='pro'>Peşəkarlar</option></select>"
                        + AmateurProfileFixtures.PROFESSIONALS), "Unexpected source ranking selection"},
                {"conflicting source identity", new MockResponse().setBody("<div class='ranking-page-list'>"
                        + "<a href='/players/12'><div class='rank-name'>İlqar Həsənov</div><div class='rank-points'>800 Xal</div></a>"
                        + "<a href='/players/12'><div class='rank-name'>İlqar Həsənov</div><div class='rank-points'>801 Xal</div></a></div>"),
                        "Conflicting source player identity"}
        });
    }

    @Test public void unavailableFirstVisitAndFailedRefreshNeverInventOrReplaceSavedRankings() throws Exception {
        // arrange
        ShadowLog.setLoggable("AmateurRanking", Log.DEBUG);
        server.enqueue(response);

        // act
        openScreen();

        // assert
        awaitText("Həvəskar reytinqini yükləmək üçün internetə qoşulub yenidən cəhd edin.");
        assertThat(((TextView) screen.get().findViewById(R.id.updated)).getText().toString()).isEmpty();
        assertThat(screen.get().findViewById(R.id.retry).isShown()).isTrue();
        assertThat(screen.get().findViewById(R.id.retry).isEnabled()).isTrue();
        assertThat(visibleText()).noneMatch(text -> text.matches("\\d+\\. .* — \\d+ xal"));
        assertThat(ShadowLog.getLogsForTag("AmateurRanking")).extracting(item -> item.msg)
                .containsExactly("Amateur ranking refresh failed: IOException: " + detail);

        // arrange
        server.enqueue(html("amateur.html"));

        // act
        screen.get().findViewById(R.id.retry).performClick();

        // assert
        awaitText("1. İlqar Həsənov — 800 xal");
        assertThat(visibleText()).contains("Məlumat yeniləndi.");
        String successfulUpdate = ((TextView) screen.get().findViewById(R.id.updated)).getText().toString();
        assertThat(successfulUpdate).startsWith("Son uğurlu yenilənmə: ");
        assertThat(ShadowLog.getLogsForTag("AmateurRanking")).extracting(item -> item.msg)
                .contains("Amateur ranking refreshed");

        // arrange
        server.enqueue(response);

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
