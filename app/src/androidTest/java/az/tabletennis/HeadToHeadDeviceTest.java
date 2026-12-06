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
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.hasSibling;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static az.tabletennis.HeadToHeadFixtures.ALIKHAN;
import static az.tabletennis.HeadToHeadFixtures.ALIKHAN_KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_FINAL_DUEL;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_TEAM_GAME;
import static az.tabletennis.HeadToHeadFixtures.ARCHIVE_TOURNAMENT;
import static az.tabletennis.HeadToHeadFixtures.ASHRAF;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_TEAM_GAME;
import static az.tabletennis.HeadToHeadFixtures.DOUBLES_TEAM_GAME_REVERSED;
import static az.tabletennis.HeadToHeadFixtures.ELCHIN;
import static az.tabletennis.HeadToHeadFixtures.ELCHIN_ERHAN;
import static az.tabletennis.HeadToHeadFixtures.ERHAN;
import static az.tabletennis.HeadToHeadFixtures.HISTORICAL;
import static az.tabletennis.HeadToHeadFixtures.ILQAR;
import static az.tabletennis.HeadToHeadFixtures.KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.KHAYAL_FIRDOVSI;
import static az.tabletennis.HeadToHeadFixtures.NEWER;
import static az.tabletennis.HeadToHeadFixtures.REFRESH_DATE;
import static az.tabletennis.HeadToHeadFixtures.VAQIF_SHAKIR;
import static az.tabletennis.HeadToHeadFixtures.ZAUR_KHAYAL;
import static az.tabletennis.HeadToHeadFixtures.directory;
import static az.tabletennis.HeadToHeadFixtures.directoryPlayer;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assume.assumeTrue;

import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.VectorDrawable;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import okio.ByteString;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class HeadToHeadDeviceTest {
    private static final String ILQAR_PHOTO = "/portraits/ilqar.png";
    private static final String ALIKHAN_PHOTO = "/portraits/elixan.png";
    private static final String KHAYAL_PHOTO = "/portraits/xeyal.png";
    private static final String ASHRAF_PROFILE = ASHRAF + " · Profil 15";
    private static final String ASHRAF_NAMESAKE = ASHRAF + " · Profil 115";
    private static final String ILQAR_PROFILE = ILQAR + " · Profil 13";
    private static final String ILQAR_NAMESAKE = ILQAR + " · Profil 113";
    private static final String LEGACY_REFRESH_DATE = "Mənbənin yenilənmə tarixi: 26.03.2026";

    @Test public void menuSearchAndDetailsReturnWorkWithTheInstalledApp() throws Exception {
        // arrange
        var application = ApplicationProvider.<FixtureTestRunner.FixtureApplication>getApplicationContext();
        var arguments = InstrumentationRegistry.getArguments();
        boolean exerciseRetry = "light".equals(arguments.getString("capturePrefix"));
        AtomicBoolean doublesUnavailable = new AtomicBoolean(exerciseRetry);
        Map<String, ByteString> portraits = Map.of(ILQAR_PHOTO, portraitFixture(ILQAR_PHOTO),
                ALIKHAN_PHOTO, portraitFixture(ALIKHAN_PHOTO), KHAYAL_PHOTO, portraitFixture(KHAYAL_PHOTO));
        if (exerciseRetry) givenComparisonFromBeforePairSelection();
        try (MockWebServer server = new MockWebServer()) {
            givenPublishedResults(server, application, portraits, doublesUnavailable);

            // act
            try (ActivityScenario<RankingsActivity> rankings = ActivityScenario.launch(RankingsActivity.class)) {
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.privacy_policy)).perform(scrollTo());

                // assert
                onView(withId(R.id.tournament_alerts)).check(matches(hasLeadingIcon()));
                onView(withId(R.id.privacy_policy)).check(matches(hasLeadingIcon()));
                capture("head-to-head-menu");

                // act
                onView(withId(R.id.destination_head_to_head)).perform(scrollTo());

                // assert
                onView(withId(R.id.destination_head_to_head)).check(matches(withText("Üz-üzə")));

                // act
                onView(withId(R.id.destination_head_to_head)).perform(click());
                selectPlayer(R.id.head_to_head_first, "Səf", ASHRAF_PROFILE);
                showSuggestions(R.id.head_to_head_second, "İlq");
                awaitView(suggestion(ILQAR_PROFILE));
                onView(suggestion(ILQAR_PROFILE)).perform(scrollTo());

                // assert
                awaitView(suggestionPortrait(ILQAR_PROFILE, true));

                // act
                onView(suggestion(ILQAR_NAMESAKE)).perform(scrollTo());

                // assert
                awaitView(suggestionPortrait(ILQAR_NAMESAKE, false));
                capture("head-to-head-singles-suggestions");

                // act
                onView(suggestion(ILQAR_PROFILE)).perform(scrollTo(), click());

                // assert
                awaitView(portraitBeside(withId(R.id.head_to_head_second), playerImage(true)));

                // act
                onView(withText("Axtar")).perform(scrollTo(), click());

                // assert
                awaitView(withText("Axtarış tamamlandı"));
                onView(withText("Qələbə sayı")).perform(scrollTo()).check(matches(isDisplayed()));
                onView(withText("3–4")).perform(scrollTo()).check(matches(isDisplayed()));
                onView(withText(REFRESH_DATE)).perform(scrollTo()).check(matches(isDisplayed()));
                onView(summaryName(ILQAR)).perform(scrollTo());
                awaitView(portraitBeside(summaryName(ILQAR), playerImage(true)));
                awaitView(portraitBeside(summaryName(ASHRAF), playerImage(false)));
                capture("head-to-head-singles-summary");
                onView(withContentDescription(ARCHIVE_TOURNAMENT)).check(matches(withId(R.id.match_card)));
                onView(withContentDescription(ARCHIVE_TEAM_GAME)).check(matches(withId(R.id.match_card)));
                onView(withContentDescription(NEWER)).check(matches(withId(R.id.match_card)));
                onView(withContentDescription(ARCHIVE_FINAL_DUEL)).check(matches(withId(R.id.match_card)));
                onView(withContentDescription(ARCHIVE_FINAL_DUEL)).perform(scrollTo());
                capture("head-to-head-singles-duel");

                // act
                onView(withContentDescription(ARCHIVE_TEAM_GAME)).perform(scrollTo());
                capture("head-to-head-team-game");
                int position = scrollPosition();
                onView(withContentDescription(ARCHIVE_TEAM_GAME)).perform(click());

                // assert
                awaitView(withText("12 Nov. 2026"));
                awaitView(withText("Komanda Liqası"));
                onView(withId(R.id.match_score_left)).check(matches(withText("2")));
                onView(withId(R.id.match_score_right)).check(matches(withText("3")));
                capture("head-to-head-team-game-details");

                // act
                pressBack();

                // assert
                assertThat(scrollPosition(), is(position));
                onView(withId(R.id.head_to_head_first)).check(matches(withText(ASHRAF)));
                onView(withId(R.id.head_to_head_second)).check(matches(withText(ILQAR)));
                onView(withContentDescription(ARCHIVE_TEAM_GAME)).check(matches(withId(R.id.match_card)));

                // act
                selectPlayer(R.id.head_to_head_first, "Səf", ASHRAF_NAMESAKE);
                onView(withText("Axtar")).perform(scrollTo(), click());

                // assert
                awaitView(withText("Axtarış tamamlandı"));
                onView(withText("1–0")).perform(scrollTo()).check(matches(isDisplayed()));

                // act
                onView(withId(R.id.head_to_head_doubles)).perform(scrollTo(), click());
                openPairPicker(R.id.head_to_head_left_pair);

                // assert
                checkPairOrder(ALIKHAN_KHAYAL, ELCHIN_ERHAN);
                onView(withText(ELCHIN_ERHAN)).check(matches(isDisplayed()));

                // act
                onData(anything()).inAdapterView(withId(R.id.head_to_head_pair_list)).atPosition(1)
                        .onChildView(withText(ELCHIN_ERHAN)).perform(click());
                openPairPicker(R.id.head_to_head_right_pair);
                onView(withId(R.id.head_to_head_pair_filter)).perform(click(), replaceText("HESH"), closeSoftKeyboard());

                // assert
                onView(withText(ALIKHAN_KHAYAL)).check(matches(isDisplayed()));
                checkPairOrder(ALIKHAN_KHAYAL, ZAUR_KHAYAL);
                if (exerciseRetry) onView(withText(KHAYAL_FIRDOVSI)).check(matches(isDisplayed()));
                awaitView(portraitBeside(withText(ALIKHAN_KHAYAL), pairImages(true, true)));
                ScreenshotCheckpoint.captureDisplay(captureFile("head-to-head-doubles-suggestions"));
                if ("narrow-large".equals(InstrumentationRegistry.getArguments().getString("capturePrefix"))) {
                    throw new AssertionError("Deliberate early pilot failure after capturing the doubles pair picker");
                }

                // act
                onView(portraitBeside(withText(ALIKHAN_KHAYAL), pairImages(true, true))).perform(click());
                onView(withId(R.id.head_to_head_doubles)).perform(scrollTo());
                onView(withId(R.id.head_to_head_right_pair)).perform(scrollTo());

                // assert
                awaitView(portraitBeside(withId(R.id.head_to_head_right_pair), pairImages(true, true)));
                capture("head-to-head-doubles-form");

                // act
                onView(withText("Axtar")).perform(scrollTo(), click());
                if (exerciseRetry) {
                    // assert
                    awaitView(withText("Axtarış tamamlanmadı"));
                    onView(withText("Yenidən cəhd et")).perform(scrollTo()).check(matches(isDisplayed()));
                    capture("head-to-head-retry");

                    // arrange
                    doublesUnavailable.set(false);

                    // act
                    onView(withText("Yenidən cəhd et")).perform(click());
                }

                // assert
                awaitView(withText("Axtarış tamamlandı"));
                awaitView(allOf(withText("2–1"), isDisplayed()));
                onView(withText("Qələbə sayı")).perform(scrollTo()).check(matches(isDisplayed()));
                onView(withText(REFRESH_DATE)).perform(scrollTo()).check(matches(isDisplayed()));
                onView(summaryName(ALIKHAN + "\n" + KHAYAL)).perform(scrollTo());
                onView(summaryName(ELCHIN + "\n" + ERHAN)).check(matches(isDisplayed()));
                awaitView(portraitBeside(summaryName(ALIKHAN + "\n" + KHAYAL), pairImages(true, true)));
                capture("head-to-head-results");
                onView(withContentDescription(DOUBLES_TEAM_GAME)).check(matches(withId(R.id.match_card)));

                // act
                onView(withContentDescription(DOUBLES)).perform(scrollTo());
                int doublesPosition = scrollPosition();
                onView(withContentDescription(DOUBLES)).perform(click());

                // assert
                awaitView(withText("09 Nov. 2026"));
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("2")));

                // act
                pressBack();

                // assert
                assertThat(scrollPosition(), is(doublesPosition));
                onView(withId(R.id.head_to_head_left_pair)).check(matches(withText(ELCHIN_ERHAN)));
                onView(withId(R.id.head_to_head_right_pair)).check(matches(withText(ALIKHAN_KHAYAL)));
                onView(withContentDescription(DOUBLES)).check(matches(withId(R.id.match_card)));
                capture("head-to-head-return");
            } finally {
                application.fixtureClient = null;
            }
        }
    }

    // The verifier disables networking and force-stops the app between these two instrumentation runs.
    @Test public void reopensSavedComparisonsAfterAnOfflineRestart() throws Exception {
        // arrange
        assumeTrue("Requires the verifier's offline restart phase",
                "light-offline".equals(InstrumentationRegistry.getArguments().getString("capturePrefix")));
        try (ActivityScenario<HeadToHeadActivity> screen = ActivityScenario.launch(HeadToHeadActivity.class)) {
            // act
            selectPlayer(R.id.head_to_head_first, "İlq", ILQAR);
            showSuggestions(R.id.head_to_head_second, "Səf");

            // assert
            awaitView(suggestion(ASHRAF_PROFILE));
            awaitView(suggestion(ASHRAF_NAMESAKE));
            onView(suggestion(ASHRAF_NAMESAKE)).perform(scrollTo()).check(matches(isDisplayed()));
            capture("head-to-head-offline-namesakes");

            // act
            onView(suggestion(ASHRAF_PROFILE)).perform(scrollTo(), click());
            onView(withText("Axtar")).perform(scrollTo(), click());

            // assert
            awaitView(withText("Axtarış tamamlandı"));
            onView(withText("4–3")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(REFRESH_DATE)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription(ARCHIVE_TEAM_GAME)).check(matches(withId(R.id.match_card)));
            onView(summaryName(ILQAR)).perform(scrollTo());
            awaitView(portraitBeside(summaryName(ILQAR), playerImage(true)));
            capture("head-to-head-offline-singles");

            // act
            onView(withId(R.id.head_to_head_doubles)).perform(scrollTo(), click());
            openPairPicker(R.id.head_to_head_left_pair);

            // assert
            onView(withText(KHAYAL_FIRDOVSI)).check(matches(isDisplayed()));

            // act
            onView(withId(R.id.head_to_head_pair_filter)).perform(click(), replaceText("HESH / elix"), closeSoftKeyboard());

            // assert
            checkPairOrder(ALIKHAN_KHAYAL);
            awaitView(portraitBeside(withText(ALIKHAN_KHAYAL), pairImages(true, true)));

            // act
            onView(withText(ALIKHAN_KHAYAL)).perform(click());
            openPairPicker(R.id.head_to_head_right_pair);

            // assert
            onView(withText(KHAYAL_FIRDOVSI)).check(doesNotExist());

            // act
            onView(withText(ELCHIN_ERHAN)).perform(click());
            onView(withText("Axtar")).perform(scrollTo(), click());

            // assert
            awaitView(withText("Axtarış tamamlandı"));
            onView(withText("1–2")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(REFRESH_DATE)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription(DOUBLES_TEAM_GAME_REVERSED)).check(matches(withId(R.id.match_card)));
            onView(summaryName(ALIKHAN + "\n" + KHAYAL)).perform(scrollTo());
            awaitView(portraitBeside(summaryName(ALIKHAN + "\n" + KHAYAL), pairImages(true, true)));
            capture("head-to-head-offline-doubles");

            // act
            openPairPicker(R.id.head_to_head_left_pair);
            onView(withId(R.id.head_to_head_pair_filter)).perform(click(), replaceText("kerim / XEY"), closeSoftKeyboard());
            onView(withText(KHAYAL_FIRDOVSI)).perform(click());
            onView(withText("Axtar")).perform(scrollTo(), click());

            // assert
            awaitView(withText("Axtarış tamamlanmadı"));
            onView(withText("Yenidən cəhd et")).perform(scrollTo()).check(matches(isDisplayed()));

            // act
            openPairPicker(R.id.head_to_head_right_pair);
            onView(withText(VAQIF_SHAKIR)).perform(click());
            onView(withText("Axtar")).perform(scrollTo(), click());

            // assert
            awaitView(withText("Axtarış tamamlandı"));
            onView(withText("1–0")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(LEGACY_REFRESH_DATE)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription(HISTORICAL)).check(matches(withId(R.id.match_card)));
            capture("head-to-head-offline-legacy-doubles");
        }
    }

    private void givenComparisonFromBeforePairSelection() throws IOException {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var archive = new File(instrumentation.getTargetContext().getFilesDir(), "saved-head-to-head");
        try (var fixture = instrumentation.getContext().getAssets().open("head-to-head/legacy-doubles.archive")) {
            Files.copy(fixture, archive.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void givenPublishedResults(MockWebServer server, FixtureTestRunner.FixtureApplication application,
                                       Map<String, ByteString> portraits, AtomicBoolean doublesUnavailable) throws Exception {
        Map<String, String> pages = new HashMap<>();
        HeadToHeadFixtures.publish(pages);
        HeadToHeadFixtures.publishDoubles(pages);
        HeadToHeadFixtures.publishHistoricalDoubles(pages);
        HeadToHeadFixtures.publishPairDirectory(pages);
        HeadToHeadFixtures.publishTournamentArchive(pages);
        pages.put("/search?query=s%C9%99f", directory(directoryPlayer(15, ASHRAF, null), directoryPlayer(115, ASHRAF, null)));
        pages.put("/search?query=ilq", directory(directoryPlayer(13, ILQAR, ILQAR_PHOTO),
                directoryPlayer(113, ILQAR, "/portraits/unavailable.png")));
        pages.put("/players/7", playerProfile(7, ALIKHAN, ALIKHAN_PHOTO));
        pages.put("/players/70", playerProfile(70, KHAYAL, KHAYAL_PHOTO));
        new RankingsStore(application).write(new RankingSnapshot(
                Collections.singletonList(new RankingSnapshot.Player(13, ILQAR, 894)), application.clock().millis()));
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                if (HeadToHeadFixtures.DOUBLES_SHARD.equals(request.getPath()) && doublesUnavailable.get())
                    return new MockResponse().setResponseCode(503);
                ByteString portrait = portraits.get(request.getPath());
                if (portrait != null) return new MockResponse().setHeader("Content-Type", "image/png")
                        .setBody(new Buffer().write(portrait));
                String page = pages.get(request.getPath());
                if (page == null) return new MockResponse().setResponseCode(404);
                return new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(page);
            }
        });
        application.hostWebsiteFixtures(server);
    }

    private String playerProfile(int id, String name, String portrait) {
        return "<div id='center'><div class='player-block'><div class='name-div'>" + name
                + "</div><div class='player-block-picture'><img src='" + portrait + "'></div></div>"
                + "<div id='chart-user-id'>" + id + "</div></div>";
    }

    private void selectPlayer(int id, String query, String name) {
        showSuggestions(id, query);
        Matcher<View> button = suggestion(name);
        awaitView(button);
        onView(button).perform(scrollTo(), click());
    }

    private void checkPairOrder(String... labels) {
        onView(withId(R.id.head_to_head_pair_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            for (int position = 0; position < labels.length; position++) {
                TextView label = list.getChildAt(position).findViewById(android.R.id.text1);
                assertThat(label.getText().toString(), is(labels[position]));
            }
        });
    }

    private void openPairPicker(int id) {
        Matcher<View> field = allOf(withId(id), withEffectiveVisibility(Visibility.VISIBLE));
        awaitView(field);
        onView(field).perform(scrollTo(), click());
        awaitView(withId(R.id.head_to_head_pair_filter));
    }

    private void showSuggestions(int id, String query) {
        onView(withId(id)).perform(scrollTo(), click(), replaceText(query), closeSoftKeyboard());
    }

    private Matcher<View> suggestion(String name) {
        return allOf(isAssignableFrom(Button.class), withText(name));
    }

    private Matcher<View> suggestionPortrait(String label, boolean available) {
        return allOf(withId(android.R.id.icon), hasSibling(suggestion(label)), playerImage(available));
    }

    private Matcher<View> portraitBeside(Matcher<View> label, Matcher<View> image) {
        return allOf(withId(android.R.id.icon), hasSibling(label), hasDescendant(image), isDisplayed());
    }

    private Matcher<View> summaryName(String name) {
        return allOf(withText(name), isDescendantOfA(withId(R.id.head_to_head_summary)));
    }

    private Matcher<View> playerImage(boolean available) {
        return new BoundedMatcher<View, ImageView>(ImageView.class) {
            @Override protected boolean matchesSafely(ImageView view) {
                return available ? view.getDrawable() instanceof BitmapDrawable : view.getDrawable() instanceof VectorDrawable;
            }

            @Override public void describeTo(Description description) {
                description.appendText(available ? "player photo" : "player silhouette");
            }
        };
    }

    private Matcher<View> pairImages(boolean first, boolean second) {
        return new BoundedMatcher<View, DoublesPortraitView>(DoublesPortraitView.class) {
            @Override protected boolean matchesSafely(DoublesPortraitView view) {
                return playerImage(first).matches(view.first) && playerImage(second).matches(view.second);
            }

            @Override public void describeTo(Description description) {
                description.appendText("first ").appendDescriptionOf(playerImage(first))
                        .appendText(", second ").appendDescriptionOf(playerImage(second));
            }
        };
    }

    private Matcher<View> hasLeadingIcon() {
        return new BoundedMatcher<View, TextView>(TextView.class) {
            @Override protected boolean matchesSafely(TextView view) {
                return view.getCompoundDrawablesRelative()[0] instanceof VectorDrawable;
            }

            @Override public void describeTo(Description description) {
                description.appendText("leading menu icon");
            }
        };
    }

    private ByteString portraitFixture(String path) throws Exception {
        try (var input = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(path.substring(1))) {
            return ByteString.of(input.readAllBytes());
        }
    }

    private void awaitView(Matcher<View> matcher) {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (true) {
            try {
                onView(matcher).check((view, missing) -> { if (missing != null) throw missing; });
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    private int scrollPosition() {
        int[] position = new int[1];
        onView(withId(R.id.main_scroll)).check((view, missing) -> {
            if (missing != null) throw missing;
            position[0] = ((ScrollView) view).getScrollY();
        });
        return position[0];
    }

    private void capture(String id) throws Exception {
        ScreenshotCheckpoint.captureWindow(captureFile(id));
    }

    private File captureFile(String id) {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "local");
        File directory = new File(instrumentation.getTargetContext().getExternalFilesDir(null), "head-to-head");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save screenshots");
        return new File(directory, prefix + "-" + id + ".png");
    }
}
