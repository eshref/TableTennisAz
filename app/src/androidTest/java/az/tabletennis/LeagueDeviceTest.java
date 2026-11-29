package az.tabletennis;

import static az.tabletennis.LeagueFixtures.HISTORICAL_PATH;
import static az.tabletennis.LeagueFixtures.HISTORICAL_SEASON;
import static az.tabletennis.LeagueFixtures.INDEX_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_SEASON;
import static az.tabletennis.LeagueFixtures.MIXED_FIXTURE;
import static az.tabletennis.LeagueFixtures.RESULTS_2025;
import static az.tabletennis.LeagueFixtures.ROSTER_PLAYER;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.equalTo;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LeagueDeviceTest {
    @Test public void leagueStandingsRosterAndFixtureSurviveDetailNavigation() throws Exception {
        // arrange
        try (var server = new MockWebServer()) {
            givenLeagueSeasons(server);

            // act
            try (var rankings = ActivityScenario.launch(RankingsActivity.class)) {
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.destination_leagues)).perform(scrollTo());

                // assert
                onView(withId(R.id.destination_leagues)).check(matches(withText(R.string.leagues)));
                capture("league-menu");

                // act
                onView(withId(R.id.destination_leagues)).perform(click());

                // assert
                awaitText(LATEST_SEASON);
                onView(withId(R.id.league_season)).check(matches(withText(LATEST_SEASON)));
                onView(withText("Finished")).check(matches(isDisplayed()));

                // act
                onView(withId(R.id.league_season)).perform(click());
                onData(equalTo((Object) HISTORICAL_SEASON)).inRoot(isDialog()).perform(click());

                // assert
                awaitText("SUPERNOVA");

                // act
                onView(withId(R.id.league_season)).perform(scrollTo());

                // assert
                onView(withId(R.id.league_season)).check(matches(withText(HISTORICAL_SEASON)));

                // act
                onView(withText("49")).perform(scrollTo());

                // assert
                onView(withText("49")).check(matches(isDisplayed()));
                capture("league-standings");

                // act
                onView(withText("SUPERNOVA")).perform(scrollTo(), click());
                onView(withText(ROSTER_PLAYER)).perform(scrollTo());

                // assert
                onView(withText(ROSTER_PLAYER)).check(matches(isDisplayed()));
                capture("league-roster");

                // act
                onView(withText(ROSTER_PLAYER)).perform(click());

                // assert
                onView(withId(R.id.profile_name)).check(matches(withText(ROSTER_PLAYER)));

                // act
                pressBack();
                onView(withText(ROSTER_PLAYER)).perform(scrollTo());

                // assert
                onView(withId(R.id.league_season)).check(matches(withText(HISTORICAL_SEASON)));
                onView(withText(ROSTER_PLAYER)).check(matches(isDisplayed()));

                // act
                onView(withText(R.string.results_title)).perform(scrollTo(), click());

                // assert
                awaitText("TƏHSİL");
                onView(withText(R.string.league_results)).check(matches(isDisplayed()));

                // act & assert
                onView(withText("3–6")).perform(scrollTo()).check(matches(isDisplayed()));
                capture("league-results");

                // act
                onView(withContentDescription(MIXED_FIXTURE)).perform(scrollTo(), click());

                // assert
                onView(withText(R.string.league_team_fixture)).check(matches(isDisplayed()));

                // act & assert
                onView(withText("3–6")).perform(scrollTo()).check(matches(isDisplayed()));
                capture("league-fixture");

                // act
                var doubles = withText("Nurlan Paşayev\nQadir İbrahimov");
                onView(doubles).perform(scrollTo(), click());

                // assert
                awaitText("Nurlan Paşayev");
                onView(withId(R.id.match_score_left)).check(matches(withText("0")));
                onView(withId(R.id.match_score_right)).check(matches(withText("3")));

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_team_fixture)).check(matches(isDisplayed()));
                onView(doubles).check(matches(isDisplayed()));

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_results)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_SEASON)).check(matches(isDisplayed()));
            }
        }
    }

    private void givenLeagueSeasons(MockWebServer server) throws Exception {
        var app = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        var pages = new HashMap<String, String>();
        pages.put(INDEX_PATH, LeagueFixtures.index());
        pages.put(LATEST_PATH, LeagueFixtures.latest());
        pages.put(HISTORICAL_PATH, LeagueFixtures.historical());
        pages.put(RESULTS_2025, LeagueFixtures.firstResults());
        pages.put("/matches/13114", LeagueFixtures.mixedFixtureMatch());
        long now = app.clock().millis();
        new RankingsStore(app).write(new RankingSnapshot(
                Collections.singletonList(new RankingSnapshot.Player(13, "İlqar Həsənov", 894)), now));
        var profile = new PlayerProfile(74, ROSTER_PLAYER, null, Collections.emptyList(), Collections.emptyList(), null);
        new SavedDataStore<>(app, "profile-74", PlayerProfile.class).write(new SavedData<>(profile, now));
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String page = pages.get(request.getPath());
                if (page == null) return new MockResponse().setResponseCode(404);
                return new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(page);
            }
        });
        app.hostWebsiteFixtures(server);
    }

    private void awaitText(String text) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                onView(withText(text)).check((view, missing) -> { if (missing != null) throw missing; });
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private void capture(String name) throws Exception {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "local");
        var directory = new File(context.getExternalFilesDir(null), "leagues");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save league screenshots");
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
