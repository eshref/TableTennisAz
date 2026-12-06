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
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static java.util.Arrays.asList;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.VectorDrawable;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.mockwebserver.MockWebServer;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DoublesProfileDeviceTest {
    private static final String FIRST = "Əlixan Əlizadə";
    private static final String SECOND = "Xəyal Həşimli";
    private static final String LONG_FIRST = "Əbdürrəhman Məmmədəmin Azərbaycanlı Həsənov";
    private static final String LONG_SECOND = "Məryəm Əbdülrəhim Azərbaycanlı İmanova";
    private static final String LONG_TOURNAMENT = "Azərbaycan Respublikasının həvəskar stolüstü tennisçiləri arasında açıq qoşa çempionatı";
    private static final String OLDEST_TOURNAMENT = "Yaz qoşa kuboku";
    private static final String SHARED_PLAYER_TOURNAMENT = "İlqarla qoşa kuboku";
    private static final String OLDER_MATCH = "Qış qoşa turniri";

    @Test public void partnershipPhotosInlineModesPartnersAndMatchReturnToTheSearchedDoublesContext() throws Exception {
        // arrange
        boolean offline = Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString("reuseSaved", "false"));
        givenSavedJourney(offline);
        var app = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();

        // act
        try (var server = new MockWebServer()) {
            if (!offline) {
                server.setDispatcher(DoublesAchievementFixtures.dispatcher(LONG_TOURNAMENT, OLDEST_TOURNAMENT,
                        SHARED_PLAYER_TOURNAMENT, OLDER_MATCH));
                app.hostWebsiteFixtures(server);
            }
            verifyRankingsJourney(offline);
        } finally {
            app.fixtureClient = null;
        }
    }

    private void verifyRankingsJourney(boolean offline) throws Exception {
        // act
        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            onView(withId(R.id.doubles_mode)).perform(click());
            search(scenario, "xəyal");
            onView(withId(R.id.open_menu)).perform(click());

            // assert
            onView(withId(R.id.destination_rankings)).check(matches(isDisplayed()));
            capture("drawer");

            // act
            pressBack();
            onData(anything()).inAdapterView(withId(android.R.id.list)).atPosition(1).perform(click());

            // assert
            awaitView(withText(FIRST));
            onView(withText(FIRST)).check(matches(withText(FIRST)));
            onView(withText(SECOND)).check(matches(withText(SECOND)));
            onView(withId(R.id.profile_points)).check(matches(withText("858")));
            onView(withId(R.id.pair_position)).check(matches(withText("#2")));
            onView(withId(R.id.pair_gold)).check(matches(withContentDescription("Qızıl medal: 41")));
            onView(withId(R.id.pair_silver)).check(matches(withContentDescription("Gümüş medal: 10")));
            onView(withId(R.id.pair_bronze)).check(matches(withContentDescription("Bürünc medal: 12")));
            awaitPortraits();
            capture("profile");

            verifyAchievements(offline);

            // act
            onView(withId(R.id.pair_chart_rank)).perform(scrollTo(), click());
            scrollHistoryIntoView();

            // assert
            onView(withId(R.id.chart_selected_value)).check(matches(withText("#2")));
            onView(withId(R.id.chart)).check(matches(isDisplayingAtLeast(100)));
            capture("rank");

            // act
            onView(withId(R.id.pair_chart_points)).perform(scrollTo(), click());
            scrollHistoryIntoView();

            // assert
            onView(withId(R.id.chart_selected_value)).check(matches(withText("858 xal")));
            onView(withId(R.id.chart)).check(matches(isDisplayingAtLeast(100)));
            capture("points");
            if (Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString("failAfterHistoryCheckpoint")))
                throw new AssertionError("Pilot failure after the host validated both history captures");

            // act
            onView(withId(R.id.pair_chart_rank)).perform(scrollTo(), click());
            onView(withContentDescription(endsWith("— #3"))).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.chart_selected_value)).check(matches(withText("#3")));

            // act
            onView(withId(R.id.pair_chart_points)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.chart_selected_value)).check(matches(withText("800 xal")));

            // act
            onView(withId(R.id.pair_chart_rank)).perform(click());
            recreateProfile();

            // assert
            onView(withId(R.id.pair_chart_rank)).check(matches(isChecked()));

            // act
            onView(withText(FIRST)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.profile_name)).check(matches(withText(FIRST)));

            // act
            pressBack();
            onView(withText(SECOND)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.profile_name)).check(matches(withText(SECOND)));

            // act
            pressBack();
            var thirdPlace = allOf(withId(R.id.match_stage_badge), withText(R.string.stage_third_place));
            onView(thirdPlace).perform(scrollTo());

            // assert
            onView(thirdPlace).check(matches(isDisplayingAtLeast(100)));
            onView(withContentDescription(endsWith("· Bakı həvəskarlar kuboku · Qoşalar · Turnir · 3-cü yer oyunu")))
                    .check(matches(withId(R.id.match_card)));
            capture("matches");

            // act
            onView(withText("Bakı həvəskarlar kuboku")).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.match_score_left)).check(matches(withText("3")));
            onView(withId(R.id.match_score_right)).check(matches(withText("2")));

            // act
            pressBack();

            // assert
            onView(withId(R.id.pair_chart_rank)).check(matches(isChecked()));
            onView(withId(R.id.pair_position)).check(matches(withText("#2")));

            // act
            pressBack();
            scenario.recreate();

            // assert
            onView(withId(R.id.doubles_mode)).check(matches(isChecked()));
            onView(withId(R.id.search)).check(matches(withText("xəyal")));

            // act
            search(scenario, "ilqar");
            onData(anything()).inAdapterView(withId(android.R.id.list)).atPosition(1).perform(click());

            // assert
            awaitView(withText(SHARED_PLAYER_TOURNAMENT));
            onView(withText(LONG_TOURNAMENT)).check(doesNotExist());
            onView(withText(R.string.tournament_achievements_incomplete)).check(matches(not(isDisplayed())));

            // act
            pressBack();
            search(scenario, "məmmədəmin");
            onData(anything()).inAdapterView(withId(android.R.id.list)).atPosition(1).perform(click());

            // assert
            onView(withText(LONG_FIRST)).check(matches(withText(LONG_FIRST)));
            onView(withText(LONG_SECOND)).check(matches(withText(LONG_SECOND)));
            onView(withId(R.id.pair_gold)).check(matches(withText("—")));
            onView(withId(R.id.pair_silver)).check(matches(withText("0")));
            onView(withId(android.R.id.icon)).check((view, missing) -> {
                if (missing != null) throw missing;
                ViewGroup avatar = (ViewGroup) view;
                for (int i = 0; i < 2; i++) {
                    if (!(((ImageView) avatar.getChildAt(i)).getDrawable() instanceof VectorDrawable))
                        throw new AssertionError("Missing independent partner silhouette");
                }
            });

            // act
            onView(withText(LONG_SECOND)).perform(scrollTo());
            capture("long-names");
            pressBack();
        }
    }

    private void verifyAchievements(boolean offline) throws Exception {
        // assert
        awaitView(withText(LONG_TOURNAMENT));
        onView(withId(R.id.achievements_count)).check(matches(withText("4 / 6 turnir")));
        onView(withText(OLDEST_TOURNAMENT)).check(doesNotExist());
        onView(withText(SHARED_PLAYER_TOURNAMENT)).check(doesNotExist());
        var longRow = withContentDescription("3-cü yer, " + LONG_TOURNAMENT + ", 14 noyabr 2026");

        // act
        onView(longRow).perform(scrollTo());

        // assert
        onView(allOf(withId(R.id.achievement_medal), isDescendantOfA(longRow)))
                .check(matches(allOf(withText("3"), isDisplayingAtLeast(100))));
        onView(withText(LONG_TOURNAMENT)).check(matches(isDisplayingAtLeast(100)));
        onView(withText(LONG_TOURNAMENT)).check((view, missing) -> {
            if (missing != null) throw missing;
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
        onView(withText(R.string.tournament_achievements_incomplete)).check(matches(isDisplayingAtLeast(100)));
        capture("achievement-more");

        // act
        onView(withId(R.id.achievements_more)).perform(click());
        var oldest = withContentDescription("1-ci yer, " + OLDEST_TOURNAMENT + ", 25 may 2026");
        onView(oldest).perform(scrollTo());
        int scroll = achievementsScroll();
        onView(oldest).perform(click());

        // assert
        onView(allOf(withText(OLDEST_TOURNAMENT), not(isDescendantOfA(withId(R.id.main_scroll)))))
                .check(matches(isDisplayingAtLeast(100)));
        awaitView(withContentDescription(endsWith("· " + OLDEST_TOURNAMENT + " · Qoşalar · Turnir · Final")));
        capture("achievement-results");

        // act
        pressBack();

        // assert
        onView(oldest).check(matches(isDisplayingAtLeast(100)));
        onView(withId(R.id.achievements_count)).check(matches(withText("6 / 6 turnir")));
        onView(withId(R.id.achievements_more)).check(matches(not(isDisplayed())));
        if (achievementsScroll() != scroll) throw new AssertionError("The revealed achievements lost their scroll position");

        if (!offline) {
            // act
            onView(withId(R.id.match_history_more)).perform(scrollTo(), click());
        }

        // assert
        awaitView(withText(OLDER_MATCH));
        onView(withId(R.id.achievements_count)).check(matches(withText("6 / 6 turnir")));
    }

    private int achievementsScroll() {
        AtomicInteger position = new AtomicInteger();
        onView(withId(R.id.main_scroll)).check((view, missing) -> {
            if (missing != null) throw missing;
            position.set(((ScrollView) view).getScrollY());
        });
        return position.get();
    }

    private void awaitView(Matcher<View> matcher) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(matcher));
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private void search(ActivityScenario<RankingsActivity> scenario, String query) {
        scenario.onActivity(activity -> {
            android.widget.ListView list = activity.findViewById(android.R.id.list);
            list.setSelection(0);
            View search = activity.findViewById(R.id.search);
            search.requestRectangleOnScreen(new Rect(0, 0, search.getWidth(), search.getHeight()), true);
        });
        onView(withId(R.id.search)).perform(replaceText(query), closeSoftKeyboard());
    }

    private void recreateProfile() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
                if (activity instanceof PairResultsActivity) { activity.recreate(); return; }
            }
            throw new IllegalStateException("No active partnership profile to recreate");
        });
    }

    private void givenSavedJourney(boolean offline) throws Exception {
        if (offline) return;
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        new AtomicFile(new File(context.getFilesDir(), "saved-" + TournamentCatalogue.STORE_KEY)).delete();
        new RankingsStore(context).write(new RankingSnapshot(asList(new RankingSnapshot.Player(7, FIRST, 600)), now));
        DoublesPair pair = pair(151, 7, FIRST, 70, SECOND);
        DoublesPair shared = pair(152, 7, FIRST, 13, "İlqar Həsənov");
        DoublesPair longNames = pair(440, 90003, LONG_FIRST, 90004, LONG_SECOND);
        DoublesRanking first = new DoublesRanking(asList(new DoublesRanking.Row(pair, 9, 800))).observedAfter(null, now - 172_800_000);
        DoublesRanking repeat = new DoublesRanking(asList(new DoublesRanking.Row(pair, 9, 800))).observedAfter(first, now - 86_400_000);
        DoublesRanking moved = new DoublesRanking(asList(new DoublesRanking.Row(pair, 3, 800))).observedAfter(repeat, now - 180_000);
        DoublesRanking middle = new DoublesRanking(asList(new DoublesRanking.Row(pair, 3, 850))).observedAfter(moved, now - 120_000);
        DoublesRanking current = new DoublesRanking(asList(new DoublesRanking.Row(shared, 1, 900),
                new DoublesRanking.Row(pair, 2, 858), new DoublesRanking.Row(longNames, 4, 600))).observedAfter(middle, now);
        new SavedDataStore<>(context, "doubles-ranking", DoublesRanking.class).write(new SavedData<>(current, now));
        MatchSummary tournament = new MatchSummary(501, asList(FIRST, SECOND), asList("İlqar Həsənov", "Məryəm İmanova"),
                "16 Nov. 2026", "3-2", 901, "Bakı həvəskarlar kuboku", false, false, TournamentStage.THIRD_PLACE);
        new SavedDataStore<>(context, "duo-results-440", PairHistory.class).write(new SavedData<>(
                new PairHistory(longNames, asList(), asList("/matches/results/duo/440"), null, new PairMedals(null, 0, 1)), now));
        new SavedDataStore<>(context, "profile-7", PlayerProfile.class).write(new SavedData<>(
                new PlayerProfile(7, FIRST, 600, asList(), asList(), null), now));
        new SavedDataStore<>(context, "profile-70", PlayerProfile.class).write(new SavedData<>(
                new PlayerProfile(70, SECOND, 700, asList(), asList(), null), now));
        new SavedDataStore<>(context, "match-501", MatchDetails.class).write(new SavedData<>(new MatchDetails(501,
                asList(pair.first, pair.second), asList(new MatchDetails.PlayerLink(13, "İlqar Həsənov"),
                new MatchDetails.PlayerLink(74, "Məryəm İmanova")), tournament.date, "18:00", tournament.score, tournament.eventName), now));
        File portraits = new File(context.getFilesDir(), "player-portraits");
        if (!portraits.isDirectory() && !portraits.mkdirs()) throw new IllegalStateException("Cannot prepare portraits");
        givenPortrait(new File(portraits, "7.png"), "elixan.png");
        givenPortrait(new File(portraits, "70.png"), "xeyal.png");
        for (long id : new long[] {90003, 90004}) {
            File absent = new File(portraits, id + ".png");
            if (absent.exists() && !absent.delete()) throw new IllegalStateException("Cannot prepare missing portrait");
        }
    }

    private DoublesPair pair(long id, long firstId, String first, long secondId, String second) {
        return new DoublesPair(id, new MatchDetails.PlayerLink(firstId, first), new MatchDetails.PlayerLink(secondId, second), null, null, true);
    }

    private Bitmap fixture(String asset) throws Exception {
        try (var input = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("portraits/" + asset)) {
            Bitmap source = BitmapFactory.decodeStream(input);
            Bitmap thumbnail = Bitmap.createScaledBitmap(source, 70, 105, true);
            if (source != thumbnail) source.recycle();
            return thumbnail;
        }
    }

    private void givenPortrait(File destination, String asset) throws Exception {
        Bitmap portrait = fixture(asset);
        try (var output = new FileOutputStream(destination)) {
            if (!portrait.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IllegalStateException("Cannot prepare portrait");
        } finally { portrait.recycle(); }
    }

    private void awaitPortraits() throws Exception {
        Bitmap first = fixture("elixan.png");
        Bitmap second = fixture("xeyal.png");
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        try {
            do {
                onView(withId(android.R.id.icon)).check((view, missing) -> {
                    if (missing != null) throw missing;
                    ViewGroup avatar = (ViewGroup) view;
                    ImageView left = (ImageView) avatar.getChildAt(0);
                    ImageView right = (ImageView) avatar.getChildAt(1);
                    ready.set(left.getDrawable() instanceof BitmapDrawable a && right.getDrawable() instanceof BitmapDrawable b
                            && a.getBitmap().sameAs(first) && b.getBitmap().sameAs(second));
                });
                if (ready.get()) return;
                SystemClock.sleep(100);
            } while (SystemClock.elapsedRealtime() < deadline);
            throw new AssertionError("Incorrect partnership portraits");
        } finally { first.recycle(); second.recycle(); }
    }

    private void scrollHistoryIntoView() {
        onView(withId(R.id.main_scroll)).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isAssignableFrom(ScrollView.class); }

            @Override public String getDescription() { return "frame the history chart for a screenshot"; }

            @Override public void perform(UiController ui, View view) {
                ScrollView scroll = (ScrollView) view;
                View chart = scroll.findViewById(R.id.chart);
                Rect plot = new Rect();
                chart.getDrawingRect(plot);
                scroll.offsetDescendantRectToMyCoords(chart, plot);

                View points = scroll.findViewById(R.id.pair_chart_points);
                Rect mode = new Rect();
                points.getDrawingRect(mode);
                scroll.offsetDescendantRectToMyCoords(points, mode);

                // Keep the mode control visible when the viewport also fits the whole plot.
                scroll.scrollTo(0, Math.max(mode.top, plot.bottom - scroll.getHeight()));
                ui.loopMainThreadUntilIdle();
            }
        });
    }

    private void capture(String name) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(context.getExternalFilesDir(null), "issue31");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save screenshots");
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "light");
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
