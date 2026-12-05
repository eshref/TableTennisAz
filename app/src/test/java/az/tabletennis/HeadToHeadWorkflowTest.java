package az.tabletennis;

import static az.tabletennis.HeadToHeadFixtures.ASHRAF;
import static az.tabletennis.HeadToHeadFixtures.ALIKHAN;
import static az.tabletennis.HeadToHeadFixtures.ALIKHAN_KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_FINAL_DUEL;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_PAGE_TWO_DUEL;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_TEAM_GAME;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_TOURNAMENT;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_NEWER;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_NEWER_REVERSED;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_REVERSED;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_SHARD;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_TEAM_GAME;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_TEAM_GAME_REVERSED;
import static az.tabletennis.HeadToHeadFixtures.ELCHIN;
import static az.tabletennis.HeadToHeadFixtures.ELCHIN_ERHAN;
import static az.tabletennis.HeadToHeadFixtures.ERHAN;
import static az.tabletennis.HeadToHeadFixtures.FIRDOVSI;
import static az.tabletennis.HeadToHeadFixtures.HISTORICAL;
import static az.tabletennis.HeadToHeadFixtures.ILQAR;
import static az.tabletennis.HeadToHeadFixtures.KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.KHAYAL_FIRDOVSI;
import static az.tabletennis.HeadToHeadFixtures.MIDDLE;
import static az.tabletennis.HeadToHeadFixtures.NEWER;
import static az.tabletennis.HeadToHeadFixtures.OLDER;
import static az.tabletennis.HeadToHeadFixtures.SHAKIR;
import static az.tabletennis.HeadToHeadFixtures.VAQIF;
import static az.tabletennis.HeadToHeadFixtures.VAQIF_SHAKIR;
import static az.tabletennis.HeadToHeadFixtures.ZAUR_KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.directory;
import static az.tabletennis.HeadToHeadFixtures.directoryPlayer;
import static az.tabletennis.HeadToHeadFixtures.REFRESH_DATE;
import static az.tabletennis.HeadToHeadFixtures.SINGLES_SHARD;
import static az.tabletennis.HeadToHeadFixtures.publish;
import static org.assertj.core.api.Assertions.assertThat;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.VectorDrawable;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ScrollView;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.EventListener;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okio.Buffer;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h500dp", application = HeadToHeadWorkflowTest.IndexFixtureApplication.class)
public class HeadToHeadWorkflowTest extends ProductUiScenario {
    private static final String MISSING_PORTRAIT = "/portraits/player-115.png";

    public static class IndexFixtureApplication extends RankingsUiScenario.FixtureApplication {
        @Override protected WebsiteClient headToHeadIndexClient() {
            return new WebsiteClient(websiteUrl());
        }
    }

    public static class PortraitFixtureApplication extends IndexFixtureApplication {
        private final CountDownLatch missingPortraitResponse = new CountDownLatch(1);

        @Override WebsiteClient websiteClient() {
            return new WebsiteClient(websiteUrl(), new OkHttpClient.Builder().eventListener(new EventListener() {
                @Override public void callEnd(Call call) {
                    if (MISSING_PORTRAIT.equals(call.request().url().encodedPath())) missingPortraitResponse.countDown();
                }
            }));
        }
    }

    @Test
    @Config(application = PortraitFixtureApplication.class)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void namesakeSuggestionsKeepTheirPortraitsAndSelectionsWhenTheQueryChanges() throws Exception {
        // arrange
        HeadToHeadFixtures.publishNamesakeMeeting(website);
        String available = "/portraits/player-15.png";
        String player = directoryPlayer(15, ASHRAF, available);
        String withPhoto = ASHRAF + " · Profil 15";
        String withoutPhoto = ASHRAF + " · Profil 115";
        website.put("/search?query=s%C9%99f", directory(player, directoryPlayer(115, ASHRAF, "/assets/img/person.png")));
        website.put("/search?query=s%C9%99f%C9%99r", directory(directoryPlayer(115, ASHRAF, MISSING_PORTRAIT), player));
        CountDownLatch releasePhoto = new CountDownLatch(1);
        Bitmap portrait = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
        portrait.eraseColor(Color.BLUE);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        portrait.compress(Bitmap.CompressFormat.PNG, 100, png);
        portrait.recycle();
        responses.put(available, () -> awaitPage(releasePhoto,
                new MockResponse().setHeader("Content-Type", "image/png").setBody(new Buffer().write(png.toByteArray()))));
        responses.put(MISSING_PORTRAIT, () -> new MockResponse().setResponseCode(404));
        var application = (PortraitFixtureApplication) RuntimeEnvironment.getApplication();
        openDirect(HeadToHeadActivity.class, "", 0);

        try {
            // act
            field(R.id.head_to_head_first).setText("Səf");
            advanceDebounce();

            // assert
            awaitText(withPhoto);
            assertThat(requestTo(available)).isEqualTo(available);
            assertThat(visibleText()).containsSequence(withPhoto, withoutPhoto);
            assertThat(suggestionPortrait(withPhoto).getDrawable()).isInstanceOf(VectorDrawable.class);

            // act
            clickText(withPhoto);

            // assert
            assertThat(field(R.id.head_to_head_first).getText().toString()).isEqualTo(ASHRAF);

            // act
            field(R.id.head_to_head_second).setText("Səf");
            advanceDebounce();
            awaitText(withPhoto);
            field(R.id.head_to_head_second).setText("Səfər");
            advanceDebounce();

            // assert
            awaitText(withoutPhoto);
            assertThat(visibleText()).containsSequence(withoutPhoto, withPhoto);
            assertThat(application.missingPortraitResponse.await(5, TimeUnit.SECONDS))
                    .as("the unavailable portrait HTTP response was received").isTrue();
        } finally {
            releasePhoto.countDown();
        }

        // assert
        awaitPortrait(withPhoto);
        assertThat(suggestionPortrait(withoutPhoto).getDrawable()).isInstanceOf(VectorDrawable.class);

        // act
        clickText(withoutPhoto);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).containsSequence("Qələbə sayı", "1–0", ASHRAF, ASHRAF);
        assertThat(matchCards()).containsExactly("18 Nov. 2026 · Əşrəf Səfərov — Əşrəf Səfərov · 3-1 · Liqa · Tək · Turnir");
    }

    @Test public void scrollingToASuggestionRequestsItsPortrait() throws Exception {
        // arrange
        String portrait = "/portraits/player-15.png";
        List<String> directoryRows = new ArrayList<>();
        for (int id = 101; id <= 120; id++) {
            directoryRows.add(directoryPlayer(id, "Səfərov " + id, null));
        }
        directoryRows.add(directoryPlayer(15, ASHRAF, portrait));
        website.put("/search?query=s%C9%99f", directory(directoryRows.toArray(String[]::new)));
        openDirect(HeadToHeadActivity.class, "", 0);

        // act
        field(R.id.head_to_head_first).setText("Səf");
        advanceDebounce();

        // assert
        awaitText(ASHRAF);
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32));
        assertThat(requestTo(portrait)).isNull();

        // act
        ScrollView scroll = activity().findViewById(R.id.main_scroll);
        scroll.scrollTo(0, scroll.getChildAt(0).getHeight());
        // Robolectric updates the scroll offset without dispatching a new frame.
        scroll.getViewTreeObserver().dispatchOnPreDraw();

        // assert
        assertThat(requestTo(portrait)).isEqualTo(portrait);
    }

    @Test public void singlesSearchIncludesTournamentResultsAndOnlyTheSelectedPlayersTeamGame() throws Exception {
        // arrange
        publish(website);
        HeadToHeadFixtures.publishTournamentArchive(website);
        openScreen();

        // act
        clickText("☰");
        clickText("Üz-üzə");
        followNavigation();
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).containsSequence("Qələbə sayı", "3–4", ASHRAF, ILQAR);
        assertThat(matchCards()).containsExactly(ARCHIVE_TOURNAMENT, NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE,
                ARCHIVE_FINAL_DUEL, ARCHIVE_TEAM_GAME, OLDER);

        // act
        clickText(ARCHIVE_TEAM_GAME);
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("12 Nov. 2026");
        assertThat(visibleText()).contains(ASHRAF, ILQAR, "2", "3", "Komanda Liqası");
    }

    @Test public void singlesSearchReturnsTheSameMeetingsInEitherOrderAndKeepsItsPlaceAfterDetails() throws Exception {
        // arrange
        publish(website);
        openScreen();

        // act
        clickText("☰");

        // assert
        assertThat(visibleText()).containsSubsequence("Duellər", "Üz-üzə", "Məxfilik siyasəti");

        // act
        clickText("Üz-üzə");
        followNavigation();
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "Səf", ASHRAF);

        // assert
        assertThat(visibleText()).contains("Tək", "İki fərqli oyunçu seçin.");
        assertThat(searchButton().isEnabled()).isFalse();

        // act
        field(R.id.head_to_head_second).setText(ILQAR);

        // assert
        assertThat(searchButton().isEnabled()).isFalse();

        // act
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).contains(REFRESH_DATE);
        assertThat(visibleText()).containsSequence("Qələbə sayı", "1–4", ASHRAF, ILQAR);
        assertThat(matchCards()).containsExactly(NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE, ARCHIVE_FINAL_DUEL, OLDER);

        // act
        ScrollView scroll = activity().findViewById(R.id.main_scroll);
        scroll.scrollTo(0, 125);
        int position = scroll.getScrollY();
        clickText(OLDER);
        followNavigation();

        // assert
        awaitText("Matç haqqında");
        awaitText("10 Aug. 2021");
        assertThat(visibleText()).contains(ASHRAF, ILQAR, "3", "2");

        // act
        back();
        shadowOf(Looper.getMainLooper()).idle();

        // assert
        assertThat(position).isPositive();
        assertThat(scroll.getScrollY()).isEqualTo(position);
        assertThat(field(R.id.head_to_head_first).getText().toString()).isEqualTo(ASHRAF);
        assertThat(field(R.id.head_to_head_second).getText().toString()).isEqualTo(ILQAR);
        assertThat(matchCards()).containsExactly(NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE, ARCHIVE_FINAL_DUEL, OLDER);

        // act
        pickPlayer(R.id.head_to_head_first, "İlq", ILQAR);
        pickPlayer(R.id.head_to_head_second, "Səf", ASHRAF);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).containsSequence("Qələbə sayı", "4–1", ILQAR, ASHRAF);
        assertThat(matchCards()).containsExactly(NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE, ARCHIVE_FINAL_DUEL, OLDER);
    }

    @Test public void retriesTheSameSinglesSelectionAfterAnUnavailableIndex() throws Exception {
        // arrange
        publish(website);
        responses.put(SINGLES_SHARD, () -> new MockResponse().setResponseCode(503));
        openDirect(HeadToHeadActivity.class, "", 0);

        // act
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlanmadı");
        assertThat(visibleText()).contains("Yenidən cəhd et").doesNotContain("Qələbə sayı", "Matç tapılmadı", REFRESH_DATE);
        assertThat(matchCards()).isEmpty();

        // arrange
        responses.remove(SINGLES_SHARD);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(field(R.id.head_to_head_first).getText().toString()).isEqualTo(ASHRAF);
        assertThat(field(R.id.head_to_head_second).getText().toString()).isEqualTo(ILQAR);
        assertThat(visibleText()).contains(REFRESH_DATE).containsSequence("Qələbə sayı", "1–4", ASHRAF, ILQAR);
        assertThat(matchCards()).containsExactly(NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE, ARCHIVE_FINAL_DUEL, OLDER);
    }

    @Test public void reopensCompletedSinglesWithTheirOriginalDateAndReversedTallyOffline() throws Exception {
        // arrange
        publish(website);
        openDirect(HeadToHeadActivity.class, "", 0);

        // act
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);
        clickText("Axtar");
        awaitText("Axtarış tamamlandı");
        closeProductScreens();
        FixtureApplication.online = false;
        website.clear();
        openDirect(HeadToHeadActivity.class, "", 0);
        pickPlayer(R.id.head_to_head_first, "İlq", ILQAR);
        pickPlayer(R.id.head_to_head_second, "Səf", ASHRAF);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).contains(REFRESH_DATE).containsSequence("Qələbə sayı", "4–1", ILQAR, ASHRAF);
        assertThat(matchCards()).containsExactly(NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE, ARCHIVE_FINAL_DUEL, OLDER);
    }

    @Test public void unavailableIndexReopensTheLatestCompletedSearchForTheMatchup() throws Exception {
        // arrange
        publish(website);
        openDirect(HeadToHeadActivity.class, "", 0);
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);
        clickText("Axtar");
        awaitText(REFRESH_DATE);

        HeadToHeadFixtures.publishTournamentArchive(website);
        String updatedShard = new JSONObject(website.get(SINGLES_SHARD))
                .put("refreshedAt", "2026-11-20T04:23:00Z").toString();
        website.put(SINGLES_SHARD, updatedShard);
        clickText("Axtar");
        String updatedDate = "Mənbənin yenilənmə tarixi: 20.11.2026";
        awaitText(updatedDate);
        closeProductScreens();
        responses.put(SINGLES_SHARD, () -> new MockResponse().setResponseCode(503));
        responses.put("/search?query=s%C9%99f", () -> new MockResponse().setResponseCode(503));
        website.put("/search?query=ilq", directory(directoryPlayer(113, ILQAR, null)));
        openDirect(HeadToHeadActivity.class, "", 0);

        // act
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR + " · Profil 13");
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).contains(updatedDate).containsSequence("Qələbə sayı", "3–4", ASHRAF, ILQAR);
        assertThat(matchCards()).containsExactly(ARCHIVE_TOURNAMENT, NEWER, ARCHIVE_PAGE_TWO_DUEL, MIDDLE,
                ARCHIVE_FINAL_DUEL, ARCHIVE_TEAM_GAME, OLDER);
    }

    @Test public void showsAnEmptyScoreOnlyAfterTheSearchCompletes() throws Exception {
        // arrange
        HeadToHeadFixtures.publishEmptySingles(website);
        CountDownLatch publication = new CountDownLatch(1);
        responses.put(SINGLES_SHARD, () -> awaitPage(publication, new MockResponse().setBody(
                "{\"schema\":1,\"bucket\":13,\"matches\":[]}")));
        openScreen();

        // act
        clickText("☰");
        clickText("Üz-üzə");
        followNavigation();
        pickPlayer(R.id.head_to_head_first, "Səf", ASHRAF);
        pickPlayer(R.id.head_to_head_second, "İlq", ILQAR);

        // act & assert
        try {
            clickText("Axtar");
            assertThat(visibleText()).contains("Axtarış davam edir").doesNotContain("Qələbə sayı", "0–0", "Matç tapılmadı");
        } finally {
            publication.countDown();
        }

        // assert
        awaitText("Axtarış tamamlanmadı");
        assertThat(visibleText()).doesNotContain("Qələbə sayı", "0–0", "Matç tapılmadı");

        // arrange
        responses.remove(SINGLES_SHARD);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("Matç tapılmadı");
        assertThat(visibleText()).contains(REFRESH_DATE).containsSubsequence("Qələbə sayı", "0–0", "Matç tapılmadı");
        assertThat(matchCards()).isEmpty();

        // arrange
        FixtureApplication.online = false;

        // act
        clickText("Axtar");

        // assert
        awaitText("Matç tapılmadı");
        assertThat(visibleText()).contains(REFRESH_DATE).containsSubsequence("Qələbə sayı", "0–0", "Matç tapılmadı");
    }

    @Test public void doublesSearchFindsTheSameMeetingsInEitherSideOrder() throws Exception {
        // arrange
        HeadToHeadFixtures.publishDoubles(website);
        HeadToHeadFixtures.publishPairDirectory(website);
        responses.put(DOUBLES_SHARD, () -> new MockResponse().setResponseCode(503));
        openScreen();

        // act
        openDoublesTab();
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ELCHIN_ERHAN);
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(ALIKHAN_KHAYAL);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlanmadı");
        assertThat(visibleText()).contains("Yenidən cəhd et").doesNotContain("Qələbə sayı", "Matç tapılmadı", REFRESH_DATE);
        assertThat(matchCards()).isEmpty();

        // arrange
        responses.remove(DOUBLES_SHARD);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).contains(REFRESH_DATE)
                .containsSequence("Qələbə sayı", "2–1", ELCHIN + "\n" + ERHAN, ALIKHAN + "\n" + KHAYAL);
        assertThat(matchCards()).containsExactly(DOUBLES_NEWER_REVERSED, DOUBLES_TEAM_GAME, DOUBLES);

        // act
        openPairPicker(R.id.head_to_head_right_pair);
        findText(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "Seçimi sil").performClick();
        shadowOf(Looper.getMainLooper()).idle();
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ALIKHAN_KHAYAL);
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(ELCHIN_ERHAN);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).containsSequence("Qələbə sayı", "1–2", ALIKHAN + "\n" + KHAYAL, ELCHIN + "\n" + ERHAN);
        assertThat(matchCards()).containsExactly(DOUBLES_NEWER, DOUBLES_TEAM_GAME_REVERSED, DOUBLES_REVERSED);
    }

    @Test public void aMalformedDoublesShardFailsAndAVerifiedEmptyComparisonShowsZeroWins() throws Exception {
        // arrange
        HeadToHeadFixtures.publishDoubles(website);
        HeadToHeadFixtures.publishPairDirectory(website);
        JSONObject shard = new JSONObject(website.get(DOUBLES_SHARD));
        shard.getJSONArray("matches").getJSONObject(1).getJSONArray("right").remove(1);
        website.put(DOUBLES_SHARD, shard.toString());
        openScreen();

        // act
        openDoublesTab();
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ELCHIN_ERHAN);
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(ALIKHAN_KHAYAL);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlanmadı");
        assertThat(visibleText()).contains("Yenidən cəhd et").doesNotContain("Qələbə sayı", "Matç tapılmadı", REFRESH_DATE);
        assertThat(matchCards()).isEmpty();

        // arrange
        HeadToHeadFixtures.publishEmptyDoubles(website);

        // act
        clickText("Yenidən cəhd et");

        // assert
        awaitText("Matç tapılmadı");
        assertThat(visibleText()).contains(REFRESH_DATE).containsSubsequence("Qələbə sayı", "0–0", "Matç tapılmadı");
        assertThat(matchCards()).isEmpty();
    }

    @Test public void historicalDoublesRequireTheSelectedProfilesOnTheirExactSides() throws Exception {
        // arrange
        HeadToHeadFixtures.publishHistoricalDoubles(website);
        HeadToHeadFixtures.publishNamesakePairDirectory(website);
        String historicalOpponent = VAQIF + " · Profil 126 / " + SHAKIR;
        String namesakeOpponent = SHAKIR + " / " + VAQIF + " · Profil 270";
        openScreen();

        // act
        openDoublesTab();
        openPairPicker(R.id.head_to_head_left_pair);
        filterPairs("KƏRİM / xeyal");
        pickPair(KHAYAL_FIRDOVSI);
        openPairPicker(R.id.head_to_head_right_pair);
        filterPairs("ShAK / vaq");

        // assert
        assertThat(pairLabels()).containsExactly(namesakeOpponent, historicalOpponent);

        // act
        pickPair(historicalOpponent);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(matchCards()).containsExactly(HISTORICAL);

        // act
        clickText(HISTORICAL);
        followNavigation();

        // assert
        awaitText("25 Mar. 2026");
        assertThat(visibleText()).contains(KHAYAL, FIRDOVSI, VAQIF, SHAKIR, "3", "1");

        // act
        back();
        recreateProductScreen();

        // assert
        awaitText(KHAYAL_FIRDOVSI);
        assertThat(visibleText()).contains(historicalOpponent);
        assertThat(visibleText()).containsSequence("Qələbə sayı", "1–0", KHAYAL + "\n" + FIRDOVSI, VAQIF + "\n" + SHAKIR);
        assertThat(matchCards()).containsExactly(HISTORICAL);
    }

    @Test public void aFailedPairDirectoryCanReopenACompletedComparisonThroughThePickers() throws Exception {
        // arrange
        HeadToHeadFixtures.publishDoubles(website);
        HeadToHeadFixtures.publishPairDirectory(website);
        openDirect(HeadToHeadActivity.class, "", 0);
        clickText("Qoşalar");
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ELCHIN_ERHAN);
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(ALIKHAN_KHAYAL);
        clickText("Axtar");
        awaitText("Axtarış tamamlandı");
        closeProductScreens();
        responses.put(HeadToHeadFixtures.PAIR_DIRECTORY, () -> new MockResponse().setResponseCode(503));
        responses.put(DOUBLES_SHARD, () -> new MockResponse().setResponseCode(503));
        openDirect(HeadToHeadActivity.class, "", 0);

        // act
        clickText("Qoşalar");
        openPairPicker(R.id.head_to_head_left_pair);

        // assert
        assertThat(pairLabels()).containsExactly(ELCHIN_ERHAN, ALIKHAN_KHAYAL);

        // act
        filterPairs("HESH / elix");
        pickPair(ALIKHAN_KHAYAL);
        openPairPicker(R.id.head_to_head_right_pair);

        // assert
        assertThat(pairLabels()).containsExactly(ELCHIN_ERHAN);

        // act
        pickPair(ELCHIN_ERHAN);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).contains(REFRESH_DATE)
                .containsSequence("Qələbə sayı", "1–2", ALIKHAN + "\n" + KHAYAL, ELCHIN + "\n" + ERHAN);
        assertThat(matchCards()).containsExactly(DOUBLES_NEWER, DOUBLES_TEAM_GAME_REVERSED, DOUBLES_REVERSED);
    }

    @Test public void browsesEligiblePairsAndReplacesEitherSideWithoutLosingTheOther() throws Exception {
        // arrange
        HeadToHeadFixtures.publishDoubles(website);
        HeadToHeadFixtures.publishHistoricalDoubles(website);
        openScreen();

        // act
        openDoublesTab();
        openPairPicker(R.id.head_to_head_right_pair);

        // assert
        assertThat(pairLabels()).isEmpty();
        assertThat(searchButton().isEnabled()).isFalse();

        // arrange
        HeadToHeadFixtures.publishPairDirectory(website);

        // act
        ShadowDialog.getLatestDialog().dismiss();
        clickText("Qoşa siyahısını yenilə");
        openPairPicker(R.id.head_to_head_right_pair);

        // assert
        assertThat(pairLabels()).containsExactly(ALIKHAN_KHAYAL, ELCHIN_ERHAN, ZAUR_KHAYAL, KHAYAL_FIRDOVSI, VAQIF_SHAKIR);
        assertThat(searchButton().isEnabled()).isFalse();

        // act
        filterPairs("hesh");

        // assert
        assertThat(pairLabels()).containsExactly(ALIKHAN_KHAYAL, ZAUR_KHAYAL, KHAYAL_FIRDOVSI);

        // act
        pickPair(ALIKHAN_KHAYAL);
        openPairPicker(R.id.head_to_head_left_pair);

        // assert
        assertThat(pairLabels()).containsExactly(ELCHIN_ERHAN, VAQIF_SHAKIR);

        // act
        pickPair(ELCHIN_ERHAN);
        clickText("Axtar");

        // assert
        awaitText("Axtarış tamamlandı");
        assertThat(visibleText()).containsSequence("Qələbə sayı", "2–1", ELCHIN + "\n" + ERHAN, ALIKHAN + "\n" + KHAYAL);
        assertThat(matchCards()).containsExactly(DOUBLES_NEWER_REVERSED, DOUBLES_TEAM_GAME, DOUBLES);

        // act
        openPairPicker(R.id.head_to_head_right_pair);
        findText(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "Seçimi sil").performClick();
        shadowOf(Looper.getMainLooper()).idle();

        // assert
        assertThat(visibleText()).contains(ELCHIN_ERHAN).doesNotContain(ALIKHAN_KHAYAL, "Qələbə sayı");
        assertThat(searchButton().isEnabled()).isFalse();

        // act
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(VAQIF_SHAKIR);
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ZAUR_KHAYAL);
        clickText("Axtar");

        // assert
        awaitText("Matç tapılmadı");
        assertThat(visibleText()).contains(ZAUR_KHAYAL, VAQIF_SHAKIR, REFRESH_DATE)
                .containsSubsequence("Qələbə sayı", "0–0", "Matç tapılmadı");
        assertThat(matchCards()).isEmpty();
    }

    @Test public void aComparisonCompletedDuringADirectoryOutageImmediatelySuppliesItsSavedPairs() throws Exception {
        // arrange
        HeadToHeadFixtures.publishDoubles(website);
        HeadToHeadFixtures.publishPairDirectory(website);
        openDirect(HeadToHeadActivity.class, "", 0);
        clickText("Qoşalar");
        openPairPicker(R.id.head_to_head_left_pair);
        pickPair(ELCHIN_ERHAN);
        openPairPicker(R.id.head_to_head_right_pair);
        pickPair(ALIKHAN_KHAYAL);
        responses.put(HeadToHeadFixtures.PAIR_DIRECTORY, () -> new MockResponse().setResponseCode(503));
        recreateProductScreen();
        awaitText("Qoşa siyahısını yenilə");

        // act
        clickText("Axtar");
        awaitText("Axtarış tamamlandı");
        openPairPicker(R.id.head_to_head_left_pair);

        // assert
        assertThat(pairLabels()).containsExactly(ELCHIN_ERHAN);
    }

    @Test public void playerDirectoryDistinguishesAFailedLookupFromNoMatchingPlayers() throws Exception {
        // arrange
        publish(website);
        responses.put("/search?query=s%C9%99f", () -> new MockResponse().setResponseCode(503));
        website.put("/search?query=nam%C9%99lum", "<div id='center'><div class='no-info'>"
                + "Axtarış kriteriyalarına uyğun oyunçu tapılmadı.</div></div>");
        openScreen();

        // act
        clickText("☰");
        clickText("Üz-üzə");
        followNavigation();
        field(R.id.head_to_head_first).requestFocus();
        field(R.id.head_to_head_first).setText("Səf");

        advanceDebounce();

        // assert
        awaitText("Oyunçu siyahısı yüklənmədi.");
        assertThat(visibleText()).contains("Yenidən cəhd et");

        // arrange
        responses.remove("/search?query=s%C9%99f");

        // act
        clickText("Yenidən cəhd et");

        advanceDebounce();

        // assert
        awaitText(ASHRAF);

        // act
        field(R.id.head_to_head_first).setText("Naməlum");

        advanceDebounce();

        // assert
        awaitText("Axtarışa uyğun oyunçu tapılmadı.");
        assertThat(visibleText()).doesNotContain(ASHRAF, "Yenidən cəhd et");
        assertThat(searchButton().isEnabled()).isFalse();
    }

    private void advanceDebounce() {
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300));
    }

    private ImageView suggestionPortrait(String label) {
        View suggestion = findText(activity().getWindow().getDecorView(), label);
        return ((View) suggestion.getParent()).findViewById(android.R.id.icon);
    }

    private void awaitPortrait(String label) throws InterruptedException {
        for (int attempt = 0; attempt < 250; attempt++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (suggestionPortrait(label).getDrawable() instanceof BitmapDrawable) break;
            Thread.sleep(20);
        }
        assertThat(suggestionPortrait(label).getDrawable()).isInstanceOfSatisfying(BitmapDrawable.class,
                image -> assertThat(image.getBitmap().getPixel(12, 12)).isEqualTo(Color.BLUE));
    }

    private MockResponse awaitPage(CountDownLatch release, MockResponse response) {
        try {
            if (release.await(15, TimeUnit.SECONDS)) return response;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return new MockResponse().setResponseCode(503);
    }

    private void openDoublesTab() throws Exception {
        clickText("☰");
        clickText("Üz-üzə");
        followNavigation();
        clickText("Qoşalar");
    }

    private void openPairPicker(int id) throws InterruptedException {
        for (int attempt = 0; attempt < 250; attempt++) {
            shadowOf(Looper.getMainLooper()).idle();
            View field = activity().findViewById(id);
            if (field != null && field.isShown()) {
                field.performClick();
                for (int wait = 0; wait < 250; wait++) {
                    shadowOf(Looper.getMainLooper()).idle();
                    var dialog = ShadowDialog.getLatestDialog();
                    if (dialog != null && dialog.isShowing()) return;
                    Thread.sleep(20);
                }
                throw new IllegalStateException("Pair picker did not open for field " + id);
            }
            Thread.sleep(20);
        }
        throw new IllegalStateException("No visible pair picker " + id);
    }

    private void filterPairs(String query) {
        EditText input = ShadowDialog.getLatestDialog().findViewById(R.id.head_to_head_pair_filter);
        input.setText(query);
    }

    private ListView pairList() {
        return ShadowDialog.getLatestDialog().findViewById(R.id.head_to_head_pair_list);
    }

    private List<String> pairLabels() {
        ListView list = pairList();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < list.getCount(); i++) {
            View row = list.getAdapter().getView(i, null, list);
            android.widget.TextView label = row.findViewById(android.R.id.text1);
            labels.add(label.getText().toString());
        }
        return labels;
    }

    private void pickPair(String name) {
        ListView list = pairList();
        int position = pairLabels().indexOf(name);
        if (position < 0) throw new IllegalStateException("No pair option for " + name);
        list.performItemClick(list.getAdapter().getView(position, null, list), position, list.getItemIdAtPosition(position));
    }

    private EditText field(int id) { return activity().findViewById(id); }

    private View searchButton() { return findText(activity().getWindow().getDecorView(), "Axtar"); }

    private void pickPlayer(int id, String query, String fullName) throws InterruptedException {
        field(id).requestFocus();
        field(id).setText(query);
        View fieldGroup = (View) field(id).getParent().getParent();
        View suggestions = fieldGroup.findViewById(R.id.head_to_head_suggestions);
        View suggestion = null;
        for (int attempt = 0; attempt < 250 && suggestion == null; attempt++) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20));
            suggestion = findText(suggestions, fullName);
            if (suggestion == null) Thread.sleep(20);
        }
        if (suggestion == null) throw new IllegalStateException("No player suggestion for " + fullName);
        suggestion.performClick();
    }

    private List<String> matchCards() {
        return visibleText().stream()
                .filter(text -> text.contains(" — ") && (text.endsWith(" · Duel") || text.endsWith(" · Turnir")))
                .toList();
    }

}
