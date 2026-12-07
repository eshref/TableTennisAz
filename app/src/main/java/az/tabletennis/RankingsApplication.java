package az.tabletennis;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.File;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.Cache;
import okhttp3.HttpUrl;

public class RankingsApplication extends Application {
    private PlayerPhotos photos;
    private Cache leaguePhotoCache;
    private TournamentCatalogueRepository tournamentCatalogues;
    private TournamentAlerts tournamentAlerts;
    private TournamentAlertHistory tournamentAlertHistory;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Activity> startedActivities = new HashSet<>();
    private final ExecutorService tournamentWorker = Executors.newSingleThreadExecutor();

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity activity) {
                if (startedActivities.add(activity) && startedActivities.size() == 1)
                    tournamentCatalogues().refreshOnForeground();
            }

            @Override public void onActivityStopped(Activity activity) { startedActivities.remove(activity); }
            @Override public void onActivityCreated(Activity activity, Bundle state) { }
            @Override public void onActivityResumed(Activity activity) { }
            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
            @Override public void onActivityDestroyed(Activity activity) { startedActivities.remove(activity); }
        });
    }

    TournamentCatalogueRepository tournamentCatalogues() {
        if (tournamentCatalogues == null) tournamentCatalogues = new TournamentCatalogueRepository(this, tournamentWorker);
        return tournamentCatalogues;
    }

    void refreshTournamentCatalogueAfterAlert(TournamentAlertHistory.Delivery delivery) {
        main.post(() -> {
            if (!startedActivities.isEmpty()) tournamentCatalogues().refreshOnAlert(delivery);
        });
    }

    synchronized TournamentAlertHistory tournamentAlertHistory() {
        if (tournamentAlertHistory == null)
            tournamentAlertHistory = new TournamentAlertHistory(
                    getSharedPreferences(TournamentAlertHistory.PREFERENCES, MODE_PRIVATE));
        return tournamentAlertHistory;
    }

    synchronized TournamentAlerts tournamentAlerts() {
        if (tournamentAlerts == null) tournamentAlerts = new TournamentAlerts(this, tournamentAlertTopic());
        return tournamentAlerts;
    }

    protected TournamentAlerts.Topic tournamentAlertTopic() {
        if (FirebaseApp.getApps(this).isEmpty()) return null;
        FirebaseMessaging messaging = FirebaseMessaging.getInstance();
        String topic = getString(R.string.tournament_alert_topic);
        return subscribe -> subscribe ? messaging.subscribeToTopic(topic) : messaging.unsubscribeFromTopic(topic);
    }

    PlayerPhotos photos() {
        if (photos == null) photos = new PlayerPhotos(this, websiteClient());
        return photos;
    }

    WebsiteClient leaguePhotoClient() {
        if (leaguePhotoCache == null)
            leaguePhotoCache = new Cache(new File(getCacheDir(), "league-photos"), 32L * 1024 * 1024);
        return websiteClient().withCache(leaguePhotoCache);
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (photos != null) photos.trimMemory();
    }

    @Override public void onTerminate() {
        if (photos != null) photos.close();
        tournamentWorker.shutdown();
        super.onTerminate();
    }
    // Serialize storage writes, including work spanning Activity recreation.
    final ExecutorService rankingsWorker = Executors.newSingleThreadExecutor();
    // Full-name hydration can take hundreds of requests; keep other screens responsive.
    final ExecutorService doublesWorker = Executors.newSingleThreadExecutor();
    // Main-thread refresh ownership survives Activity recreation; workers report progress here.
    CompletableFuture<SavedData<DoublesRanking>> doublesRefresh;
    android.os.Bundle resultsScrollPositions;
    volatile DoublesRepository.Progress doublesProgress;

    protected android.webkit.WebResourceResponse localLeagueMediaResource(android.net.Uri url) {
        return null;
    }

    protected HttpUrl websiteUrl() {
        return HttpUrl.get("https://tabletennis.az/");
    }

    WebsiteClient websiteClient() { return new WebsiteClient(websiteUrl()); }

    protected HttpUrl tournamentCatalogueUrl() {
        return HttpUrl.get(getString(R.string.tournament_catalogue_url));
    }

    protected WebsiteClient tournamentCatalogueClient(HttpUrl url) { return new WebsiteClient(url); }

    protected WebsiteClient verifiedMatchesClient() {
        return new WebsiteClient(HttpUrl.get("https://eshref.github.io/TableTennisAz/"));
    }

    protected Clock clock() { return Clock.systemUTC(); }

    protected boolean isOnline() {
        android.net.ConnectivityManager connectivity = getSystemService(android.net.ConnectivityManager.class);
        android.net.NetworkCapabilities capabilities = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        return capabilities != null && capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
