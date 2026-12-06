package az.tabletennis;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static java.util.Arrays.asList;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Installed profile rendering, separate chart and real Android Back; HTTP coverage lives in host integration tests. */
@RunWith(AndroidJUnit4.class)
public class ProfileDeviceTest {
    private static final String LONG_TOURNAMENT = "Bakı Həvəskarlar Klubları Arasında Açıq Şəxsi Reytinq Turniri";
    private static final String OPENED_TOURNAMENT = "Yaz çempionatı";

    @Test public void selectedPlayerChartMatchAndParticipantReturnThroughTheSavedJourney() throws Exception {
        // arrange
        String name = InstrumentationRegistry.getArguments().getString("playerName", "İlqar Həsənov");
        givenSavedJourney(name);

        // act
        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            onView(withId(R.id.search)).perform(replaceText(name), closeSoftKeyboard());
            onData(org.hamcrest.Matchers.equalTo("1. " + name + " — 800 xal"))
                    .inAdapterView(withId(android.R.id.list)).perform(click());

            // assert
            onView(withId(R.id.profile_name)).check(matches(withText(name)));
            onView(withId(R.id.profile_points)).check(matches(withText("800 xal")));
            onView(withId(R.id.profile_position)).check(matches(withText("#1")));
            awaitPortrait();
            capture("profile");

            // act
            onView(withId(R.id.profile_history_action)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.chart_observation)).check(matches(withContentDescription("31.12 — 435.55 xal")));

            // act
            pressBack();

            // act & assert
            verifyAchievements();

            // act
            onView(withId(R.id.match_stage_badge)).perform(scrollTo());

            // assert
            onView(withId(R.id.profile_name)).check(matches(withText(name)));
            onView(withId(R.id.match_stage_badge)).check(matches(allOf(withText(R.string.stage_group), isDisplayingAtLeast(100))));
            onView(withContentDescription("16 Nov. 2026 · " + name
                    + " — Şəms Quliyeva · 3-1 · Bakı həvəskarlar kuboku · Tək · Turnir · Qrup oyunu"))
                    .check(matches(withId(R.id.match_card)));
            capture("history");

            // act
            onView(withText("Şəms Quliyeva")).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.match_score_left)).check(matches(withText("3")));
            onView(withId(R.id.match_score_right)).check(matches(withText("1")));

            // act
            onView(withText("Şəms Quliyeva")).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.profile_name)).check(matches(withText("Şəms Quliyeva")));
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
            onData(org.hamcrest.Matchers.equalTo("1. " + name + " — 800 xal"))
                    .inAdapterView(withId(android.R.id.list))
                    .check(matches(withContentDescription("1. " + name + " — 800 xal")));
        }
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

    private void givenSavedJourney(String name) throws Exception {
        if ("true".equals(InstrumentationRegistry.getArguments().getString("reuseSaved"))) return;
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        new RankingsStore(context).write(new RankingSnapshot(asList(new RankingSnapshot.Player(12, name, 800)), now));
        MatchSummary single = new MatchSummary(502, asList(name), asList("Şəms Quliyeva"),
                "16 Nov. 2026", "3-1", 901, "Bakı həvəskarlar kuboku", false, false, TournamentStage.GROUP);
        MatchSummary doubles = new MatchSummary(501, asList(name, "Əli Məmmədov"), asList("Məryəm İmanova", "Işıl Əliyeva"),
                "15 Nov. 2026", "2-3", 0, "Duello", true);
        PlayerProfile profile = new PlayerProfile(12, name, 800, asList(single, doubles),
                asList("/matches/results/player/12"), null, null, 1, new TournamentAchievements(List.of(
                        new TournamentAchievements.Entry(19601, "Bakı həvəskarlar kuboku", TournamentCatalogue.Medal.GOLD, null),
                        new TournamentAchievements.Entry(19602, "Payız Kuboku", TournamentCatalogue.Medal.SILVER, null),
                        new TournamentAchievements.Entry(19603, "Şəhər Kuboku", TournamentCatalogue.Medal.GOLD, null),
                        new TournamentAchievements.Entry(19604, LONG_TOURNAMENT, TournamentCatalogue.Medal.BRONZE, null),
                        new TournamentAchievements.Entry(19605, "Yay çempionatı", TournamentCatalogue.Medal.SILVER, null),
                        new TournamentAchievements.Entry(19606, OPENED_TOURNAMENT, TournamentCatalogue.Medal.GOLD, null)
                ), false));
        PlayerProfile participant = new PlayerProfile(11, "Şəms Quliyeva", 950, asList(), asList("/matches/results/player/11"), null);
        new SavedDataStore<>(context, "profile-12", PlayerProfile.class).write(new SavedData<>(profile, now));
        new SavedDataStore<>(context, "profile-11", PlayerProfile.class).write(new SavedData<>(participant, now));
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
        RatingHistory chart = new RatingHistory(asList(new RatingHistory.Observation("31.12", "435.55")));
        new SavedDataStore<>(context, "chart-12", RatingHistory.class).write(new SavedData<>(chart, now));
        MatchDetails details = new MatchDetails(502, asList(new MatchDetails.PlayerLink(12, name)),
                asList(new MatchDetails.PlayerLink(11, "Şəms Quliyeva")), "16 Nov. 2026", "", "3-1", "Bakı həvəskarlar kuboku");
        new SavedDataStore<>(context, "match-502", MatchDetails.class).write(new SavedData<>(details, now));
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

    private void capture(String name) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(context.getExternalFilesDir(null), "issue28");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save screenshots");
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "light");
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
