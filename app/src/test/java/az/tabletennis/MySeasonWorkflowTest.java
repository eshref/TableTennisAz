package az.tabletennis;

import static az.tabletennis.SinglesSeasonFixtures.OTHER_PLAYER;
import static az.tabletennis.SinglesSeasonFixtures.PLAYER;
import static org.assertj.core.api.Assertions.assertThat;

import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h500dp", application = HeadToHeadWorkflowTest.IndexFixtureApplication.class)
public class MySeasonWorkflowTest extends ProductUiScenario {
    private static final String VERIFIED = "Mənbənin yenilənmə tarixi: 18.01.2026";

    @Test public void findsAPublicProfileAndOpensItsSavedRecapAfterAnOfflineRelaunch() throws Exception {
        // arrange
        SinglesSeasonFixtures.publish(website, 2026, "2026-01-18T08:00:00Z");
        SinglesSeasonFixtures.publishProfileSearch(website);
        openScreen();

        // act
        openMySeason();
        findAndSelect("İlq", PLAYER);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Mövsümüm", PLAYER, "Şəxsi\n7–1");

        // arrange
        FixtureApplication.online = false;
        restart();

        // act
        openMySeason();

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Mövsümüm", PLAYER, "Şəxsi\n7–1", activity().getString(R.string.offline_saved));
    }

    @Test public void changesTheShortcutAndKeepsItWhenBrowsingAnotherPublicProfile() throws Exception {
        // arrange
        SinglesSeasonFixtures.publish(website, 2026, "2026-01-18T08:00:00Z");
        SinglesSeasonFixtures.publishProfileSearch(website);
        prepareProfile(12, PLAYER);
        openScreen();
        openMySeason();
        findAndSelect("İlq", PLAYER);

        // act
        clickText("Profili dəyiş");
        followNavigation();
        findAndSelect("eli", OTHER_PLAYER);

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Mövsümüm", OTHER_PLAYER, "Şəxsi\n0–0");

        // act
        restart();
        openDirect(ProfileActivity.class, "playerId", 12);
        awaitText(PLAYER);
        clickText("Mövsüm");
        followNavigation();

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Mövsüm", PLAYER, "Şəxsi\n7–1").doesNotContain("Profili dəyiş");

        // act
        back();
        back();
        openMySeason();

        // assert
        awaitText(VERIFIED);
        assertThat(visibleText()).contains("Mövsümüm", OTHER_PLAYER, "Şəxsi\n0–0");
    }

    private void openMySeason() throws Exception {
        activity().findViewById(R.id.open_menu).performClick();
        clickText("Mövsümüm");
        followNavigation();
    }

    private void findAndSelect(String query, String name) throws Exception {
        ((EditText) activity().findViewById(R.id.search)).setText(query);
        clickText("Axtar");
        awaitText(name);
        clickText(name);
        followNavigation();
    }
}
