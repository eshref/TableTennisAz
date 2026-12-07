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
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static az.tabletennis.SinglesSeasonFixtures.HISTORICAL_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.LEAGUE;
import static az.tabletennis.SinglesSeasonFixtures.OTHER_PARTNER_ROW;
import static az.tabletennis.SinglesSeasonFixtures.OTHER_PLAYER;
import static az.tabletennis.SinglesSeasonFixtures.PARTNER;
import static az.tabletennis.SinglesSeasonFixtures.PLAYER;
import static az.tabletennis.SinglesSeasonFixtures.SECOND_PAIR_EVENT;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.ScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SinglesSeasonDeviceTest {
    @Test public void opensThePosterAndReturnsToTheSameSeasonResult() throws Exception {
        // arrange
        var application = (FixtureTestRunner.FixtureApplication) context().getApplicationContext();
        int year = currentYear(application);
        givenPublicProfiles(application);
        try (MockWebServer server = new MockWebServer()) {
            givenPublishedResults(server, application, year);
            try (ActivityScenario<RankingsActivity> rankings = ActivityScenario.launch(RankingsActivity.class)) {
                // act
                onView(withId(R.id.open_menu)).perform(click());

                // assert
                onView(withId(R.id.my_season)).perform(scrollTo()).check(matches(withText("Mövsümüm")));
                capture("my-season-menu");

                // act
                onView(withId(R.id.my_season)).perform(click());
                searchFor("Əli");

                // assert
                awaitView(withText(OTHER_PLAYER));
                capture("my-season-profile-picker");

                // act
                onView(withText(OTHER_PLAYER)).perform(click());

                // assert
                awaitView(withText(verificationDate(year)));
                onView(withText(OTHER_PLAYER)).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText("Şəxsi\n0–0")));

                // act
                onView(withText(R.string.my_season_change_profile)).perform(scrollTo(), click());
                searchFor("ilq");
                awaitView(withText(PLAYER));
                onView(withText(PLAYER)).perform(click());

                // assert
                awaitView(withText(verificationDate(year)));
                onView(withText(PLAYER)).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText("Şəxsi\n7–1")));
                capture("my-season-changed-profile");

                // act
                pressBack();
                onView(withId(R.id.search)).perform(replaceText(OTHER_PLAYER), closeSoftKeyboard());
                onData(equalTo("1. " + OTHER_PLAYER + " — 800 xal")).inAdapterView(withId(android.R.id.list)).perform(click());
                onView(withId(R.id.profile_season_action)).perform(scrollTo(), click());

                // assert
                awaitView(withText(verificationDate(year)));
                onView(withText(R.string.season)).check(matches(isDisplayed()));
                onView(withText(OTHER_PLAYER)).check(matches(isDisplayed()));
                capture("season-other-profile");

                // act
                pressBack();
                pressBack();
                openMySeason();

                // assert
                awaitView(withText(verificationDate(year)));
                onView(withText(PLAYER)).check(matches(isDisplayed()));
                onView(withText(year + " mövsümü")).check(matches(isDisplayed()));
                onView(withId(R.id.season_record)).check(matches(withText("Şəxsi\n7–1")));
                onView(withId(R.id.season_doubles_record)).check(matches(withText("Qoşa\n10–2")));
                capture("season-poster");

                // act
                onView(withId(R.id.season_record)).perform(scrollTo(), click());
                Matcher<View> leaguePlayer = leaguePlayer(year);
                revealLeagueResult(year);
                int position = scrollPosition();

                // assert
                assertThat(position, greaterThan(0));
                onView(leaguePlayer).check(matches(isDisplayed()));
                capture("season-singles-results");

                // act
                onView(leaguePlayer).perform(click());

                // assert
                awaitView(withId(R.id.match_score_right));
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("2")));
                onView(withText(LEAGUE)).check(matches(isDisplayed()));
                capture("season-match-details");

                // act
                pressBack();

                // assert
                onView(leaguePlayer).check(matches(isDisplayed()));
                assertThat(scrollPosition(), is(position));
                capture("season-results-return");

                // act
                pressBack();
                onView(withId(R.id.season_doubles_record)).perform(scrollTo(), click());
                onView(withText(SECOND_PAIR_EVENT)).perform(scrollTo());

                // assert
                onView(withText(R.string.season_doubles_results)).check(matches(isDisplayed()));
                onView(withText(SECOND_PAIR_EVENT)).check(matches(isDisplayed()));
                capture("season-doubles-results");

                // act
                pressBack();
                onView(withText(HISTORICAL_PARTNER_ROW)).perform(scrollTo());

                // assert
                onView(withText(R.string.season_partners)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_PARTNER_ROW)).check(matches(isDisplayed()));
                capture("season-doubles-partners");

                // act
                onView(withText(HISTORICAL_PARTNER_ROW)).perform(click());
                Matcher<View> doublesLeaguePlayer = doublesLeaguePlayer(year);
                onView(doublesLeaguePlayer).perform(scrollTo());
                int doublesPosition = scrollPosition();

                // assert
                assertThat(doublesPosition, greaterThan(0));
                onView(doublesLeaguePlayer).check(matches(isDisplayed()));
                onView(withText(SECOND_PAIR_EVENT)).check(doesNotExist());
                capture("season-partner-results");

                // act
                onView(doublesLeaguePlayer).perform(click());

                // assert
                awaitView(withId(R.id.match_score_right));
                onView(withId(R.id.match_score_right)).check(matches(withText("2")));

                // act
                pressBack();

                // assert
                onView(doublesLeaguePlayer).check(matches(isDisplayed()));
                assertThat(scrollPosition(), is(doublesPosition));
                capture("season-partner-return");

                // act
                pressBack();
                onView(withText(OTHER_PARTNER_ROW)).perform(scrollTo(), click());

                // assert
                onView(withText(SECOND_PAIR_EVENT)).perform(scrollTo()).check(matches(isDisplayed()));
                onView(doublesLeaguePlayer).check(doesNotExist());
                capture("season-second-partner-results");

                // act
                pressBack();
                pressBack();

                // assert
                onView(withId(R.id.search)).check(matches(withText(OTHER_PLAYER)));
            } finally {
                application.fixtureClient = null;
            }
        }
    }

    @Test public void reopensTheVerifiedRecordAndListAfterAnOfflineRestart() throws Exception {
        // arrange
        assumeTrue("Requires the verifier's offline restart phase",
                "light-offline".equals(InstrumentationRegistry.getArguments().getString("capturePrefix")));
        var application = (RankingsApplication) context().getApplicationContext();
        int year = currentYear(application);
        try (ActivityScenario<RankingsActivity> rankings = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            openMySeason();

            // assert
            onView(withText(verificationDate(year))).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(withText(PLAYER)).check(matches(isDisplayed()));
            onView(withId(R.id.season_record)).check(matches(withText("Şəxsi\n7–1")));
            onView(withId(R.id.season_doubles_record)).check(matches(withText("Qoşa\n10–2")));
            capture("season-offline-poster");

            // act
            onView(withId(R.id.season_record)).perform(scrollTo(), click());
            revealLeagueResult(year);

            // assert
            onView(withText(verificationDate(year))).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(leaguePlayer(year)).check(matches(isDisplayed()));
            capture("season-offline-results");

            // act
            pressBack();
            onView(withId(R.id.season_doubles_record)).perform(scrollTo(), click());
            onView(withText(SECOND_PAIR_EVENT)).perform(scrollTo());

            // assert
            onView(withText(SECOND_PAIR_EVENT)).check(matches(isDisplayed()));
            capture("season-offline-doubles-results");

            // act
            pressBack();
            onView(withText(HISTORICAL_PARTNER_ROW)).perform(scrollTo(), click());
            onView(doublesLeaguePlayer(year)).perform(scrollTo());

            // assert
            onView(withText(verificationDate(year))).check(matches(isDisplayed()));
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(doublesLeaguePlayer(year)).check(matches(isDisplayed()));
            capture("season-offline-partner-results");
        }
    }

    private void givenPublicProfiles(RankingsApplication application) throws Exception {
        application.deleteSharedPreferences("my-season-profile");
        new RankingsStore(application).write(new RankingSnapshot(List.of(
                new RankingSnapshot.Player(14, OTHER_PLAYER, 800)), application.clock().millis()));
        var profile = new PlayerProfile(14, OTHER_PLAYER, 800, List.of(), List.of("/matches/results/player/14"), null);
        new SavedDataStore<>(application, "profile-14", PlayerProfile.class)
                .write(new SavedData<>(profile, application.clock().millis()));
        var portraits = new File(application.getFilesDir(), "player-portraits").toPath();
        Files.createDirectories(portraits);
        try (var photo = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("portraits/ilqar.png")) {
            Files.copy(photo, portraits.resolve("12.png"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void givenPublishedResults(MockWebServer server, FixtureTestRunner.FixtureApplication application, int year)
            throws Exception {
        var pages = new HashMap<String, String>();
        String verified = LocalDate.of(year, 1, 18).atStartOfDay(SinglesSeasonSource.BAKU).toInstant().toString();
        SinglesSeasonFixtures.publish(pages, year, verified);
        SinglesSeasonFixtures.publishDoubles(pages, year);
        SinglesSeasonFixtures.publishProfileSearch(pages);
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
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

    private void searchFor(String query) {
        onView(withId(R.id.search)).perform(replaceText(query), closeSoftKeyboard());
        onView(withText(R.string.head_to_head_search)).perform(click());
    }

    private int currentYear(RankingsApplication application) {
        return Year.now(application.clock().withZone(SinglesSeasonSource.BAKU)).getValue();
    }

    private Matcher<View> leaguePlayer(int year) {
        return allOf(withText("Liqa rəqibi"), isDescendantOfA(leagueResult(year)));
    }

    private Matcher<View> leagueResult(int year) {
        String match = "01 Jan. " + year + " · Liqa rəqibi — " + PLAYER + " · 3-2 · " + LEAGUE + " · Tək · Turnir";
        return withContentDescription(match);
    }

    private Matcher<View> doublesLeaguePlayer(int year) {
        String left = "Liqa rəqibi / Rəqib tərəfdaşı";
        String right = PARTNER + " / " + PLAYER;
        String match = "02 Jan. " + year + " · " + left + " — " + right + " · 3-2 · " + LEAGUE + " · Qoşalar · Turnir";
        return allOf(withText(left.replace(" / ", "\n")), isDescendantOfA(withContentDescription(match)));
    }

    private void revealLeagueResult(int year) {
        boolean fullCardFits = context().getResources().getConfiguration().screenHeightDp >= 600;
        onView(fullCardFits ? leagueResult(year) : leaguePlayer(year)).perform(scrollTo());
    }

    private String verificationDate(int year) { return "Mənbənin yenilənmə tarixi: 18.01." + year; }

    private int scrollPosition() {
        int[] position = new int[1];
        onView(withId(R.id.main_scroll)).check((view, failure) -> {
            if (failure != null) throw failure;
            position[0] = ((ScrollView) view).getScrollY();
        });
        return position[0];
    }

    private void awaitView(Matcher<View> matcher) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private Context context() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }

    private void capture(String name) throws Exception {
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "local");
        File directory = new File(context().getExternalFilesDir(null), "singles-season");
        Files.createDirectories(directory.toPath());
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
