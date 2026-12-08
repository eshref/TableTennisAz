package az.tabletennis;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static az.tabletennis.SeasonProductionFixtures.CLOCK;
import static az.tabletennis.SeasonProductionFixtures.DOUBLES_RECORD;
import static az.tabletennis.SeasonProductionFixtures.ELCIN;
import static az.tabletennis.SeasonProductionFixtures.ELCIN_RECORD;
import static az.tabletennis.SeasonProductionFixtures.ERHAN_RESULT;
import static az.tabletennis.SeasonProductionFixtures.ERHAN_ROW;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DOUBLES;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DOUBLES_DUEL;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_DUELS;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_ID;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_SINGLES;
import static az.tabletennis.SeasonProductionFixtures.ETIBAR_SINGLES_DUEL;
import static az.tabletennis.SeasonProductionFixtures.HISTORICAL_ERHAN_RESULT;
import static az.tabletennis.SeasonProductionFixtures.ILQAR;
import static az.tabletennis.SeasonProductionFixtures.ILQAR_ID;
import static az.tabletennis.SeasonProductionFixtures.ILQAR_RECORD;
import static az.tabletennis.SeasonProductionFixtures.MEDAL_EVENT;
import static az.tabletennis.SeasonProductionFixtures.MEDAL_HIGHLIGHT;
import static az.tabletennis.SeasonProductionFixtures.MEDAL_RESULT;
import static az.tabletennis.SeasonProductionFixtures.OTHER_MEDAL_ROW;
import static az.tabletennis.SeasonProductionFixtures.RAHIM_EVENT;
import static az.tabletennis.SeasonProductionFixtures.RAHIM_ROW;
import static az.tabletennis.SeasonProductionFixtures.SINGLES_EVENT;
import static az.tabletennis.SeasonProductionFixtures.SINGLES_RESULT;
import static az.tabletennis.SeasonProductionFixtures.VERIFIED_DATE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.not;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import android.os.SystemClock;
import android.view.View;
import android.widget.ScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SinglesSeasonDeviceTest {
    @Test public void opensThePosterAndReturnsToTheSameSeasonResult() throws Exception {
        // arrange
        var application = (FixtureTestRunner.FixtureApplication) context().getApplicationContext();
        application.fixtureClock = CLOCK;
        givenPublicProfiles(application);
        try (MockWebServer server = new MockWebServer()) {
            givenPublishedResults(server, application);
            try (ActivityScenario<RankingsActivity> rankings = ActivityScenario.launch(RankingsActivity.class)) {
                // act
                onView(withId(R.id.open_menu)).perform(click());

                // assert
                onView(withId(R.id.my_season)).perform(scrollTo()).check(matches(withText("Mövsümüm")));
                capture("my-season-menu");

                // act
                onView(withId(R.id.my_season)).perform(click());
                searchFor("İlq");

                // assert
                awaitView(withText(ILQAR));
                awaitView(allOf(withId(android.R.id.icon), loadedPortrait()));
                capture("my-season-profile-picker");

                // act
                onView(withText(ILQAR)).perform(click());

                // assert
                awaitView(withText(VERIFIED_DATE));
                onView(withText(ILQAR)).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText(ILQAR_RECORD)));
                onView(withId(R.id.season_year_selector)).check(matches(withText("2026")));

                // act
                chooseYear("2026");

                // assert
                onView(withId(R.id.season_record)).check(matches(withText(ILQAR_RECORD)));

                // act
                onView(withId(R.id.season_record)).perform(scrollTo(), click());
                Matcher<View> singles = dateInResult("15 Nov. 2026", SINGLES_RESULT);
                onView(singles).perform(scrollTo());
                int singlesPosition = scrollPosition();

                // assert
                assertThat(singlesPosition, greaterThan(0));
                onView(singles).check(matches(isDisplayed()));
                capture("season-singles-results");

                // act
                onView(singles).perform(click());

                // assert
                awaitView(withId(R.id.match_score_right));
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("2")));
                onView(withText(SINGLES_EVENT)).check(matches(isDisplayed()));
                capture("season-match-details");

                // act
                pressBack();

                // assert
                onView(singles).check(matches(isDisplayed()));
                assertThat(scrollPosition(), equalTo(singlesPosition));
                capture("season-results-return");

                // act
                pressBack();
                onView(withText(R.string.my_season_change_profile)).perform(scrollTo(), click());
                searchFor("elç");
                awaitView(withText(ELCIN));
                onView(withText(ELCIN)).perform(click());

                // assert
                awaitView(withText(VERIFIED_DATE));
                onView(withText(ELCIN)).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText(ELCIN_RECORD)));
                capture("my-season-changed-profile");

                // act
                pressBack();
                openIlqarProfileSeason();

                // assert
                awaitView(withText(VERIFIED_DATE));
                onView(allOf(withText(R.string.season), not(isDescendantOfA(withId(R.id.main_scroll)))))
                        .check(matches(isDisplayed()));
                onView(withText(ILQAR)).check(matches(isDisplayed()));
                capture("season-other-profile");

                // act
                pressBack();
                pressBack();
                openMySeason();

                // assert
                awaitView(withText(VERIFIED_DATE));
                onView(withText(ELCIN)).check(matches(isDisplayed()));
                onView(withText("2026 mövsümü")).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText(ELCIN_RECORD)));
                onView(withId(R.id.season_doubles_record)).check(matches(withText(DOUBLES_RECORD)));
                awaitView(allOf(loadedPortrait(), isDescendantOfA(withId(R.id.season_poster))));
                awaitView(allOf(loadedPortrait(), isDescendantOfA(withContentDescription(RAHIM_ROW))));
                capture("season-poster");

                // act
                awaitView(allOf(withId(R.id.season_highlight), withText(MEDAL_HIGHLIGHT)), scrollTo());

                // assert
                onView(withId(R.id.season_highlight)).check(matches(withText(MEDAL_HIGHLIGHT)));
                capture("season-medal-highlight");

                // act
                onView(withId(R.id.season_highlight)).perform(click());

                // assert
                awaitView(withContentDescription(MEDAL_RESULT));
                onView(withId(R.id.match_event_name)).check(matches(withText(MEDAL_EVENT)));
                capture("season-medal-tournament");

                // act
                pressBack();
                onView(withContentDescription(OTHER_MEDAL_ROW)).perform(scrollTo());

                // assert
                onView(withContentDescription(OTHER_MEDAL_ROW)).check(matches(isDisplayed()));
                capture("season-achievements");

                // act
                onView(withId(R.id.season_doubles_record)).perform(scrollTo(), click());
                onView(withText(RAHIM_EVENT)).perform(scrollTo());

                // assert
                onView(withText(R.string.season_doubles_results)).check(matches(isDisplayed()));
                onView(withText(RAHIM_EVENT)).check(matches(isDisplayed()));
                capture("season-doubles-results");

                // act
                pressBack();
                onView(withContentDescription(ERHAN_ROW)).perform(scrollTo());

                // assert
                onView(withText(R.string.season_partners)).check(matches(isDisplayed()));
                onView(withContentDescription(ERHAN_ROW)).check(matches(isDisplayed()));
                awaitView(allOf(loadedPortrait(), isDescendantOfA(withContentDescription(RAHIM_ROW))));
                capture("season-doubles-partners");

                // act
                onView(withContentDescription(ERHAN_ROW)).perform(click());
                Matcher<View> doubles = dateInResult("19 Oct. 2026", ERHAN_RESULT);
                onView(doubles).perform(scrollTo());
                int doublesPosition = scrollPosition();

                // assert
                assertThat(doublesPosition, greaterThan(0));
                onView(doubles).check(matches(isDisplayed()));
                onView(withText(RAHIM_EVENT)).check(doesNotExist());
                capture("season-partner-results");

                // act
                onView(doubles).perform(click());

                // assert
                awaitView(withId(R.id.match_score_right));
                onView(withId(R.id.match_score_left)).check(matches(withText("1")));
                onView(withId(R.id.match_score_right)).check(matches(withText("3")));

                // act
                pressBack();

                // assert
                onView(doubles).check(matches(isDisplayed()));
                assertThat(scrollPosition(), equalTo(doublesPosition));
                capture("season-partner-return");

                // act
                pressBack();
                onView(withContentDescription(RAHIM_ROW)).perform(scrollTo(), click());

                // assert
                onView(withText(RAHIM_EVENT)).perform(scrollTo()).check(matches(isDisplayed()));
                onView(doubles).check(doesNotExist());
                capture("season-second-partner-results");

                // act
                pressBack();
                onView(withId(R.id.season_year_selector)).perform(scrollTo()).check(matches(withText("2026")));
                onView(withText(R.string.season)).check(matches(isDisplayed()));
                onView(withId(R.id.season_year_selector)).perform(click());

                // assert
                onView(withText("2025")).inRoot(isPlatformPopup()).check(matches(isDisplayed()));
                capture("season-year-selector", true);

                // act
                onView(withText("2025")).inRoot(isPlatformPopup()).perform(click());

                // assert
                awaitView(allOf(withId(R.id.season_doubles_record), withText("Qoşa\n3–3")), scrollTo());
                onView(withText("2025 mövsümü")).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText("Şəxsi\n0–0")));
                onView(withContentDescription(RAHIM_ROW)).check(doesNotExist());
                capture("season-previous-poster");

                // act
                onView(withContentDescription(ERHAN_ROW)).perform(scrollTo(), click());
                Matcher<View> previousDoubles = dateInResult("19 Oct. 2025", HISTORICAL_ERHAN_RESULT);
                onView(previousDoubles).perform(scrollTo());
                int previousPosition = scrollPosition();

                // assert
                assertThat(previousPosition, greaterThan(0));
                onView(previousDoubles).check(matches(isDisplayed()));
                onView(doubles).check(doesNotExist());
                capture("season-previous-results");

                // act
                onView(previousDoubles).perform(click());
                awaitView(withId(R.id.match_score_right));
                pressBack();

                // assert
                onView(previousDoubles).check(matches(isDisplayed()));
                assertThat(scrollPosition(), equalTo(previousPosition));
                capture("season-previous-return");

                // act
                pressBack();
                chooseYear("2026");
                awaitView(allOf(withId(R.id.season_doubles_record), withText(DOUBLES_RECORD)), scrollTo());
                pressBack();

                // assert
                onView(withId(R.id.search)).check(matches(withText(ILQAR)));

                // act
                openEtibarProfileSeason();

                // assert
                awaitView(withText(VERIFIED_DATE));
                awaitView(allOf(loadedPortrait(), isDescendantOfA(withId(R.id.season_poster))));
                onView(withId(R.id.season_record)).check(matches(withText(ETIBAR_SINGLES)));
                onView(withId(R.id.season_doubles_record)).check(matches(withText(ETIBAR_DOUBLES)));
                onView(withContentDescription(ETIBAR_DUELS)).perform(scrollTo()).check(matches(isDisplayed()));
                capture("season-duels-record");

                // act
                onView(withContentDescription(ETIBAR_DUELS)).perform(click());

                // assert
                onView(withText(R.string.season_duel_results)).check(matches(isDisplayed()));
                onView(withText(ETIBAR + " · 2026 mövsümü")).check(matches(isDisplayed()));
                onView(withContentDescription(ETIBAR_SINGLES_DUEL)).check(matches(isDisplayed()));
                onView(withContentDescription(ETIBAR_DOUBLES_DUEL)).check(matches(isDisplayed()));
                onView(withText("League 2026")).check(doesNotExist());
                capture("season-duel-results");

                // act
                onView(dateInResult("02 Dec. 2026", ETIBAR_DOUBLES_DUEL)).perform(scrollTo(), click());

                // assert
                awaitView(withId(R.id.match_score_right));
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("1")));
                onView(withText("Duello")).check(matches(isDisplayed()));
                capture("season-duel-match");

                // act
                pressBack();

                // assert
                onView(withText(R.string.season_duel_results)).check(matches(isDisplayed()));
                onView(withContentDescription(ETIBAR_DOUBLES_DUEL)).check(matches(isDisplayed()));
                capture("season-duel-return");
            }
        } finally {
            application.fixtureClient = null;
            application.fixtureClock = null;
        }
    }

    @Test public void reopensTheVerifiedRecordAndListAfterAnOfflineRestart() throws Exception {
        // arrange
        assumeTrue("Requires the verifier's offline restart phase",
                "light-offline".equals(InstrumentationRegistry.getArguments().getString("capturePrefix")));
        var application = (FixtureTestRunner.FixtureApplication) context().getApplicationContext();
        application.fixtureClock = CLOCK;
        try (ActivityScenario<RankingsActivity> rankings = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            openMySeason();

            // assert
            onView(withText(VERIFIED_DATE)).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(withText(ELCIN)).check(matches(isDisplayed()));
            onView(withId(R.id.season_doubles_record)).check(matches(withText(DOUBLES_RECORD)));
            awaitView(allOf(loadedPortrait(), isDescendantOfA(withId(R.id.season_poster))));
            capture("season-offline-poster");

            // act
            onView(withId(R.id.season_highlight)).perform(scrollTo());

            // assert
            onView(withId(R.id.season_highlight)).check(matches(withText(MEDAL_HIGHLIGHT)));

            // act
            onView(withContentDescription(OTHER_MEDAL_ROW)).perform(scrollTo());

            // assert
            onView(withContentDescription(OTHER_MEDAL_ROW)).check(matches(isDisplayed()));
            capture("season-offline-achievements");

            // act
            onView(withId(R.id.season_doubles_record)).perform(scrollTo(), click());
            onView(withText(RAHIM_EVENT)).perform(scrollTo());

            // assert
            onView(withText(RAHIM_EVENT)).check(matches(isDisplayed()));
            capture("season-offline-doubles-results");

            // act
            pressBack();
            onView(withContentDescription(ERHAN_ROW)).perform(scrollTo(), click());
            Matcher<View> doubles = dateInResult("19 Oct. 2026", ERHAN_RESULT);
            onView(doubles).perform(scrollTo());

            // assert
            onView(withText(VERIFIED_DATE)).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(doubles).check(matches(isDisplayed()));
            capture("season-offline-partner-results");

            // act
            pressBack();
            chooseYear("2025");
            onView(withContentDescription(ERHAN_ROW)).perform(scrollTo(), click());
            Matcher<View> previousDoubles = dateInResult("19 Oct. 2025", HISTORICAL_ERHAN_RESULT);
            onView(previousDoubles).perform(scrollTo());

            // assert
            onView(withText(VERIFIED_DATE)).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(previousDoubles).check(matches(isDisplayed()));
            onView(doubles).check(doesNotExist());
            capture("season-offline-previous-results");

            // act
            pressBack();
            pressBack();
            openIlqarProfileSeason();
            onView(withId(R.id.season_record)).perform(scrollTo(), click());
            Matcher<View> singles = dateInResult("15 Nov. 2026", SINGLES_RESULT);
            onView(singles).perform(scrollTo());

            // assert
            onView(withText(VERIFIED_DATE)).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(singles).check(matches(isDisplayed()));
            capture("season-offline-results");

            // act
            pressBack();
            pressBack();
            pressBack();
            openEtibarProfileSeason();
            onView(withContentDescription(ETIBAR_DUELS)).perform(scrollTo(), click());

            // assert
            onView(withText(VERIFIED_DATE)).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(withContentDescription(ETIBAR_SINGLES_DUEL)).check(matches(isDisplayed()));
            onView(withContentDescription(ETIBAR_DOUBLES_DUEL)).check(matches(isDisplayed()));
            capture("season-offline-duels");
        } finally {
            application.fixtureClock = null;
        }
    }

    private void givenPublicProfiles(RankingsApplication application) throws Exception {
        application.deleteSharedPreferences("my-season-profile");
        new RankingsStore(application).write(new RankingSnapshot(List.of(
                new RankingSnapshot.Player(ILQAR_ID, ILQAR, 891),
                new RankingSnapshot.Player(ETIBAR_ID, ETIBAR, 850)), application.clock().millis()));
        saveProfile(application, ILQAR_ID, ILQAR, 891, 1);
        saveProfile(application, ETIBAR_ID, ETIBAR, 850, 2);
    }

    private void saveProfile(RankingsApplication application, long id, String name, int points, int position) throws Exception {
        var profile = new PlayerProfile(id, name, points, List.of(), List.of("/matches/results/player/" + id),
                null, "/uploads/players-" + id + "-small.png", position);
        new SavedDataStore<>(application, "profile-" + id, PlayerProfile.class)
                .write(new SavedData<>(profile, application.clock().millis()));
    }

    private void givenPublishedResults(MockWebServer server, FixtureTestRunner.FixtureApplication application)
            throws Exception {
        var pages = new HashMap<String, String>();
        SeasonProductionFixtures.publish(pages);
        SeasonProductionFixtures.publishPreviousSeason(pages);
        SeasonProductionFixtures.publishPodiums(pages);
        var assets = InstrumentationRegistry.getInstrumentation().getContext().getAssets();
        var portraits = new HashMap<String, byte[]>();
        for (var photo : SeasonProductionFixtures.PORTRAITS.entrySet()) {
            try (var input = assets.open(photo.getValue())) {
                portraits.put(photo.getKey(), input.readAllBytes());
            }
        }
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                byte[] image = portraits.get(request.getPath());
                if (image != null) return new MockResponse().setHeader("Content-Type", "image/png")
                        .setBody(new Buffer().write(image));
                String body = pages.get(request.getPath());
                return body == null ? new MockResponse().setResponseCode(404)
                        : new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(body);
            }
        });
        application.hostWebsiteFixtures(server);
    }

    private void openMySeason() {
        onView(withId(R.id.open_menu)).perform(click());
        onView(withId(R.id.my_season)).perform(scrollTo(), click());
    }

    private void openIlqarProfileSeason() {
        openProfileSeason(ILQAR, "1. " + ILQAR + " — 891 xal");
    }

    private void openEtibarProfileSeason() {
        openProfileSeason(ETIBAR, "2. " + ETIBAR + " — 850 xal");
    }

    private void openProfileSeason(String player, String rankingRow) {
        onView(withId(R.id.search)).perform(replaceText(player), closeSoftKeyboard());
        onData(equalTo(rankingRow)).inAdapterView(withId(android.R.id.list)).perform(click());
        awaitView(withId(R.id.profile_season_action));
        onView(withId(R.id.profile_season_action)).perform(scrollTo(), click());
    }

    private void searchFor(String query) {
        onView(withId(R.id.search)).perform(replaceText(query), closeSoftKeyboard());
        onView(withText(R.string.head_to_head_search)).perform(click());
    }

    private void chooseYear(String year) {
        onView(withId(R.id.season_year_selector)).perform(scrollTo(), click());
        onView(withText(year)).inRoot(isPlatformPopup()).perform(click());
    }

    private Matcher<View> dateInResult(String date, String result) {
        return allOf(withText(date), isDescendantOfA(withContentDescription(result)));
    }

    private Matcher<View> loadedPortrait() {
        return new BoundedMatcher<>(PlayerPortraitView.class) {
            @Override public void describeTo(Description description) { description.appendText("loaded player portrait"); }
            @Override protected boolean matchesSafely(PlayerPortraitView portrait) {
                return portrait.getDrawable() instanceof BitmapDrawable;
            }
        };
    }

    private int scrollPosition() {
        int[] position = new int[1];
        onView(withId(R.id.main_scroll)).check((view, failure) -> {
            if (failure != null) throw failure;
            position[0] = ((ScrollView) view).getScrollY();
        });
        return position[0];
    }

    private void awaitView(Matcher<View> matcher, ViewAction... reveal) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                var view = onView(matcher);
                if (reveal.length > 0) view.perform(reveal);
                view.check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private Context context() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }

    private void capture(String name) throws Exception {
        capture(name, false);
    }

    private void capture(String name, boolean includeDialog) throws Exception {
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "local");
        File directory = new File(context().getExternalFilesDir(null), "singles-season");
        Files.createDirectories(directory.toPath());
        File screenshot = new File(directory, prefix + "-" + name + ".png");
        if (includeDialog) ScreenshotCheckpoint.captureDisplay(screenshot);
        else ScreenshotCheckpoint.captureWindow(screenshot);
    }
}
