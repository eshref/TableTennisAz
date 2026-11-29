package az.tabletennis;

import static az.tabletennis.LeagueFixtures.FIRST_THUMBNAIL;
import static az.tabletennis.LeagueFixtures.CHANNEL_2024;
import static az.tabletennis.LeagueFixtures.GALLERY_2025;
import static az.tabletennis.LeagueFixtures.HISTORICAL_PATH;
import static az.tabletennis.LeagueFixtures.HISTORICAL_SEASON;
import static az.tabletennis.LeagueFixtures.INDEX_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_PATH;
import static az.tabletennis.LeagueFixtures.LATEST_SEASON;
import static az.tabletennis.LeagueFixtures.LATER_PHOTO;
import static az.tabletennis.LeagueFixtures.LATER_THUMBNAIL;
import static az.tabletennis.LeagueFixtures.MIXED_FIXTURE;
import static az.tabletennis.LeagueFixtures.RESULTS_2025;
import static az.tabletennis.LeagueFixtures.RESULTS_2026;
import static az.tabletennis.LeagueFixtures.ROSTER_PLAYER;
import static az.tabletennis.LeagueFixtures.SEASON_2024;
import static az.tabletennis.LeagueFixtures.UNAVAILABLE_PHOTO;
import static az.tabletennis.LeagueFixtures.UNAVAILABLE_THUMBNAIL;
import static az.tabletennis.LeagueFixtures.UPCOMING_2025;
import static az.tabletennis.LeagueFixtures.UPCOMING_2026;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

import android.graphics.drawable.BitmapDrawable;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.view.View;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.widget.ImageView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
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
public class LeagueDeviceTest {
    @Test public void leagueStandingsRosterInformationResultsAndScheduleFollowTheSelectedSeason() throws Exception {
        // arrange
        try (var server = new MockWebServer()) {
            var scheduleUnavailable = new AtomicBoolean(true);
            givenLeagueSeasons(server, scheduleUnavailable);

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
                onView(withText(R.string.league_about)).perform(scrollTo(), click());

                // assert
                awaitText("12.01.2026");
                onView(withText(R.string.league_photos)).check(doesNotExist());
                onView(withText(R.string.league_watch_video)).check(doesNotExist());
                onView(withText(R.string.league_youtube_channel)).check(doesNotExist());
                capture("league-about-no-photos");

                // act
                pressBack();
                onView(withText(R.string.results_title)).perform(scrollTo(), click());
                awaitText("1–5");
                onView(withText(R.string.league_upcoming)).perform(click());

                // assert
                awaitText("Planlaşdırılmış matçlar mövcud deyil.");
                onView(withText(LATEST_SEASON)).check(matches(isDisplayed()));
                onView(withText(R.string.league_no_upcoming)).check(matches(isDisplayed()));
                capture("league-schedule-empty");

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_results)).check(matches(isDisplayed()));
                onView(withText(LATEST_SEASON)).check(matches(isDisplayed()));

                // act
                pressBack();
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
                onView(withText(R.string.league_about)).perform(scrollTo(), click());
                awaitText("09.12.2024");

                // assert
                onView(withText(R.string.league_about)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_SEASON)).check(matches(isDisplayed()));
                onView(withText(startsWith("Sayca 4-cü olan bu ənənəvi yarış")))
                        .check(matches(withText(endsWith("Hər bir komandaya uğurlar!"))));

                // act & assert
                onView(withText("09.12.2024")).perform(scrollTo()).check(matches(isDisplayed()));
                capture("league-about");

                // act & assert
                onView(withText("Bakı, Tbilisi pr. 12")).perform(scrollTo()).check(matches(isDisplayed()));
                capture("league-about-venue");

                // act
                onView(withText("Videoya bax 1")).perform(scrollTo(), click());

                // assert
                onView(withText(R.string.league_video)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_SEASON)).check(matches(isDisplayed()));
                awaitMediaPage("League clip fixture");
                capture("league-video-player");

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_about)).check(matches(isDisplayed()));
                onView(withText("Videoya bax 1")).check(matches(isDisplayed()));

                // act
                onView(withText("Videoya bax 2")).perform(scrollTo(), click());

                // assert
                onView(withText(R.string.league_video)).check(matches(isDisplayed()));
                awaitView(allOf(withText(R.string.league_video_unavailable), isDisplayed()));
                onView(withText(R.string.league_video_unavailable)).check(matches(isDisplayed()));
                capture("league-video-unavailable");

                // act
                onView(withContentDescription(R.string.back)).perform(click());

                // assert
                onView(withText(R.string.league_about)).check(matches(isDisplayed()));
                onView(withText("Videoya bax 2")).check(matches(isDisplayed()));
                capture("league-video-return");

                // act
                onView(withText(R.string.league_photos)).perform(scrollTo(), click());
                awaitText("Daha çox yüklə");
                onView(withText(R.string.load_more)).perform(scrollTo(), click());

                // assert
                awaitView(withContentDescription("Şəkil 2"));
                onView(withText(R.string.load_more)).check(doesNotExist());

                // act
                var laterThumbnail = withContentDescription("Şəkil 2");
                onView(laterThumbnail).perform(scrollTo());

                // assert
                awaitView(allOf(laterThumbnail, hasDescendant(loadedPhoto(360))));
                capture("league-gallery");

                // act
                onView(laterThumbnail).perform(click());

                // assert
                onView(withText("Şəkil 2")).check(matches(isDisplayed()));
                awaitView(allOf(withId(R.id.league_photo), loadedPhoto(960)));
                capture("league-photo");

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_gallery)).check(matches(isDisplayed()));
                onView(laterThumbnail).check(matches(isDisplayed()));
                capture("league-gallery-return");

                // act
                onView(withContentDescription("Şəkil 3")).perform(scrollTo(), click());

                // assert
                awaitText("Şəkil yüklənmədi.");
                onView(withText("Şəkil 3")).check(matches(isDisplayed()));
                capture("league-photo-unavailable");

                // act
                onView(withContentDescription(R.string.back)).perform(click());

                // assert
                onView(withText(R.string.league_gallery)).check(matches(isDisplayed()));

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_about)).check(matches(isDisplayed()));
                onView(withText(R.string.league_photos)).check(matches(isDisplayed()));

                // act & assert
                onView(withText(HISTORICAL_SEASON)).perform(scrollTo()).check(matches(isDisplayed()));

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

                // act
                onView(withText(R.string.league_upcoming)).perform(click());

                // assert
                awaitText("Məlumat yüklənmədi. İnternet bağlantısını yoxlayın.");
                onView(withId(R.id.retry)).check(matches(isDisplayed()));
                capture("league-schedule-retry");

                // arrange
                scheduleUnavailable.set(false);

                // act
                onView(withId(R.id.retry)).perform(click());

                // assert
                awaitText("14:30");
                onView(withText(R.string.league_upcoming)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_SEASON)).check(matches(isDisplayed()));
                onView(withText("19 Apr. 2025")).check(matches(isDisplayed()));

                // act & assert
                onView(withText("14:30")).perform(scrollTo()).check(matches(isDisplayed()));
                onView(withText("SUPERNOVA")).check(matches(isDisplayed()));
                onView(withText("FREDOMAX 666")).check(matches(isDisplayed()));
                capture("league-schedule-populated");

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_results)).check(matches(isDisplayed()));
                onView(withText(HISTORICAL_SEASON)).check(matches(isDisplayed()));
                capture("league-schedule-return");

                // act
                pressBack();
                onView(withId(R.id.league_season)).perform(scrollTo(), click());
                onData(equalTo((Object) SEASON_2024)).inRoot(isDialog()).perform(click());
                awaitText("BTTC N1");
                onView(withText(R.string.league_about)).perform(scrollTo(), click());
                awaitView(withText(R.string.league_youtube_channel));
                onView(withText(R.string.league_youtube_channel)).perform(scrollTo(), click());

                // assert
                onView(withText(R.string.league_channel)).check(matches(isDisplayed()));
                onView(withText(CHANNEL_2024)).check(matches(isDisplayed()));
                onView(withText(SEASON_2024)).check(matches(isDisplayed()));
                awaitMediaPage("Baku Table Tennis Club");
                capture("league-channel-browser");

                // act
                pressBack();

                // assert
                onView(withText(R.string.league_about)).check(matches(isDisplayed()));
                onView(withText(R.string.league_youtube_channel)).check(matches(isDisplayed()));
                capture("league-channel-return");

                // act
                pressBack();

                // assert
                onView(withId(R.id.league_season)).check(matches(withText(SEASON_2024)));
            }
        }
    }

    private void givenLeagueSeasons(MockWebServer server, AtomicBoolean scheduleUnavailable) throws Exception {
        var app = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        // The display matrix repeats the journey on the same installation.
        new AtomicFile(new File(app.getFilesDir(), "saved-league-upcoming-260")).delete();
        new AtomicFile(new File(app.getFilesDir(), "saved-league-gallery-260")).delete();
        var pages = new HashMap<String, String>();
        pages.put(INDEX_PATH, LeagueFixtures.indexIncluding2024());
        pages.put(LATEST_PATH, LeagueFixtures.latest());
        pages.put(HISTORICAL_PATH, LeagueFixtures.seasonWithVideos("missingClip"));
        pages.put("/events/252", LeagueFixtures.seasonWithChannel());
        pages.put(RESULTS_2025, LeagueFixtures.firstResults());
        pages.put(RESULTS_2026, LeagueFixtures.latestResults());
        pages.put(UPCOMING_2025, LeagueFixtures.upcomingFixtures());
        pages.put(UPCOMING_2026, LeagueFixtures.emptySchedule());
        pages.put(GALLERY_2025, LeagueFixtures.firstGalleryPage());
        pages.put(GALLERY_2025 + "?page=2", LeagueFixtures.secondGalleryPage());
        pages.put("/matches/13114", LeagueFixtures.mixedFixtureMatch());
        Map<String, ByteString> photos = new HashMap<>();
        for (String path : new String[] {FIRST_THUMBNAIL, LATER_THUMBNAIL, LATER_PHOTO, UNAVAILABLE_THUMBNAIL}) {
            try (var input = InstrumentationRegistry.getInstrumentation().getContext().getAssets()
                    .open(path.replace("/uploads/", "leagues/"))) {
                photos.put(path, ByteString.of(input.readAllBytes()));
            }
        }
        long now = app.clock().millis();
        new RankingsStore(app).write(new RankingSnapshot(
                Collections.singletonList(new RankingSnapshot.Player(13, "İlqar Həsənov", 894)), now));
        var profile = new PlayerProfile(74, ROSTER_PLAYER, null, Collections.emptyList(), Collections.emptyList(), null);
        new SavedDataStore<>(app, "profile-74", PlayerProfile.class).write(new SavedData<>(profile, now));
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                if (UPCOMING_2025.equals(request.getPath()) && scheduleUnavailable.get())
                    return new MockResponse().setResponseCode(503);
                if (UNAVAILABLE_PHOTO.equals(request.getPath())) return new MockResponse().setResponseCode(503);
                ByteString photo = photos.get(request.getPath());
                if (photo != null) {
                    return new MockResponse().setHeader("Content-Type", "image/jpeg").setBody(new Buffer().write(photo));
                }
                String page = pages.get(request.getPath());
                if (page == null) return new MockResponse().setResponseCode(404);
                return new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(page);
            }
        });
        app.hostWebsiteFixtures(server);
        app.fixtureLeagueMedia = url -> {
            if (!"www.youtube.com".equals(url.getHost())) return null;
            return switch (url.toString()) {
                case CHANNEL_2024 -> mediaResponse("text/html", """
                        <!doctype html><meta name="viewport" content="width=device-width">
                        <h1>Baku Table Tennis Club</h1><p>@bakutabletennisclub917</p>
                        """);
                case "https://www.youtube.com/iframe_api" -> mediaResponse("text/javascript", """
                        window.YT = { Player: function(id, options) {
                          if (options.videoId === '%s') {
                            document.getElementById(id).innerHTML = '<h1 style="color:white">League clip fixture</h1>';
                            options.events.onReady();
                          } else {
                            options.events.onError({data: 100});
                          }
                        }};
                        onYouTubeIframeAPIReady();
                        """.formatted(LeagueFixtures.VIDEO_FIXTURE_ID));
                default -> new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                        Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
            };
        };
    }

    private WebResourceResponse mediaResponse(String type, String text) {
        return new WebResourceResponse(type, "UTF-8",
                new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private void awaitMediaPage(String expected) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        String visibleText;
        do {
            var text = new CompletableFuture<String>();
            onView(withId(R.id.league_media_web)).check((view, missing) -> {
                if (missing != null) throw missing;
                ((WebView) view).evaluateJavascript("document.body && document.body.innerText", text::complete);
            });
            visibleText = text.get(3, TimeUnit.SECONDS);
            if (visibleText.contains(expected)) {
                onView(withId(R.id.league_media_web)).check(matches(isDisplayed()));
                return;
            }
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < deadline);
        throw new AssertionError("Expected " + expected + " on the media page. Found " + visibleText);
    }

    private void awaitText(String text) {
        awaitView(withText(text));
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

    private Matcher<View> loadedPhoto(int longestEdge) {
        return new BoundedMatcher<View, ImageView>(ImageView.class) {
            @Override protected boolean matchesSafely(ImageView view) {
                if (!(view.getDrawable() instanceof BitmapDrawable photo)) return false;
                return Math.max(photo.getBitmap().getWidth(), photo.getBitmap().getHeight()) == longestEdge;
            }

            @Override public void describeTo(Description description) {
                description.appendText("loaded photo with longest edge ").appendValue(longestEdge);
            }
        };
    }

    private void capture(String name) throws Exception {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "local");
        var directory = new File(context.getExternalFilesDir(null), "leagues");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save league screenshots");
        ScreenshotCheckpoint.captureWindow(new File(directory, prefix + "-" + name + ".png"));
    }
}
