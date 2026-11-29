package az.tabletennis;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveLeagueVideoTest {
    // The sample clip in https://developers.google.com/youtube/iframe_api_reference.
    private static final String SAMPLE_VIDEO_ID = "M7lc1UVf-VE";

    @Test public void youtubeClipPlaysInTheInstalledLeaguePlayer() throws Exception {
        // arrange
        String videoId = InstrumentationRegistry.getArguments().getString("videoId", SAMPLE_VIDEO_ID);
        try (var server = new MockWebServer()) {
            var app = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                    .getTargetContext().getApplicationContext();
            server.setDispatcher(new Dispatcher() {
                @Override public MockResponse dispatch(RecordedRequest request) {
                    if (!LeagueFixtures.HISTORICAL_PATH.equals(request.getPath()))
                        return new MockResponse().setResponseCode(404);
                    return new MockResponse().setHeader("Content-Type", "text/html; charset=utf-8")
                            .setBody(LeagueFixtures.seasonWithVideo(videoId));
                }
            });
            app.hostWebsiteFixtures(server);
            var season = new LeagueSource.Season(260, LeagueFixtures.HISTORICAL_SEASON, "Finished");
            try (var about = ActivityScenario.launch(LeagueAboutActivity.open(app, season))) {
                await(withText(R.string.league_watch_video));

                // act
                onView(withText(R.string.league_watch_video)).perform(scrollTo(), click());
                try {
                    await(allOf(withText(R.string.league_media_loading), not(isDisplayed())));
                    onView(withId(R.id.league_media_web)).perform(click());

                    // assert
                    await(allOf(withText(R.string.league_video_playing), isDisplayed()));
                    onView(withText(R.string.league_video)).check(matches(isDisplayed()));
                    onView(withText(LeagueFixtures.HISTORICAL_SEASON)).check(matches(isDisplayed()));
                    ScreenshotCheckpoint.captureWindow(new File(app.getFilesDir(), "live-league-playback.png"));
                } finally {
                    ScreenshotCheckpoint.captureWindow(new File(app.getFilesDir(), "live-league-last-screen.png"));
                }
            }
        }
    }

    private void await(Matcher<View> visibleState) {
        long deadline = SystemClock.elapsedRealtime() + 45_000;
        while (true) {
            onView(allOf(withText(R.string.league_video_unavailable), isDisplayed())).check(doesNotExist());
            try {
                onView(visibleState).check((view, missing) -> { if (missing != null) throw missing; });
                return;
            } catch (NoMatchingViewException missing) {
                if (SystemClock.elapsedRealtime() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }
}
