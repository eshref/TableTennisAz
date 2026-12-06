package az.tabletennis;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeTrue;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.SystemClock;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import org.junit.runner.RunWith;

/** The Results journey force-stops the app between these two instrumentation invocations. */
@RunWith(AndroidJUnit4.class)
public class TournamentAlertLaunchDeviceTest {
    private static final String PATH = "/tournaments-v1.json";
    private static final String SAVED = "Gəncə Şəxsi Kuboku";
    private static final String ANNOUNCED = "Bakı Şəxsi Sınaq Kuboku";
    private static final String SAVED_CARD = """
            {"id":1901,"name":"%s","format":"singles","start":"2026-11-12","end":"2026-11-12"}
            """.formatted(SAVED);
    private static final String ANNOUNCED_CARD = """
            {"id":1902,"name":"%s","format":"singles","start":"2026-11-18","end":"2026-11-18"}
            """.formatted(ANNOUNCED);

    @Test public void postsAnAlertInTheBackgroundWithoutFetchingTheRecentCatalogue() throws Exception {
        // arrange
        assumeTrue("Requires the Results journey's background alert phase",
                "light-alert-background".equals(InstrumentationRegistry.getArguments().getString("capturePrefix")));
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var app = (FixtureTestRunner.FixtureApplication) instrumentation.getTargetContext().getApplicationContext();
        instrumentation.getUiAutomation().grantRuntimePermission(app.getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        app.fixtureAlertTopic = subscribe -> Tasks.forResult(null);
        long now = app.clock().millis();
        new RankingsStore(app).write(new RankingSnapshot(List.of(new RankingSnapshot.Player(12, "İlqar Həsənov", 800)), now));
        var saved = TournamentCatalogue.parse(catalogue("\"1901\":100", SAVED_CARD)).withDeviceHistory(null);
        new SavedDataStore<>(app, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class).write(new SavedData<>(saved, now));
        if (!Tasks.await(app.tournamentAlerts().enable(), 10, TimeUnit.SECONDS))
            throw new IllegalStateException("Could not enable fixture tournament alerts");
        var notifications = app.getSystemService(NotificationManager.class);

        try (var server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(503));
            app.hostWebsiteFixtures(server);
            try (ActivityScenario<RankingsActivity> screen = ActivityScenario.launch(launcherIntent(app))) {
                // act
                screen.moveToState(Lifecycle.State.CREATED);
                app.tournamentAlerts().receive(Map.of("eventId", "1902", "name", ANNOUNCED,
                        "publishedAt", Long.toString(app.clock().millis())));

                // assert
                assertEquals(ANNOUNCED, awaitPostedAlert(notifications).extras.getString(Notification.EXTRA_TITLE));
                assertNull("Background delivery must not request the catalogue", server.takeRequest(400, TimeUnit.MILLISECONDS));
            }
        } finally {
            notifications.cancel("1902", 0);
            app.fixtureClient = null;
        }
    }

    @Test public void opensTheAnnouncedCardInPlaceAfterRelaunchingFromTheIcon() throws Exception {
        // arrange
        assumeTrue("Requires the Results journey's relaunch after background delivery",
                "light-alert-relaunch".equals(InstrumentationRegistry.getArguments().getString("capturePrefix")));
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var app = (FixtureTestRunner.FixtureApplication) instrumentation.getTargetContext().getApplicationContext();
        var release = new CountDownLatch(1);
        try (var server = new MockWebServer()) {
            server.setDispatcher(new Dispatcher() {
                @Override public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
                    if (!PATH.equals(request.getPath())) return new MockResponse().setResponseCode(404);
                    if (!release.await(20, TimeUnit.SECONDS)) return new MockResponse().setResponseCode(504);
                    return new MockResponse().setBody(catalogue("\"1901\":100,\"1902\":200", SAVED_CARD, ANNOUNCED_CARD));
                }
            });
            app.hostWebsiteFixtures(server);

            // act
            try (ActivityScenario<RankingsActivity> screen = ActivityScenario.launch(launcherIntent(app))) {
                // assert
                var request = server.takeRequest(10, TimeUnit.SECONDS);
                assertNotNull("Launcher foreground did not check the recent catalogue", request);
                assertEquals(PATH, request.getPath());

                // act
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.destination_singles_tournaments)).perform(scrollTo(), click());

                // assert
                onView(withText(SAVED)).check(matches(isDisplayed()));
                onView(withText(ANNOUNCED)).check(doesNotExist());
                capture(app, "saved-tournament-list");

                // act
                release.countDown();

                // assert
                long deadline = SystemClock.uptimeMillis() + 10_000;
                while (true) {
                    try {
                        onView(withText(ANNOUNCED)).check(matches(isDisplayed()));
                        break;
                    } catch (NoMatchingViewException missing) {
                        if (SystemClock.uptimeMillis() >= deadline) throw missing;
                        SystemClock.sleep(100);
                    }
                }
                onView(withText(SAVED)).check(matches(isDisplayed()));
                assertEquals(1, server.getRequestCount());
                capture(app, "announced-tournament-list");
            } finally {
                release.countDown();
            }
        } finally {
            app.tournamentAlerts().clearEligibility();
            app.fixtureClient = null;
        }
    }

    private Intent launcherIntent(RankingsApplication app) {
        return app.getPackageManager().getLaunchIntentForPackage(app.getPackageName());
    }

    private Notification awaitPostedAlert(NotificationManager notifications) {
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (SystemClock.uptimeMillis() < deadline) {
            var posted = Arrays.stream(notifications.getActiveNotifications())
                    .filter(alert -> "1902".equals(alert.getTag())).findFirst();
            if (posted.isPresent()) return posted.get().getNotification();
            SystemClock.sleep(100);
        }
        throw new AssertionError("Android did not post the alert for " + ANNOUNCED);
    }

    private String catalogue(String observations, String... cards) {
        return "{\"version\":1,\"firstListed\":{" + observations + "},\"tournaments\":["
                + String.join(",", cards) + "]}";
    }

    private void capture(RankingsApplication app, String name) throws Exception {
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix");
        ScreenshotCheckpoint.captureWindow(new File(app.getExternalFilesDir(null), prefix + "-" + name + ".png"));
    }
}
