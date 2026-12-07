package az.tabletennis;

import static az.tabletennis.SinglesSeasonFixtures.HISTORICAL_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.LEAGUE;
import static az.tabletennis.SinglesSeasonFixtures.OTHER_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.PARTNER;
import static az.tabletennis.SinglesSeasonFixtures.PLAYER;
import static az.tabletennis.SinglesSeasonFixtures.RECAP;
import static az.tabletennis.SinglesSeasonFixtures.SECOND_PAIR_EVENT;
import static org.assertj.core.api.Assertions.assertThat;

import android.view.View;
import android.widget.TextView;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.Test;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h500dp", application = HeadToHeadWorkflowTest.IndexFixtureApplication.class)
public class SinglesSeasonWorkflowTest extends ProductUiScenario {
    private static final String VERIFIED = "Mənbənin yenilənmə tarixi: 01.01.2027";
    private static final String RESULT = "01 Jan. 2027 · Liqa rəqibi — " + PLAYER + " · 3-2 · Komanda Liqası · Tək · Turnir";
    private static final String DOUBLES_LEAGUE = "02 Jan. 2027 · Liqa rəqibi / Rəqib tərəfdaşı — "
            + PARTNER + " / " + PLAYER + " · 3-2 · Komanda Liqası · Qoşalar · Turnir";

    @Test public void opensTheFullDoublesRecordAndEachDistinctPartnershipFromTheSavedRecap() throws Exception {
        // arrange
        givenPublishedSeason();
        SinglesSeasonFixtures.publishDoubles(website, 2027);

        // act
        openSeason(12);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Şəxsi\n7–1", "Qoşa\n10–2", "Qoşa tərəfdaşları", HISTORICAL_PARTNER_ROW, OTHER_PARTNER_ROW);

        // act
        clickText("Qoşa\n10–2");

        // assert
        assertThat(visibleText()).filteredOn(text -> text.endsWith(" · Qoşalar · Turnir")).hasSize(12);
        assertThat(visibleText()).contains(DOUBLES_LEAGUE).anyMatch(text -> text.contains(SECOND_PAIR_EVENT));

        // act
        activity().onBackPressed();
        clickText(HISTORICAL_PARTNER_ROW);

        // assert
        assertThat(visibleText()).filteredOn(text -> text.endsWith(" · Qoşalar · Turnir")).hasSize(6);
        assertThat(visibleText()).contains(DOUBLES_LEAGUE).noneMatch(text -> text.contains(SECOND_PAIR_EVENT));

        // act
        clickText(DOUBLES_LEAGUE);
        followNavigation();

        // assert
        awaitText(LEAGUE);
        assertThat(text(R.id.match_score_right)).isEqualTo("2");

        // arrange
        SinglesSeasonFixtures.publish(website, 2027, "2027-01-02T05:00:00Z");

        // act
        back();
        activity().findViewById(R.id.refresh).performClick();

        // assert
        awaitText(activity().getString(R.string.data_saved_failure));
        assertThat(visibleText()).contains(VERIFIED, DOUBLES_LEAGUE);

        // arrange
        FixtureApplication.online = false;

        // act
        restart();
        openSeason(12);
        clickText(OTHER_PARTNER_ROW);

        // assert
        assertThat(visibleText()).contains(VERIFIED, activity().getString(R.string.offline_saved));
        assertThat(visibleText()).filteredOn(text -> text.endsWith(" · Qoşalar · Turnir"))
                .hasSize(6).anyMatch(text -> text.contains(SECOND_PAIR_EVENT)).doesNotContain(DOUBLES_LEAGUE);
    }

    @Test public void opensTheBakuSeasonAndReopensItsResultsFromDiskOffline() throws Exception {
        // arrange
        givenPublishedSeason();

        // act
        openSeason(12);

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
        openSeason(12);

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
        openSeason(14);

        // assert
        awaitText("Bu mövsüm üçün dərc edilmiş şəxsi nəticə yoxdur.");
        assertThat(visibleText()).contains(PLAYER, VERIFIED, "Şəxsi\n0–0");
        assertThat(activity().findViewById(R.id.retry).getVisibility()).isEqualTo(View.GONE);
    }

    @Test public void aMismatchedProfileIsUnavailableUntilRetryReturnsItsVerifiedRecord() throws Exception {
        // arrange
        givenPublishedSeason();
        String correct = website.get(RECAP);
        website.put(RECAP, correct.replace("\"playerId\":12", "\"playerId\":14"));

        // act
        openSeason(12);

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
        openSeason(12);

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
        openSeason(12);
        awaitText(VERIFIED);
        String refreshed = "Mənbənin yenilənmə tarixi: 02.01.2027";
        var newerIndex = new JSONObject(olderIndex).put("refreshedAt", "2027-01-02T05:00:00Z");
        newerIndex.getJSONObject("players").put("12", 7);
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
        prepareProfile(12, PLAYER);
        prepareProfile(14, PLAYER);
        SinglesSeasonFixtures.publish(website, 2027, "2026-12-31T22:00:00Z");
        openScreen();
    }

    private void openSeason(long player) throws Exception {
        openDirect(ProfileActivity.class, "playerId", player);
        awaitText(PLAYER);
        clickText("Mövsüm");
        followNavigation();
    }

    private String text(int id) {
        return ((TextView) activity().findViewById(id)).getText().toString();
    }
}
