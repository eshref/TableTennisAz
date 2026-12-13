package az.tabletennis;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.hasSibling;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static az.tabletennis.PublishedResultsFixtures.day;
import static az.tabletennis.PublishedResultsFixtures.page;
import static az.tabletennis.PublishedResultsFixtures.row;
import static java.util.Arrays.asList;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.UiAutomation;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.VectorDrawable;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.TaskCompletionSource;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Installed native rendering and Back journey, complementary to the HTTP-fixture tests. */
@RunWith(AndroidJUnit4.class)
public class ResultsDeviceTest {
    private static final String FIRST = "Əbdürrəhman Məmmədəmin Azərbaycanlı Həsənov";
    private static final String SECOND = "Məryəm Əbdülrəhim Azərbaycanlı İmanova";
    private static final String EVENT = "Bakı həvəskarlar kuboku 2026";
    private static final String STAGE = "3-cü yer oyunu";
    private static final String CARD = "16 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · "
            + EVENT + " · Tək · Turnir · " + STAGE;
    private static final String DOUBLES_DUEL = "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
            + "Şəms Quliyeva / Işıl Əliyeva · 3-2 · Duello · Qoşalar · Duel";
    private static final String DOUBLES_EVENT = "Bakı Qoşa Kuboku 2026";
    private static final String OLDER_DOUBLES_EVENT = "Gəncə Qoşa Kuboku";
    private static final String DOUBLES_CARD = "15 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
            + "Şəms Quliyeva / Işıl Əliyeva · 3-2 · " + DOUBLES_EVENT + " · Qoşalar · Turnir · Final";

    @Test public void controlsAlertsRefreshesTheOpenDoublesListAndOpensBothResults() throws Exception {
        // arrange
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var application = (FixtureTestRunner.FixtureApplication) instrumentation.getTargetContext().getApplicationContext();
        UiAutomation system = instrumentation.getUiAutomation();
        AccessibilityServiceInfo accessibility = system.getServiceInfo();
        accessibility.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        system.setServiceInfo(accessibility);
        NotificationManager notifications = application.getSystemService(NotificationManager.class);
        boolean prompts = application.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
        boolean reuseSaved = "true".equals(InstrumentationRegistry.getArguments().getString("reuseSaved"));
        if (!prompts && !reuseSaved)
            throw new IllegalStateException("Install the app with notification permission ungranted to verify denial");
        BlockingQueue<TaskCompletionSource<Void>> subscriptions = new LinkedBlockingQueue<>();
        BlockingQueue<TaskCompletionSource<Void>> unsubscriptions = new LinkedBlockingQueue<>();
        application.fixtureAlertTopic = subscribe -> {
            var completion = new TaskCompletionSource<Void>();
            (subscribe ? subscriptions : unsubscriptions).add(completion);
            return completion.getTask();
        };
        // Each display configuration starts this opt-in scenario with alerts off.
        if (reuseSaved) application.tournamentAlerts().clearEligibility();
        String singles = "Bakı Şəxsi Sınaq Kuboku";
        String doubles = "Bakı Qoşa Sınaq Kuboku";
        long singlesId = application.clock().millis();
        long doublesId = singlesId + 1;
        long earlierId = singlesId + 2;
        String earlier = "Əvvəlki Sınaq Kuboku";
        String singlesPath = "/matches/results/event/" + singlesId;
        String doublesPath = "/matches/results/event/" + doublesId;
        String singlesFinalPage = singlesPath + "?page=2";
        String doublesFinalPage = doublesPath + "?page=2";
        Map<String, String> pages = Map.of(
                singlesPath, page(day("2026-11-16", "16 Nov. 2026",
                        row(1803, singles, "1/2", List.of("Sınaq G"), 3, 1, List.of("Sınaq H"))), nextPage(singlesFinalPage)),
                singlesFinalPage, page(day("2026-11-16", "16 Nov. 2026",
                        row(1801, singles, "Final", List.of("Sınaq A"), 3, 0, List.of("Sınaq B"))), ""),
                doublesPath, page(day("2026-11-16", "16 Nov. 2026",
                        row(1804, doubles, "1/2", List.of("Sınaq C", "Sınaq H"), 3, 1, List.of("Sınaq E", "Sınaq G"))),
                        nextPage(doublesFinalPage)),
                doublesFinalPage, page(day("2026-11-16", "16 Nov. 2026",
                        row(1802, doubles, "Final", List.of("Sınaq C", "Sınaq D"), 3, 2, List.of("Sınaq E", "Sınaq F"))), ""));
        List<String> resultRequests = new CopyOnWriteArrayList<>();
        new SavedDataStore<>(application, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class)
                .write(new SavedData<>(TournamentCatalogue.parse("{\"version\":1,\"tournaments\":[]}"), singlesId));

        try (MockWebServer website = new MockWebServer()) {
            givenResultsWebsite(website, application, pages, resultRequests);
            try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
                // act
                openAlertsSetting();

                // assert
                onView(withId(R.id.tournament_alerts_switch)).check(matches(not(isChecked())));

                if (prompts) {
                    // act
                    onView(withId(R.id.tournament_alerts_switch)).perform(click());
                    tapPermissionButton(system, "permission_deny_button");

                    // assert
                    awaitDisplayed(withText(R.string.tournament_alert_permission_required));

                    // act
                    pressBack();
                    openAlertsSetting();
                    deliverAlert(earlierId, earlier, singlesId);

                    // assert
                    awaitDisplayed(withText(R.string.tournament_alert_permission_required));
                    onView(withId(R.id.tournament_alerts_switch)).check(matches(not(isChecked())));
                    assertEquals(0, notifications.getActiveNotifications().length);
                    capture("tournament-alerts-denied");
                }

                // act
                onView(withId(R.id.tournament_alerts_switch)).perform(click());
                if (prompts) tapPermissionButton(system, "permission_allow_button");
                var subscribe = awaitTopicUpdate(subscriptions, "subscription");
                long pendingPublication = application.clock().millis();
                deliverAlert(earlierId, earlier, pendingPublication);

                // assert
                awaitDisplayed(withText(R.string.tournament_alert_subscribing));
                onView(withId(R.id.tournament_alerts_switch)).check(matches(not(isChecked())));
                assertEquals(0, notifications.getActiveNotifications().length);

                // act
                subscribe.setResult(null);

                // assert
                awaitDisplayed(allOf(withId(R.id.tournament_alerts_switch), isChecked()));

                // act
                deliverAlert(earlierId, earlier, pendingPublication);

                // assert
                assertEquals(0, notifications.getActiveNotifications().length);

                // act
                onView(withId(R.id.tournament_alerts_switch)).perform(click());
                var unsubscribe = awaitTopicUpdate(unsubscriptions, "unsubscription");
                // This publication would have qualified under the preceding opt-in.
                long offPublication = application.clock().millis();
                deliverAlert(901, EVENT, offPublication);

                // assert
                onView(withId(R.id.tournament_alerts_switch)).check(matches(not(isChecked())));
                assertEquals(0, notifications.getActiveNotifications().length);
                capture("tournament-alerts-off");

                // arrange
                unsubscribe.setResult(null);
                givenSavedTournaments();

                // act
                pressBack();
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.destination_singles_tournaments)).perform(scrollTo(), click());

                // assert
                onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(0)
                        .check(matches(hasDescendant(withText(EVENT))));

                // act
                pressBack();
                openAlertsSetting();
                onView(withId(R.id.tournament_alerts_switch)).perform(click());
                awaitTopicUpdate(subscriptions, "resubscription").setResult(null);

                // assert
                awaitDisplayed(allOf(withId(R.id.tournament_alerts_switch), isChecked()));

                // act
                deliverAlert(901, EVENT, offPublication);

                // assert
                assertEquals(0, notifications.getActiveNotifications().length);
                capture("tournament-alerts-setting");

                // arrange
                givenSavedTournaments(singlesId, doublesId);

                // act
                pressBack();
            }

            // act
            deliverAlert(singlesId, singles, application.clock().millis());

            // assert
            Notification singlesAlert = awaitPostedAlert(notifications, singlesId);
            assertEquals(singles, singlesAlert.extras.getString(Notification.EXTRA_TITLE));
            assertEquals(1, notifications.getActiveNotifications().length);

            // act
            openPostedAlert(application, system, singlesAlert);

            // assert
            String singlesFinal = "16 Nov. 2026 · Sınaq A — Sınaq B · 3-0 · " + singles + " · Tək · Turnir · Final";
            awaitDisplayed(withContentDescription(singlesFinal));
            onView(withId(R.id.search)).check(matches(withText("")));
            onView(withText(R.string.stage_final)).check(matches(isDisplayed()));
            onView(withText(R.string.load_more)).check(doesNotExist());
            assertEquals(List.of(singlesPath, singlesFinalPage), resultRequests);

            // act
            onView(withId(R.id.search)).perform(replaceText("sinaq b"), closeSoftKeyboard());

            // assert
            onView(withContentDescription(singlesFinal)).check(matches(isDisplayed()));
            onView(withText(R.string.stage_semifinal)).check(doesNotExist());
            capture("singles-alert-results");

            // act
            androidx.test.espresso.Espresso.pressBackUnconditionally();

            // act & assert
            Notification doublesAlert = verifyForegroundDoublesAlert(application, website, notifications, doublesId, doubles);

            // act
            openPostedAlert(application, system, doublesAlert);

            // assert
            String doublesFinal = "16 Nov. 2026 · Sınaq C / Sınaq D — Sınaq E / Sınaq F · 3-2 · "
                    + doubles + " · Qoşalar · Turnir · Final";
            awaitDisplayed(withContentDescription(doublesFinal));
            onView(withId(R.id.search)).check(matches(withText("")));
            onView(withText(R.string.stage_final)).check(matches(isDisplayed()));
            onView(withText(R.string.load_more)).check(doesNotExist());
            assertEquals(List.of(singlesPath, singlesFinalPage, doublesPath, doublesFinalPage), resultRequests);

            // act
            onView(withId(R.id.search)).perform(replaceText("sinaq f"), closeSoftKeyboard());

            // assert
            onView(withContentDescription(doublesFinal)).check(matches(isDisplayed()));
            onView(withText(R.string.stage_semifinal)).check(doesNotExist());
            capture("doubles-alert-results");

            // act
            androidx.test.espresso.Espresso.pressBackUnconditionally();
        } finally {
            notifications.cancelAll();
            application.tournamentAlerts().disable();
            application.fixtureAlertTopic = null;
            application.fixtureClient = null;
        }
    }

    private Notification verifyForegroundDoublesAlert(RankingsApplication application, MockWebServer website,
                                                       NotificationManager notifications, long id, String announced)
            throws Exception {
        // arrange
        String saved = "Bakı Qoşa Kuboku 2025";
        String savedCard = doublesCatalogueCard(907, saved, "2025-11-12");
        String updatedCatalogue = catalogue(savedCard, doublesCatalogueCard(id, announced, "2026-11-18"),
                doublesCatalogueCard(908, "Gəncə Qoşa Sınaq Kuboku", "2026-11-19"));
        new SavedDataStore<>(application, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class)
                .write(new SavedData<>(TournamentCatalogue.parse(catalogue(savedCard)), application.clock().millis()));
        var requested = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var results = website.getDispatcher();
        website.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
                if (!"/tournaments-v1.json".equals(request.getPath())) return results.dispatch(request);
                requested.countDown();
                if (!release.await(15, TimeUnit.SECONDS)) return new MockResponse().setResponseCode(504);
                return new MockResponse().setBody(updatedCatalogue);
            }
        });

        try (var scenario = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            onView(withId(R.id.open_menu)).perform(click());
            onView(withId(R.id.destination_doubles_tournaments)).perform(scrollTo(), click());
            onView(withId(R.id.search)).perform(replaceText("Bakı Qoşa"), closeSoftKeyboard());
            deliverAlert(id, announced, application.clock().millis());

            // assert
            assertTrue("Foreground delivery did not request the recent catalogue", requested.await(10, TimeUnit.SECONDS));
            Notification notification = awaitPostedAlert(notifications, id);
            assertEquals(announced, notification.extras.getString(Notification.EXTRA_TITLE));
            onView(withText(saved)).check(matches(isDisplayed()));
            onView(withText(announced)).check(doesNotExist());
            capture("foreground-alert-saved-doubles");

            // act
            release.countDown();

            // assert
            awaitDisplayed(withText(announced));
            onView(withId(R.id.search)).check(matches(withText("Bakı Qoşa")));
            onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(0)
                    .check(matches(hasDescendant(withText(announced))));
            capture("foreground-alert-announced-doubles");
            onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(1)
                    .check(matches(hasDescendant(withText(saved))));
            return notification;
        } finally {
            release.countDown();
        }
    }

    private String doublesCatalogueCard(long id, String name, String date) {
        return """
                {"id":%d,"name":"%s","format":"doubles","start":"%s","end":"%s"}
                """.formatted(id, name, date, date);
    }

    private String catalogue(String... cards) {
        return "{\"version\":1,\"tournaments\":[" + String.join(",", cards) + "]}";
    }

    private void openAlertsSetting() {
        onView(withId(R.id.open_menu)).perform(click());
        onView(withId(R.id.tournament_alerts)).perform(scrollTo(), click());
    }

    private void tapPermissionButton(UiAutomation system, String id) throws Exception {
        tapSystemNode(system, "notification permission button " + id,
                root -> root.findAccessibilityNodeInfosByViewId(root.getPackageName() + ":id/" + id));
    }

    private TaskCompletionSource<Void> awaitTopicUpdate(BlockingQueue<TaskCompletionSource<Void>> updates,
                                                       String operation) throws InterruptedException {
        var update = updates.poll(15, TimeUnit.SECONDS);
        if (update == null) throw new IllegalStateException("No Firebase topic " + operation + " to complete");
        return update;
    }

    private String publishedRow(int match, String date, String left, String right, String score, String tournament,
                                String stage) {
        return """
                <div><div class='divs-header'>%s</div>
                <div><a href='/matches/%d'><div class='match-box'>
                <div class='col-3'><div>%s</div></div><div class='col-2'><div class='center'>%s</div></div>
                <div class='col-3'><div>%s</div></div><div class='col-4'>%s</div><div class='match-box-stage'>%s</div>
                </div></a></div></div>
                """.formatted(date, match, left, score, right, tournament, stage);
    }

    private String nextPage(String path) {
        return "<ul class='pagination'><li><a href='" + path + "'>2</a></li></ul>";
    }

    private void givenResultsWebsite(MockWebServer server, FixtureTestRunner.FixtureApplication application,
                                   Map<String, String> pages, List<String> requests) throws Exception {
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String page = pages.get(request.getPath());
                if (page == null) return new MockResponse().setResponseCode(404);
                requests.add(request.getPath());
                return new MockResponse().setBody(page);
            }
        });
        application.hostWebsiteFixtures(server);
    }

    private void deliverAlert(long id, String name, long publishedAt) {
        var application = (RankingsApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        application.tournamentAlerts().receive(Map.of("eventId", Long.toString(id), "name", name,
                "publishedAt", Long.toString(publishedAt)));
    }

    private Notification awaitPostedAlert(NotificationManager manager, long id) {
        String tag = Long.toString(id);
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (SystemClock.uptimeMillis() < deadline) {
            for (StatusBarNotification entry : manager.getActiveNotifications()) {
                if (tag.equals(entry.getTag())) return entry.getNotification();
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Android did not post the notification for event " + id);
    }

    private void openPostedAlert(Context context, UiAutomation system, Notification notification) throws Exception {
        // The Android Test Device image uses a placeholder System UI without a notification shade.
        // Invoke the posted notification's pending intent with the system's background-start privilege.
        ActivityOptions options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS);
        system.adoptShellPermissionIdentity("android.permission.START_ACTIVITIES_FROM_BACKGROUND");
        try {
            notification.contentIntent.send(context, 0, null, null, null, null, options.toBundle());
        } finally {
            system.dropShellPermissionIdentity();
        }
    }

    private void tapSystemNode(UiAutomation system, String description,
                               Function<AccessibilityNodeInfo, List<AccessibilityNodeInfo>> find) throws Exception {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        List<CharSequence> packages = new ArrayList<>();
        while (SystemClock.uptimeMillis() < deadline) {
            packages.clear();
            for (var window : system.getWindows()) {
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) continue;
                packages.add(root.getPackageName());
                for (AccessibilityNodeInfo node : find.apply(root)) {
                    if (!node.isVisibleToUser()) continue;
                    Rect bounds = new Rect();
                    node.getBoundsInScreen(bounds);
                    try (var output = new ParcelFileDescriptor.AutoCloseInputStream(
                            system.executeShellCommand("input tap " + bounds.centerX() + " " + bounds.centerY()))) {
                        output.readAllBytes();
                    }
                    return;
                }
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Android did not show " + description + "; visible windows: " + packages);
    }

    private void awaitDisplayed(Matcher<View> matcher) {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException | androidx.test.espresso.NoActivityResumedException missing) {
                if (SystemClock.uptimeMillis() >= deadline) throw missing;
                SystemClock.sleep(100);
            }
        }
    }

    @Test public void menuAndCategoryDotsClearIndependentlyWhenTheirListsOpen() throws Exception {
        // arrange
        givenNewTournaments();
        Matcher<View> singlesDot = allOf(withId(R.id.new_tournaments_dot),
                hasSibling(withId(R.id.destination_singles_tournaments)));
        Matcher<View> doublesDot = allOf(withId(R.id.new_tournaments_dot),
                hasSibling(withId(R.id.destination_doubles_tournaments)));

        // act
        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            // assert
            onView(withId(R.id.menu_new_tournaments_dot)).check(matches(isDisplayed()));
            capture("tournament-menu-dot");

            // act
            onView(withId(R.id.open_menu)).perform(click());

            // assert
            onView(singlesDot).check(matches(isDisplayed()));

            // act
            onView(withId(R.id.destination_doubles_tournaments)).perform(scrollTo());

            // assert
            onView(doublesDot).check(matches(isDisplayed()));
            capture("tournament-category-dots");

            // act
            onView(withId(R.id.destination_singles_tournaments)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.tournament_cards)).check(matches(isDisplayed()));
            onView(withId(R.id.menu_new_tournaments_dot)).check(matches(isDisplayed()));

            // act
            pressBack();
            scenario.recreate();
            onView(withId(R.id.open_menu)).perform(click());

            // assert
            onView(singlesDot).check(matches(not(isDisplayed())));

            // act
            onView(withId(R.id.destination_doubles_tournaments)).perform(scrollTo());

            // assert
            onView(doublesDot).check(matches(isDisplayed()));
            capture("tournament-doubles-dot");

            // act
            onView(withId(R.id.destination_doubles_tournaments)).perform(scrollTo(), click());

            // assert
            onView(withId(R.id.tournament_cards)).check(matches(isDisplayed()));
            onView(withId(R.id.menu_new_tournaments_dot)).check(matches(not(isDisplayed())));

            // act
            pressBack();
        }
    }

    @Test public void singlesMenuSearchOpensTheTournamentWithItsFinalAndGroupsFromBothPages() throws Exception {
        // arrange
        var application = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        long singlesId = application.clock().millis();
        givenSavedSinglesMatch(application, singlesId);
        givenSavedTournaments(singlesId, 905);
        String firstPage = "/matches/results/event/" + singlesId;
        String laterPage = firstPage + "?page=2";
        String finalCard = "16 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · " + EVENT + " · Tək · Turnir · Final";
        String groupA = "14 Nov. 2026 · Nigar Həsənova — Kamal Əliyev · 3-2 · " + EVENT + " · Tək · Turnir · Qrup oyunu";
        String groupB = "15 Nov. 2026 · Aysel Məmmədova — Tural Vəliyev · 3-2 · " + EVENT + " · Tək · Turnir · Qrup oyunu";
        String unassigned = "15 Nov. 2026 · Kənan Hüseynov — Leyla Qasımova · 3-2 · " + EVENT + " · Tək · Turnir · Qrup oyunu";
        Map<String, String> pages = Map.of(
                firstPage, "<div id='center'><div class='matches-box'>"
                        + publishedRow(503, "16 Nov. 2026", FIRST, SECOND, "3-2", EVENT, "1/2")
                        + publishedGroupRow(504, "14 Nov. 2026", "Nigar Həsənova", "Kamal Əliyev")
                        + publishedGroupRow(505, "15 Nov. 2026", "Aysel Məmmədova", "Tural Vəliyev")
                        + "</div></div>" + nextPage(laterPage),
                laterPage, "<div id='center'><div class='matches-box'>"
                        + publishedRow(502, "16 Nov. 2026", "İlqar Həsənov", "Şəms Quliyeva", "3-1", EVENT, "Final")
                        + publishedGroupRow(506, "14 Nov. 2026", "Kamal Əliyev", "Məryəm İmanova")
                        + publishedGroupRow(507, "14 Nov. 2026", "Məryəm İmanova", "Nigar Həsənova")
                        + publishedGroupRow(508, "15 Nov. 2026", "Tural Vəliyev", "Həsən Səfərov")
                        + publishedGroupRow(509, "15 Nov. 2026", "Həsən Səfərov", "Aysel Məmmədova")
                        + publishedGroupRow(510, "15 Nov. 2026", "Kənan Hüseynov", "Leyla Qasımova") + "</div></div>");
        List<String> resultRequests = new CopyOnWriteArrayList<>();

        try (MockWebServer website = new MockWebServer()) {
            givenResultsWebsite(website, application, pages, resultRequests);
            try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
                // act
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.destination_singles_tournaments)).perform(click());
                onView(withId(R.id.search)).perform(replaceText("baki"), closeSoftKeyboard());

                // assert
                onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(0)
                        .check(matches(hasDescendant(withText(EVENT))));
                assertTournamentFacts("14–16 noyabr 2026", "24 oyunçu");

                // act
                framePodium();

                // assert
                assertPodiumLayout();
                onView(withContentDescription(R.string.medal_gold))
                        .check((base, missing) -> assertStep(base, missing, "1", FIRST));
                capture("singles-tournaments");

                // act
                onView(withContentDescription(R.string.medal_gold)).perform(click());

                // assert
                awaitDisplayed(withContentDescription(finalCard));
                onView(withId(R.id.search)).check(matches(withText("")));
                onView(withText(R.string.stage_final)).check(matches(isDisplayed()));
                onView(withText(R.string.load_more)).check(doesNotExist());
                assertEquals(List.of(firstPage, laterPage), resultRequests);
                capture("tournament-results");

                // act
                onView(withId(R.id.search)).perform(replaceText("quliyeva"), closeSoftKeyboard());

                // assert
                onView(withContentDescription(finalCard)).check(matches(isDisplayed()));
                onView(withText(R.string.tournament_group_stage)).check(doesNotExist());

                // act
                onView(allOf(withText("İlqar Həsənov"), isDescendantOfA(withContentDescription(finalCard))))
                        .perform(scrollTo(), click());

                // assert
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("1")));

                // act
                pressBack();

                // assert
                onView(withId(R.id.search)).check(matches(withText("quliyeva")));
                onView(withContentDescription(finalCard)).check(matches(isDisplayed()));
                onView(withContentDescription(groupA)).check(doesNotExist());
                capture("tournament-search-return");

                // act
                onView(withId(R.id.search)).perform(replaceText(""), closeSoftKeyboard());
                onView(allOf(withText("Kamal Əliyev"), isDescendantOfA(withContentDescription(groupA))))
                        .perform(scrollTo());

                // assert
                onView(withText(R.string.tournament_group_stage)).check(this::assertHeading);
                onView(withText("A qrupu")).check((view, missing) -> assertGroupSelection(view, missing, true));
                onView(withText("B qrupu")).check((view, missing) -> assertGroupSelection(view, missing, false));
                onView(withContentDescription(groupA)).check(matches(isDisplayed()));
                onView(withContentDescription(groupB)).check(doesNotExist());
                capture("singles-group-a");

                // act
                onView(withText("B qrupu")).perform(scrollTo(), click());
                onView(allOf(withText("Tural Vəliyev"), isDescendantOfA(withContentDescription(groupB))))
                        .perform(scrollTo());

                // assert
                onView(withText("A qrupu")).check((view, missing) -> assertGroupSelection(view, missing, false));
                onView(withText("B qrupu")).check((view, missing) -> assertGroupSelection(view, missing, true));
                onView(withContentDescription(groupA)).check(doesNotExist());
                onView(withContentDescription(groupB)).check(matches(isDisplayed()));
                capture("singles-group-b");

                // act
                onView(withText(R.string.stage_group)).perform(scrollTo(), click());
                onView(allOf(withText("Leyla Qasımova"), isDescendantOfA(withContentDescription(unassigned))))
                        .perform(scrollTo());

                // assert
                onView(withText(R.string.stage_group)).check((view, missing) -> assertGroupSelection(view, missing, true));
                onView(withContentDescription(groupB)).check(doesNotExist());
                onView(withContentDescription(unassigned)).check(matches(isDisplayed()));

                // act
                pressBack();

                // assert
                onView(withId(R.id.search)).check(matches(withText("baki")));

                // act
                pressBack();

                // assert
                onView(withId(R.id.players_mode)).check(matches(isChecked()));
            }
        } finally {
            application.fixtureClient = null;
        }
    }

    private String publishedGroupRow(int match, String date, String left, String right) {
        return publishedRow(match, date, left, right, "3-2", EVENT, "Play-in");
    }

    private void assertGroupSelection(View view, NoMatchingViewException missing, boolean selected) {
        if (missing != null) throw missing;
        AccessibilityNodeInfo option = view.createAccessibilityNodeInfo();
        if (!option.isCheckable()) throw new AssertionError("The group option should expose checked state");
        assertEquals(selected, option.isChecked());
    }

    private void assertHeading(View view, NoMatchingViewException missing) {
        if (missing != null) throw missing;
        assertTrue("The label should be an accessibility heading",
                AccessibilityNodeInfoCompat.wrap(view.createAccessibilityNodeInfo()).isHeading());
    }

    @Test public void doublesMenuSearchOpensSavedGroupResultsAndMatchDetails() throws Exception {
        // arrange
        givenSavedTournaments();
        givenSavedDoublesTournamentResults();
        String groupA = "16 Nov. 2026 · Əli Məmmədov / İlqar Həsənov — Şəms Quliyeva / Işıl Əliyeva · 2-3 · "
                + DOUBLES_EVENT + " · Qoşalar · Turnir · Qrup oyunu";
        String groupB = "18 Nov. 2026 · İlqar Həsənov / Qəmbər Məmmədov — Aysel Məmmədova / Tural Vəliyev · 3-1 · "
                + DOUBLES_EVENT + " · Qoşalar · Turnir · Qrup oyunu";
        String unassigned = "19 Nov. 2026 · Şəms Quliyeva / Işıl Əliyeva — Həsən Səfərov / Cavid Hüseynov · 3-0 · "
                + DOUBLES_EVENT + " · Qoşalar · Turnir · Qrup oyunu";

        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            onView(withId(R.id.open_menu)).perform(click());
            onView(withId(R.id.destination_doubles_tournaments)).perform(scrollTo(), click());

            // assert
            onView(withText(R.string.doubles_tournaments)).check(matches(isDisplayed()));
            onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(0)
                    .check(matches(hasDescendant(withText(DOUBLES_EVENT))));
            onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(1)
                    .check(matches(allOf(hasDescendant(withText(OLDER_DOUBLES_EVENT)), hasDescendant(withText("— qoşa")))));

            // act
            onView(withId(R.id.search)).perform(replaceText("baki qosa"), closeSoftKeyboard());

            // assert
            onView(withText(EVENT)).check(doesNotExist());
            onView(withText(OLDER_DOUBLES_EVENT)).check(doesNotExist());
            assertTournamentFacts("15–18 noyabr 2026", "8 qoşa");

            // act
            framePodium();

            // assert
            assertPodiumLayout();
            onView(withContentDescription(R.string.medal_gold))
                    .check((base, missing) -> assertStep(base, missing, "1", FIRST, SECOND));
            awaitDoublesPortraits();
            capture("doubles-tournaments");

            // act
            onView(withContentDescription(R.string.medal_gold)).perform(click());
            onView(withText(R.string.stage_final)).perform(scrollTo());

            // assert
            onView(withId(R.id.search)).check(matches(withText("")));
            onView(withText(R.string.stage_final)).check(matches(isDisplayed()));
            onView(withContentDescription(DOUBLES_CARD)).check(matches(isDisplayed()));
            capture("doubles-tournament-results");

            // act
            onView(allOf(withText("Şəms Quliyeva\nIşıl Əliyeva"), isDescendantOfA(withContentDescription(groupA))))
                    .perform(scrollTo());

            // assert
            onView(withText("A qrupu")).check((view, missing) -> assertGroupSelection(view, missing, true));
            onView(withText("B qrupu")).check((view, missing) -> assertGroupSelection(view, missing, false));
            assertVisibleDoublesGroup(groupA, groupB, unassigned);
            onView(withContentDescription(groupA)).check(matches(allOf(
                    hasDescendant(withText("Əli Məmmədov\nİlqar Həsənov")),
                    hasDescendant(withText("Şəms Quliyeva\nIşıl Əliyeva")))));
            capture("doubles-group-a");

            // act
            onView(withText("B qrupu")).perform(scrollTo(), click());
            onView(allOf(withText("Aysel Məmmədova\nTural Vəliyev"), isDescendantOfA(withContentDescription(groupB))))
                    .perform(scrollTo());

            // assert
            onView(withText("A qrupu")).check((view, missing) -> assertGroupSelection(view, missing, false));
            onView(withText("B qrupu")).check((view, missing) -> assertGroupSelection(view, missing, true));
            assertVisibleDoublesGroup(groupB, groupA, unassigned);
            capture("doubles-group-b");

            // act
            onView(withId(R.id.search)).perform(replaceText("ishil eli"), closeSoftKeyboard());

            // assert
            onView(withText(R.string.offline_saved)).check(matches(isDisplayed()));
            onView(withContentDescription(DOUBLES_CARD)).check(matches(isDisplayed()));
            onView(withContentDescription(groupA)).check(matches(hasDescendant(withText("Şəms Quliyeva\nIşıl Əliyeva"))));
            onView(withContentDescription(groupB)).check(doesNotExist());

            // act
            onView(withId(R.id.search)).perform(replaceText("ilqar hesenov"), closeSoftKeyboard());

            // assert
            onView(withText(R.string.stage_final)).check(matches(isDisplayed()));
            onView(withContentDescription(DOUBLES_CARD)).check(matches(isDisplayed()));
            onView(withText("A qrupu")).check(this::assertHeading);
            onView(withText("B qrupu")).check(this::assertHeading);
            onView(withText(R.string.stage_group)).check(doesNotExist());
            onView(withContentDescription(unassigned)).check(doesNotExist());

            // act
            onView(allOf(withText("Şəms Quliyeva\nIşıl Əliyeva"), isDescendantOfA(withContentDescription(groupA))))
                    .perform(scrollTo());

            // assert
            onView(withContentDescription(groupA)).check(matches(isDisplayed()));

            // act
            onView(allOf(withText("Aysel Məmmədova\nTural Vəliyev"), isDescendantOfA(withContentDescription(groupB))))
                    .perform(scrollTo());

            // assert
            onView(withContentDescription(groupB)).check(matches(isDisplayed()));
            capture("doubles-offline-player-search");

            // act
            onView(withId(R.id.search)).perform(replaceText(""), closeSoftKeyboard());

            // assert
            onView(withText("B qrupu")).check(matches(isChecked()));
            onView(withContentDescription(groupA)).check(doesNotExist());

            // act
            onView(withText(R.string.stage_group)).perform(scrollTo(), click());
            onView(allOf(withText("Həsən Səfərov\nCavid Hüseynov"), isDescendantOfA(withContentDescription(unassigned))))
                    .perform(scrollTo());

            // assert
            onView(withText(R.string.stage_group)).check((view, missing) -> assertGroupSelection(view, missing, true));
            assertVisibleDoublesGroup(unassigned, groupA, groupB);
            capture("doubles-group-unassigned");

            // act
            onView(withText("A qrupu")).perform(scrollTo(), click());
            onView(allOf(withText("Əli Məmmədov\nİlqar Həsənov"), isDescendantOfA(withContentDescription(groupA))))
                    .perform(scrollTo(), click());

            // assert
            onView(withId(R.id.match_score_left)).check(matches(withText("2")));
            onView(withId(R.id.match_score_right)).check(matches(withText("3")));

            // act
            pressBack();
            pressBack();
            onView(withId(R.id.search)).perform(replaceText("gence"), closeSoftKeyboard());

            // assert
            onView(withText("— qoşa")).check(matches(isDisplayed()));
            onView(withContentDescription(R.string.medal_gold)).check(doesNotExist());

            // act
            onView(withText(OLDER_DOUBLES_EVENT)).perform(click());

            // assert
            onView(withContentDescription("12 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — "
                    + "Şəms Quliyeva / Işıl Əliyeva · 3-1 · Gəncə Qoşa Kuboku · Qoşalar · Turnir"))
                    .check(matches(isDisplayed()));

            // act
            pressBack();

            // assert
            onView(withId(R.id.search)).check(matches(withText("gence")));

            // act
            pressBack();

            // assert
            onView(withId(R.id.players_mode)).check(matches(isChecked()));
        }
    }

    private void assertVisibleDoublesGroup(String selected, String firstHidden, String secondHidden) {
        onView(withContentDescription(selected)).check(matches(isDisplayed()));
        onView(withContentDescription(firstHidden)).check(doesNotExist());
        onView(withContentDescription(secondHidden)).check(doesNotExist());
    }

    @Test public void tournamentResultsAndDuelsLayOutStageAndLongNames() throws Exception {
        // arrange
        givenSavedResults();
        givenSavedTournaments();
        givenSavedDuelFeed(new MatchSummary(501, asList("İlqar Həsənov", FIRST), asList("Şəms Quliyeva", SECOND),
                "15 Nov. 2026", "1-3", 0, "Duello", true));

        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            onView(withId(R.id.open_menu)).perform(click());
            onView(withId(R.id.destination_singles_tournaments)).perform(scrollTo(), click());
            onView(withText(EVENT)).perform(click());
            onView(withText(R.string.stage_third_place)).perform(scrollTo());

            // assert
            onView(withText(R.string.stage_third_place)).check((view, missing) -> {
                matches(isDisplayed()).check(view, missing);
                if (!AccessibilityNodeInfoCompat.wrap(view.createAccessibilityNodeInfo()).isHeading()) {
                    throw new AssertionError("The tournament stage should be an accessibility heading");
                }
            });
            onView(withContentDescription(CARD)).check(matches(hasDescendant(withText("3"))));
            onView(withContentDescription(CARD)).check(matches(hasDescendant(withText("İlqar Həsənov"))));
            onView(withContentDescription(CARD)).check(matches(hasDescendant(withText("Tək · Turnir"))));
            onView(withContentDescription(CARD)).check(matches(hasDescendant(allOf(withText("16 Nov. 2026"), isDisplayed()))));
            onView(withId(R.id.match_stage_badge)).check(doesNotExist());
            onView(withContentDescription(CARD)).check((view, missing) -> {
                if (missing != null) throw missing;
                AccessibilityNodeInfo card = view.createAccessibilityNodeInfo();
                assertEquals(CARD, card.getContentDescription().toString());
                if (!card.isFocusable() || !card.isClickable() || !"android.widget.Button".contentEquals(card.getClassName())) {
                    throw new AssertionError("The match card should be announced as one actionable button");
                }
            });
            capture("results");

            // act
            pressBack();
            pressBack();
            onView(withId(R.id.open_menu)).perform(click());
            onView(withId(R.id.destination_duels)).perform(scrollTo(), click());
            onView(withText("İlqar Həsənov\n" + FIRST)).perform(scrollTo());

            // assert
            onView(withText("İlqar Həsənov\n" + FIRST)).check(matches(isDisplayed()));
            capture("long-names");

            // act
            onView(withText("Şəms Quliyeva\n" + SECOND)).perform(scrollTo());

            // assert
            onView(withText("Şəms Quliyeva\n" + SECOND)).check(matches(isDisplayed()));
            capture("long-names-second-side");
        }
    }

    @Test public void menuShowsTheEmptyDuelFeed() throws Exception {
        // arrange
        givenSavedDuelFeed();

        try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
            // act
            onView(withId(R.id.open_menu)).perform(click());
            onView(withId(R.id.destination_duels)).perform(scrollTo(), click());

            // assert
            onView(withText(R.string.no_duels)).check(matches(isDisplayed()));
            capture("empty");
        }
    }

    @Test public void menuOpensDuelsAndBackReturnsThroughItsMatchToRankings() throws Exception {
        // arrange
        var application = (FixtureTestRunner.FixtureApplication) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        long matchId = application.clock().millis();
        String matchPath = "/matches/" + matchId;
        new RankingsStore(application).write(new RankingSnapshot(
                List.of(new RankingSnapshot.Player(12, "İlqar Həsənov", 800)), matchId));
        application.deleteFile("saved-results-duels-0");
        Map<String, String> pages = Map.of(
                "/matches/duellos", page(day("2026-11-16", "16 Nov. 2026", PublishedResultsFixtures.SINGLES_DUEL)
                        + day("2026-11-15", "15 Nov. 2026",
                        PublishedResultsFixtures.DOUBLES_DUEL.replace("/matches/501", matchPath)), ""),
                matchPath, PublishedResultsFixtures.DOUBLES_DETAIL);

        try (MockWebServer website = new MockWebServer()) {
            givenResultsWebsite(website, application, pages, new CopyOnWriteArrayList<>());
            try (ActivityScenario<RankingsActivity> scenario = ActivityScenario.launch(RankingsActivity.class)) {
                // act
                onView(withId(R.id.open_menu)).perform(click());
                onView(withId(R.id.destination_duels)).perform(scrollTo(), click());

                // assert
                onView(withText(R.string.duel_results)).check(matches(isDisplayed()));
                awaitDisplayed(withText("Tək · Duel"));
                capture("duels");

                // act
                onView(withId(R.id.open_menu)).perform(click());

                // assert
                onView(withId(R.id.destination_duels)).check(matches(isChecked()));

                // act
                pressBack();
                onView(withText("İlqar Həsənov\nƏli Məmmədov")).perform(scrollTo(), click());

                // assert
                awaitDisplayed(withText(R.string.refresh_success));

                // act
                onView(withText("Işıl Əliyeva")).perform(scrollTo());

                // assert
                onView(withId(R.id.match_score_left)).check(matches(withText("3")));
                onView(withId(R.id.match_score_right)).check(matches(withText("2")));
                onView(withText("Işıl Əliyeva")).check(matches(isDisplayed()));
                capture("duel-match");

                // act
                pressBack();

                // assert
                onView(withContentDescription(DOUBLES_DUEL)).check(matches(hasDescendant(withText("Qoşalar · Duel"))));

                // act
                pressBack();

                // assert
                onView(withId(R.id.open_menu)).check(matches(isDisplayed()));
                onView(withId(R.id.players_mode)).check(matches(isChecked()));
            }
        } finally {
            application.fixtureClient = null;
        }
    }

    private void givenSavedDuelFeed(MatchSummary... matches) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        new RankingsStore(context).write(new RankingSnapshot(asList(new RankingSnapshot.Player(12, "İlqar Həsənov", 800)), now));
        ResultsFeed duels = new ResultsFeed(asList(matches), new EventCatalog(asList()), asList(), asList(), null);
        new SavedDataStore<>(context, "results-duels-0", ResultsFeed.class).write(new SavedData<>(duels, now));
    }

    private void givenSavedTournaments() throws Exception {
        givenSavedTournaments(901, 905);
    }

    private void givenSavedTournaments(long singlesId, long doublesId) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        new RankingsStore(context).write(new RankingSnapshot(
                asList(new RankingSnapshot.Player(12, "İlqar Həsənov", 800)), now));
        TournamentCatalogue catalogue = TournamentCatalogue.parse("""
                {"version":1,"tournaments":[
                  {"id":%3$d,"name":"Bakı həvəskarlar kuboku 2026","format":"singles",
                   "start":"2026-11-14","end":"2026-11-16","players":24,"prize":"0 AZN",
                   "podium":{
                     "gold":[{"id":10001,"name":"%1$s"}],
                     "silver":[{"id":74,"name":"Məryəm İmanova","photo":"/uploads/maryam.png"}],
                     "bronze":[{"id":13,"name":"İlqar Həsənov","photo":"/uploads/players-13.png"}]}},
                  {"id":902,"name":"Gəncə Şəxsi Kuboku","format":"singles","start":"2026-11-12","end":"2026-11-12"},
                  {"id":907,"name":"Gəncə Qoşa Kuboku","format":"doubles","start":"2026-11-12","end":"2026-11-12"},
                  {"id":%4$d,"name":"Bakı Qoşa Kuboku 2026","format":"doubles",
                   "start":"2026-11-15","end":"2026-11-18","pairs":8,"prize":"0 AZN",
                   "podium":{
                     "gold":[{"id":10001,"name":"%1$s"},{"id":10002,"name":"%2$s"}],
                     "silver":[{"id":7,"name":"Əlixan Əlizadə","photo":"/uploads/players-7.png"},
                               {"id":70,"name":"Xəyal Həşimli","photo":"/uploads/players-70.png"}],
                     "bronze":[{"id":74,"name":"Məryəm İmanova","photo":"/uploads/maryam.png"},
                               {"id":13,"name":"İlqar Həsənov","photo":"/uploads/players-13.png"}]}}
                ]}
                """.formatted(FIRST, SECOND, singlesId, doublesId));
        new SavedDataStore<>(context, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class)
                .write(new SavedData<>(catalogue, now));
        File portraits = new File(context.getFilesDir(), "player-portraits");
        if (!portraits.isDirectory() && !portraits.mkdirs()) throw new IllegalStateException("Cannot prepare portraits");
        givenPortrait(portraits, 7, "elixan.png");
        givenPortrait(portraits, 70, "xeyal.png");
        givenPortrait(portraits, 74, "maryam.png");
        givenPortrait(portraits, 13, "ilqar.png");
    }

    private void givenNewTournaments() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        new RankingsStore(context).write(new RankingSnapshot(
                asList(new RankingSnapshot.Player(12, "İlqar Həsənov", 800)), now));
        if (!context.getSharedPreferences("tournament-acknowledgements", Context.MODE_PRIVATE).edit().clear().commit())
            throw new IllegalStateException("Cannot reset tournament acknowledgement");
        TournamentCatalogue baseline = TournamentCatalogue.parse("""
                {"version":1,"firstListed":{"901":100},"tournaments":[]}
                """).withDeviceHistory(null);
        TournamentCatalogue updated = TournamentCatalogue.parse("""
                {"version":1,"firstListed":{"901":100,"902":200,"905":200},"tournaments":[
                  {"id":902,"name":"Gəncə Şəxsi Kuboku","format":"singles","start":"2026-11-17","end":"2026-11-17"},
                  {"id":905,"name":"Bakı Qoşa Kuboku 2026","format":"doubles","start":"2026-11-18","end":"2026-11-18"}
                ]}
                """).withDeviceHistory(baseline);
        new SavedDataStore<>(context, TournamentCatalogue.STORE_KEY, TournamentCatalogue.class)
                .write(new SavedData<>(updated, now));
    }

    private void givenPortrait(File directory, long playerId, String asset) throws Exception {
        Context tests = InstrumentationRegistry.getInstrumentation().getContext();
        try (var input = tests.getAssets().open("portraits/" + asset);
             var output = new FileOutputStream(new File(directory, playerId + ".png"))) {
            input.transferTo(output);
        }
    }

    private void givenSavedDoublesTournamentResults() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        EventCatalog catalog = new EventCatalog(asList(new EventCatalog.Event(905, DOUBLES_EVENT)));
        var ilqarAndAli = List.of("İlqar Həsənov", "Əli Məmmədov");
        var aliAndIlqar = List.of("Əli Məmmədov", "İlqar Həsənov");
        var shamsAndIshil = List.of("Şəms Quliyeva", "Işıl Əliyeva");
        var elchinAndErhan = List.of("Elçin Mustafayev", "Erhan Əliyev");
        var ilqarAndGambar = List.of("İlqar Həsənov", "Qəmbər Məmmədov");
        var ayselAndTural = List.of("Aysel Məmmədova", "Tural Vəliyev");
        var hasanAndJavid = List.of("Həsən Səfərov", "Cavid Hüseynov");
        MatchSummary match = new MatchSummary(501, ilqarAndAli, shamsAndIshil, "15 Nov. 2026", "3-2", 905, DOUBLES_EVENT,
                false, false, TournamentStage.FINAL);
        ResultsFeed results = new ResultsFeed(List.of(
                savedDoublesGroupMatch(517, "19 Nov. 2026", shamsAndIshil, hasanAndJavid, "3-0"),
                savedDoublesGroupMatch(512, "18 Nov. 2026", ilqarAndGambar, ayselAndTural, "3-1"),
                savedDoublesGroupMatch(515, "18 Nov. 2026", ilqarAndGambar, hasanAndJavid, "1-3"),
                savedDoublesGroupMatch(516, "17 Nov. 2026", hasanAndJavid, ayselAndTural, "3-2"),
                savedDoublesGroupMatch(511, "16 Nov. 2026", aliAndIlqar, shamsAndIshil, "2-3"),
                savedDoublesGroupMatch(513, "16 Nov. 2026", shamsAndIshil, elchinAndErhan, "3-0"),
                match,
                savedDoublesGroupMatch(514, "15 Nov. 2026", elchinAndErhan, ilqarAndAli, "2-3")),
                catalog, List.of(), List.of(), null, List.of(511L, 512L, 513L, 514L, 515L, 516L, 517L));
        new SavedDataStore<>(context, "tournament-results-905", ResultsFeed.class).write(new SavedData<>(results, now));
        EventCatalog olderCatalogue = new EventCatalog(asList(new EventCatalog.Event(907, OLDER_DOUBLES_EVENT)));
        MatchSummary olderMatch = new MatchSummary(507, asList("İlqar Həsənov", "Əli Məmmədov"),
                asList("Şəms Quliyeva", "Işıl Əliyeva"), "12 Nov. 2026", "3-1", 907, OLDER_DOUBLES_EVENT, false);
        ResultsFeed olderResults = new ResultsFeed(asList(olderMatch), olderCatalogue, asList(), asList(), null);
        new SavedDataStore<>(context, "results-events-907", ResultsFeed.class).write(new SavedData<>(olderResults, now));
        MatchDetails details = new MatchDetails(511,
                asList(new MatchDetails.PlayerLink(13, "Əli Məmmədov"), new MatchDetails.PlayerLink(12, "İlqar Həsənov")),
                asList(new MatchDetails.PlayerLink(11, "Şəms Quliyeva"), new MatchDetails.PlayerLink(14, "Işıl Əliyeva")),
                "16 Nov. 2026", "18:00", "2-3", DOUBLES_EVENT);
        new SavedDataStore<>(context, "match-511", MatchDetails.class).write(new SavedData<>(details, now));
    }

    private MatchSummary savedDoublesGroupMatch(long id, String date, List<String> left, List<String> right, String score) {
        return new MatchSummary(id, left, right, date, score, 905, DOUBLES_EVENT, false, false, TournamentStage.GROUP);
    }

    private void givenSavedResults() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        EventCatalog catalog = new EventCatalog(asList(new EventCatalog.Event(901, EVENT)));
        MatchSummary singles = new MatchSummary(502, asList("İlqar Həsənov"), asList("Şəms Quliyeva"),
                "16 Nov. 2026", "3-1", 901, EVENT, false, false, TournamentStage.THIRD_PLACE);
        MatchSummary group = new MatchSummary(503, asList(FIRST), asList(SECOND),
                "17 Nov. 2026", "3-2", 901, EVENT, false, false, TournamentStage.GROUP);
        ResultsFeed events = new ResultsFeed(asList(group, singles), catalog, asList(), asList(), null);
        new SavedDataStore<>(context, "results-events-901", ResultsFeed.class).write(new SavedData<>(events, now));
        givenSavedSinglesMatch(context, now);
    }

    private void givenSavedSinglesMatch(Context context, long now) throws Exception {
        MatchDetails details = new MatchDetails(502, asList(new MatchDetails.PlayerLink(12, "İlqar Həsənov")),
                asList(new MatchDetails.PlayerLink(11, "Şəms Quliyeva")), "16 Nov. 2026", "", "3-1", EVENT);
        new SavedDataStore<>(context, "match-502", MatchDetails.class).write(new SavedData<>(details, now));
    }

    private void assertTournamentFacts(String date, String entrants) {
        onData(anything()).inAdapterView(withId(R.id.tournament_cards)).atPosition(0)
                .check((card, missing) -> {
                    matches(allOf(hasDescendant(allOf(withText(date), isDisplayed())),
                            hasDescendant(allOf(withText(entrants), isDisplayed())),
                            hasDescendant(allOf(withText("0 AZN"), isDisplayed())))).check(card, missing);
                    int dateTop = factTop(card, date);
                    int prizeTop = factTop(card, "0 AZN");
                    Configuration config = card.getResources().getConfiguration();
                    if (config.screenWidthDp <= 320 && config.fontScale >= 1.5f && prizeTop <= dateTop) {
                        throw new AssertionError("Expected the prize to wrap below the date on a narrow screen with larger text");
                    }
                    if (config.screenWidthDp >= 400 && config.fontScale <= 1f && prizeTop != dateTop) {
                        throw new AssertionError("Expected the prize on the same row as the date at standard text size");
                    }
                });
    }

    private int factTop(View card, String text) {
        ArrayList<View> facts = new ArrayList<>();
        card.findViewsWithText(facts, text, View.FIND_VIEWS_WITH_TEXT);
        int[] location = new int[2];
        facts.get(0).getLocationOnScreen(location);
        return location[1];
    }

    private void framePodium() {
        onView(allOf(withId(R.id.tournament_podium), hasDescendant(withContentDescription(R.string.medal_gold))))
                .perform(new ViewAction() {
                    @Override public Matcher<View> getConstraints() { return isAssignableFrom(ViewGroup.class); }
                    @Override public String getDescription() { return "bring the podium into view"; }
                    @Override public void perform(UiController ui, View podium) {
                        Rect bounds = new Rect();
                        podium.getDrawingRect(bounds);
                        View list = podium.getRootView().findViewById(R.id.tournament_cards);
                        bounds.top = Math.max(bounds.top, bounds.bottom - list.getHeight());
                        podium.requestRectangleOnScreen(bounds, true);
                        ui.loopMainThreadUntilIdle();
                    }
                });
    }

    private void assertPodiumLayout() {
        onView(allOf(withId(R.id.tournament_podium), hasDescendant(withContentDescription(R.string.medal_gold))))
                .check((view, missing) -> {
                    if (missing != null) throw missing;
                    if ("narrow-large".equals(InstrumentationRegistry.getArguments().getString("capturePrefix"))) {
                        matches(isCompletelyDisplayed()).check(view, null);
                    }
                    View silver = medalBase(view, R.string.medal_silver);
                    View gold = medalBase(view, R.string.medal_gold);
                    View bronze = medalBase(view, R.string.medal_bronze);
                    View silverStep = (View) silver.getParent();
                    View goldStep = (View) gold.getParent();
                    View bronzeStep = (View) bronze.getParent();
                    if (silverStep.getRight() > goldStep.getLeft() || goldStep.getRight() > bronzeStep.getLeft()
                            || gold.getHeight() <= silver.getHeight() || silver.getHeight() <= bronze.getHeight()
                            || goldStep.getBottom() != silverStep.getBottom() || goldStep.getBottom() != bronzeStep.getBottom()) {
                        throw new AssertionError("Expected aligned silver, gold and bronze steps from left to right");
                    }
                });
    }

    private View medalBase(View podium, int medal) {
        ArrayList<View> bases = new ArrayList<>();
        podium.findViewsWithText(bases, podium.getContext().getString(medal), View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        if (bases.size() != 1) throw new AssertionError("Expected one base for " + podium.getContext().getString(medal));
        return bases.get(0);
    }

    private void assertStep(View base, NoMatchingViewException missing, String place, String... names) {
        if (missing != null) throw missing;
        matches(allOf(withText(place), isDisplayed())).check(base, null);
        View step = (View) base.getParent();
        for (String name : names) {
            matches(hasDescendant(withText(name))).check(step, null);
        }
    }

    private void awaitDoublesPortraits() {
        AtomicBoolean portraitsReady = new AtomicBoolean();
        long deadline = SystemClock.elapsedRealtime() + 10_000;
        do {
            onView(withContentDescription(R.string.medal_silver)).check((base, missing) -> {
                if (missing != null) throw missing;
                ViewGroup portraits = (ViewGroup) ((ViewGroup) base.getParent()).getChildAt(0);
                portraitsReady.set(portraits.getChildCount() == 2
                        && ((PlayerPortraitView) portraits.getChildAt(0)).getDrawable() instanceof BitmapDrawable
                        && ((PlayerPortraitView) portraits.getChildAt(1)).getDrawable() instanceof BitmapDrawable);
            });
            if (portraitsReady.get()) break;
            SystemClock.sleep(50);
        } while (SystemClock.elapsedRealtime() < deadline);
        if (!portraitsReady.get()) throw new AssertionError("Expected two available portraits on the silver step");
        onView(withContentDescription(R.string.medal_gold)).check((base, missing) -> {
            if (missing != null) throw missing;
            ViewGroup portraits = (ViewGroup) ((ViewGroup) base.getParent()).getChildAt(0);
            if (portraits.getChildCount() != 2
                    || !(((PlayerPortraitView) portraits.getChildAt(0)).getDrawable() instanceof VectorDrawable)
                    || !(((PlayerPortraitView) portraits.getChildAt(1)).getDrawable() instanceof VectorDrawable)) {
                throw new AssertionError("Expected both unavailable portraits to show silhouettes on the gold step");
            }
        });
    }

    private void capture(String name) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(context.getExternalFilesDir(null), "issue27");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IllegalStateException("Cannot save screenshots");
        String prefix = InstrumentationRegistry.getArguments().getString("capturePrefix", "light");
        File png = new File(directory, prefix + "-" + name + ".png");
        ScreenshotCheckpoint.captureWindow(png);
    }
}
