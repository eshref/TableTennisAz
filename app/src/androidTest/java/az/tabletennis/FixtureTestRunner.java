package az.tabletennis;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceResponse;
import androidx.test.runner.AndroidJUnitRunner;
import java.io.IOException;
import java.net.InetAddress;
import java.time.Clock;
import java.util.function.Function;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.tls.HandshakeCertificates;
import okhttp3.tls.HeldCertificate;

public final class FixtureTestRunner extends AndroidJUnitRunner {
    @Override public Application newApplication(ClassLoader loader, String appClass, Context context)
            throws ClassNotFoundException, IllegalAccessException, InstantiationException {
        return super.newApplication(loader, FixtureApplication.class.getName(), context);
    }

    public static final class FixtureApplication extends RankingsApplication {
        volatile WebsiteClient fixtureClient;
        volatile Clock fixtureClock;
        volatile TournamentAlerts.Topic fixtureAlertTopic;
        volatile Function<Uri, WebResourceResponse> fixtureLeagueMedia;

        @Override protected WebResourceResponse localLeagueMediaResource(Uri url) {
            var media = fixtureLeagueMedia;
            return media == null ? super.localLeagueMediaResource(url) : media.apply(url);
        }

        @Override protected TournamentAlerts.Topic tournamentAlertTopic() {
            return fixtureAlertTopic == null ? super.tournamentAlertTopic() : fixtureAlertTopic;
        }

        void hostWebsiteFixtures(MockWebServer server) throws IOException {
            HeldCertificate certificate = new HeldCertificate.Builder().addSubjectAlternativeName("127.0.0.1").build();
            HandshakeCertificates serverTls = new HandshakeCertificates.Builder().heldCertificate(certificate).build();
            HandshakeCertificates clientTls = new HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate()).build();
            server.useHttps(serverTls.sslSocketFactory(), false);
            server.start(InetAddress.getByName("127.0.0.1"), 0);
            // Use the IP identity from the certificate even when MockWebServer resolves localhost.
            HttpUrl fixtureUrl = server.url("/").newBuilder().host("127.0.0.1").build();
            fixtureClient = new WebsiteClient(fixtureUrl, new OkHttpClient.Builder()
                    .sslSocketFactory(clientTls.sslSocketFactory(), clientTls.trustManager()));
        }

        @Override WebsiteClient websiteClient() {
            WebsiteClient fixture = fixtureClient;
            return fixture == null ? super.websiteClient() : fixture;
        }

        @Override protected WebsiteClient verifiedMatchesClient() {
            WebsiteClient fixture = fixtureClient;
            return fixture == null ? super.verifiedMatchesClient() : fixture;
        }

        @Override protected HttpUrl tournamentCatalogueUrl() {
            WebsiteClient fixture = fixtureClient;
            return fixture == null ? super.tournamentCatalogueUrl() : fixture.websiteUrl().resolve("/tournaments-v1.json");
        }

        @Override protected WebsiteClient tournamentCatalogueClient(HttpUrl url) {
            WebsiteClient fixture = fixtureClient;
            return fixture == null ? super.tournamentCatalogueClient(url) : fixture;
        }

        @Override protected boolean isOnline() {
            // The loopback website remains reachable with the emulator's radios disabled.
            return fixtureClient != null || super.isOnline();
        }

        @Override protected Clock clock() {
            return fixtureClock == null ? super.clock() : fixtureClock;
        }
    }
}
