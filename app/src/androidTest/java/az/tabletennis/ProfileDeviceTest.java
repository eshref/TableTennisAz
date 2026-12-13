package az.tabletennis;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static az.tabletennis.AmateurProfileFixtures.*;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.not;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Installed ranking search, profile, chart and linked matches with redesigned website fixtures. */
@RunWith(AndroidJUnit4.class)
public class ProfileDeviceTest {
    private static final String LONG_TOURNAMENT = "Bakı Həvəskarlar Klubları Arasında Açıq Şəxsi Reytinq Turniri";
    private static final String OPENED_TOURNAMENT = "Yaz çempionatı";

    @Test public void selectedPlayerChartMatchAndParticipantReturnThroughTheRedesignedJourney() throws Exception {
        // arrange
        String name = InstrumentationRegistry.getArguments().getString("playerName", PLAYER);
        String rankingRow = RANKING_ROW.replace(PLAYER, name);
        String firstMatch = FIRST_MATCH.replace(PLAYER, name);
        String olderMatch = OLDER_MATCH.replace(PLAYER, name);
        boolean reuseSaved = "true".equals(InstrumentationRegistry.getArguments().getString("reuseSaved"));
        var application = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();

        try (MockWebServer website = reuseSaved ? null : new MockWebServer()) {
            if (website != null) givenWebsite(website, application, name);
            try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
                verifyJourney(scenario, name, rankingRow, firstMatch, olderMatch, reuseSaved);
            }
        } finally {
            application.fixtureClient = null;
        }
    }

    private void verifyJourney(ActivityScenario<RankingsActivity> scenario, String name, String rankingRow,
                               String firstMatch, String olderMatch, boolean reuseSaved) throws Exception {
        // act
        onView(withId(R.id.search)).perform(replaceText(name), closeSoftKeyboard());

        // assert
        awaitView(withContentDescription(rankingRow));
        capture("amateur-ranking");

        // act
        onData(org.hamcrest.Matchers.equalTo(rankingRow))
                .inAdapterView(withId(android.R.id.list)).perform(click());

        // assert
        awaitView(allOf(withId(R.id.profile_name), withText(name)));
        onView(withId(R.id.profile_points)).check(matches(withText("800.75 xal")));
        onView(withId(R.id.profile_position)).check(matches(withText("#2")));
        awaitPortrait();
        capture("profile");

        // act
        onView(withId(R.id.profile_history_action)).perform(scrollTo(), click());

        // assert
        awaitView(allOf(withId(R.id.chart_observation), withContentDescription("31.12 — 435.55 xal")));

        // act
        pressBack();

        // act & assert
        verifyAchievements();

        // act
        var currentMatch = withContentDescription(firstMatch);
        var stage = allOf(withId(R.id.match_stage_badge), isDescendantOfA(currentMatch));
        onView(stage).perform(scrollTo());

        // assert
        onView(withId(R.id.profile_name)).check(matches(withText(name)));
        onView(stage).check(matches(allOf(withText(R.string.stage_group), isDisplayingAtLeast(100))));
        onView(currentMatch).check(matches(withId(R.id.match_card)));
        capture("history");

        // act
        if (!reuseSaved) onView(withId(R.id.match_history_more)).perform(scrollTo(), click());

        // assert
        var olderResult = withContentDescription(olderMatch);
        awaitView(olderResult);
        onView(allOf(withText("14 Nov. 2026"), isDescendantOfA(olderResult)))
                .perform(scrollTo()).check(matches(isDisplayed()));
        capture("older-history");

        // act
        onView(allOf(withText(OPPONENT), isDescendantOfA(currentMatch))).perform(scrollTo(), click());

        // assert
        awaitView(allOf(withId(R.id.match_score_left), withText("3")));
        onView(withId(R.id.match_score_right)).check(matches(withText("1")));

        // act
        onView(withText(OPPONENT)).perform(scrollTo(), click());

        // assert
        awaitView(allOf(withId(R.id.profile_name), withText(OPPONENT)));
        onView(withText(R.string.position_unavailable)).check(matches(withText(R.string.position_unavailable)));

        // act
        pressBack();
        pressBack();

        // assert
        onView(withId(R.id.profile_name)).check(matches(withText(name)));

        // act
        pressBack();
        scenario.recreate();

        // assert
        onView(withId(R.id.search)).check(matches(withText(name)));
        onData(org.hamcrest.Matchers.equalTo(rankingRow))
                .inAdapterView(withId(android.R.id.list))
                .check(matches(withContentDescription(rankingRow)));
    }

    private void verifyAchievements() throws Exception {
        // arrange
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        boolean fullSectionFits = context.getResources().getConfiguration().screenHeightDp >= 700;

        // act
        if (fullSectionFits) onView(withId(R.id.tournament_achievements_section)).perform(scrollTo());
        else onView(withText(R.string.tournament_achievements)).perform(scrollTo());

        // assert
        onView(withId(R.id.achievements_count)).check(matches(allOf(withText("4 / 6 turnir"), isDisplayingAtLeast(100))));
        if (fullSectionFits) onView(withId(R.id.tournament_achievements_section)).check(matches(isDisplayingAtLeast(100)));
        capture("achievement-section");

        // act
        var longRow = withContentDescription("3-cü yer, " + LONG_TOURNAMENT);
        onView(longRow).perform(scrollTo());

        // assert
        onView(allOf(withId(R.id.achievement_medal), isDescendantOfA(longRow)))
                .check(matches(allOf(withText("3"), isDisplayingAtLeast(100))));
        onView(withText(LONG_TOURNAMENT)).check(matches(isDisplayingAtLeast(100)));
        onView(withText(LONG_TOURNAMENT)).check((view, failure) -> {
            if (failure != null) throw failure;
            TextView label = (TextView) view;
            for (int line = 0; line < label.getLineCount(); line++) {
                if (label.getLayout().getEllipsisCount(line) > 0) throw new AssertionError("Tournament name is truncated");
            }
        });
        capture("achievement-long-name");

        // act
        onView(withId(R.id.achievements_more)).perform(scrollTo());

        // assert
        onView(withId(R.id.achievements_more)).check(matches(allOf(withText(R.string.load_more), isDisplayingAtLeast(100))));
        capture("achievement-more");

        // act
        onView(withId(R.id.achievements_more)).perform(click());
        var revealedRow = withContentDescription("1-ci yer, " + OPENED_TOURNAMENT);
        onView(revealedRow).perform(scrollTo());
        AtomicInteger position = new AtomicInteger();
        onView(withId(R.id.main_scroll)).check((view, failure) -> {
            if (failure != null) throw failure;
            position.set(((ScrollView) view).getScrollY());
        });
        onView(revealedRow).perform(click());

        // assert
        onView(allOf(withText(OPENED_TOURNAMENT), not(isDescendantOfA(withId(R.id.main_scroll)))))
                .check(matches(isDisplayingAtLeast(100)));

        // act & assert
        onView(withText("Kubok A")).perform(scrollTo()).check(matches(isDisplayingAtLeast(100)));

        // act
        pressBack();

        // assert
        onView(revealedRow).check(matches(isDisplayingAtLeast(100)));
        onView(withId(R.id.achievements_count)).check(matches(withText("6 / 6 turnir")));
        onView(withId(R.id.main_scroll)).check((view, failure) -> {
            if (failure != null) throw failure;
            if (((ScrollView) view).getScrollY() != position.get()) {
                throw new AssertionError("Profile did not restore the scroll position of the revealed achievements");
            }
        });
    }

    private void awaitPortrait() throws Exception {
        boolean fallback = "true".equals(InstrumentationRegistry.getArguments().getString("fallback"));
        Bitmap expected;
        try (var input = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("portraits/ilqar.png")) {
            expected = BitmapFactory.decodeStream(input);
        }
        org.hamcrest.Matcher<android.view.View> portrait = new org.hamcrest.TypeSafeMatcher<>() {
            @Override public void describeTo(org.hamcrest.Description description) {
                description.appendText("the selected player's portrait or requested local silhouette");
            }
            @Override protected boolean matchesSafely(android.view.View view) {
                if (!(view instanceof android.widget.ImageView photo)) return false;
                return fallback ? photo.getDrawable() instanceof android.graphics.drawable.VectorDrawable
                        : photo.getDrawable() instanceof android.graphics.drawable.BitmapDrawable image && image.getBitmap().sameAs(expected);
            }
        };
        java.util.concurrent.atomic.AtomicBoolean ready = new java.util.concurrent.atomic.AtomicBoolean();
        long deadline = android.os.SystemClock.uptimeMillis() + 10000;
        while (!ready.get() && android.os.SystemClock.uptimeMillis() < deadline) {
            onView(withId(android.R.id.icon)).check((view, failure) -> ready.set(portrait.matches(view)));
            if (!ready.get()) android.os.SystemClock.sleep(100);
        }
        onView(withId(android.R.id.icon)).check(matches(portrait));
        expected.recycle();
    }

    private void givenWebsite(MockWebServer website, FixtureTestRunner.FixtureApplication application, String name) throws Exception {
        for (String file : List.of("rankings.json", "rankings.json.bak", "saved-profile-12", "saved-profile-11",
                "saved-match-502", "saved-chart-12")) {
            if (new File(application.getFilesDir(), file).exists() && !application.deleteFile(file)) {
                throw new IllegalStateException("Could not prepare a fresh visit: " + file);
            }
        }
        String achievements = """
                <h2 class='divs-header-big'>NAİLİYYƏTLƏR</h2><div class='tournament-list'>
                  %s%s%s%s%s%s
                </div>
                """.formatted(achievement(19601, "Bakı həvəskarlar kuboku", "1-ci yer"),
                achievement(19602, "Payız Kuboku", "1-ci yer"), achievement(19603, "Şəhər Kuboku", "1-ci yer"),
                achievement(19604, LONG_TOURNAMENT, "3-cü yer"), achievement(19605, "Yay çempionatı", "1-ci yer"),
                achievement(19606, OPENED_TOURNAMENT, "1-ci yer"));
        Map<String, String> pages = Map.ofEntries(
                Map.entry("/players?level=amateur&scope=all", AMATEURS.replace(PLAYER, name)),
                Map.entry("/players?level=pro&scope=all", PROFESSIONALS),
                Map.entry("/players/12", profile(12, name).replace("</main>", achievements + "</main>")),
                Map.entry("/players/11", profile(11, OPPONENT)),
                Map.entry(HISTORY, PROFILE_HISTORY.replace(PLAYER, name)),
                Map.entry(OLDER_HISTORY, PROFILE_OLDER_HISTORY.replace(PLAYER, name)),
                Map.entry("/matches/results/player/11", EMPTY_HISTORY),
                Map.entry("/matches/502", PublishedResultsFixtures.SINGLES_DETAIL.replace(PLAYER, name)),
                Map.entry("/matches/601", TEAM_DETAIL.replace(PLAYER, name)),
                Map.entry("/matches/603", TEAM_DETAIL.replace(PLAYER, name).replace("/players/12", "/players/99")),
                Map.entry("/api/getPlayerPoints?id=12", "[{\"day\":\"31.12\",\"point\":435.55}]"));
        website.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String body = pages.get(request.getPath());
                return body == null ? new MockResponse().setResponseCode(404)
                        : new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(body);
            }
        });
        application.hostWebsiteFixtures(website);
        Context context = application;
        long now = application.clock().millis();
        TournamentCatalogue catalogue = TournamentCatalogue.parse("""
                {"version":1,"tournaments":[
                  {"id":19601,"name":"Bakı həvəskarlar kuboku","format":"singles","start":"2026-11-14","end":"2026-11-16"}
                ]}
                """);
        new SavedDataStore<>(context, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class).write(new SavedData<>(catalogue, now));
        EventCatalog.Event event = new EventCatalog.Event(19606, OPENED_TOURNAMENT);
        MatchSummary result = new MatchSummary(601, List.of("Kubok A"), List.of("Kubok B"), "14 Nov. 2026",
                "3-0", event.id, event.name, false);
        var feed = new ResultsFeed(List.of(result), new EventCatalog(List.of(event)),
                List.of(WebsiteSource.eventResultsPage(event)), List.of(), null);
        new SavedDataStore<>(context, "tournament-results-" + event.id, ResultsFeed.class).write(new SavedData<>(feed, now));
        File portraits = new File(context.getFilesDir(), "player-portraits");
        if (!portraits.isDirectory() && !portraits.mkdirs()) throw new IllegalStateException("Cannot prepare portraits");
        File photo = new File(portraits, "12.png");
        if ("true".equals(InstrumentationRegistry.getArguments().getString("fallback"))) {
            if (photo.exists() && !photo.delete()) throw new IllegalStateException("Cannot prepare fallback");
        } else {
            try (var input = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("portraits/ilqar.png");
                 var output = new FileOutputStream(photo)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }
        }
    }

    private String achievement(long id, String name, String place) {
        return """
                <a href='/events/%d'><span class='tournament-title'>%s</span>
                  <span class='tournament-start-date'><span>%s</span></span>
                </a>
                """.formatted(id, name, place);
    }

    private void awaitView(Matcher<View> matcher) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(anything()));
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private void capture(String name) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(context.getExternalFilesDir(null), "issue28");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save screenshots");
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "light");
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
