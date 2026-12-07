package az.tabletennis;

import static az.tabletennis.SeasonProductionFixtures.ELCIN;
import static az.tabletennis.SeasonProductionFixtures.ELCIN_RECORD;
import static az.tabletennis.SeasonProductionFixtures.ILQAR;
import static az.tabletennis.SeasonProductionFixtures.ILQAR_ID;
import static az.tabletennis.SeasonProductionFixtures.ILQAR_RECORD;
import static az.tabletennis.SeasonProductionFixtures.SINGLES_RESULT;
import static az.tabletennis.SeasonProductionFixtures.VERIFIED_DATE;
import static org.assertj.core.api.Assertions.assertThat;

import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h500dp", application = HeadToHeadWorkflowTest.IndexFixtureApplication.class)
public class MySeasonWorkflowTest extends ProductUiScenario {
    @Test public void findsAPublicProfileAndOpensItsSavedRecapAfterAnOfflineRelaunch() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        openScreen();

        // act
        openMySeason();
        findAndSelect("İlq", ILQAR);

        // assert
        awaitText(VERIFIED_DATE);
        assertThat(visibleText()).contains("Mövsümüm", ILQAR, ILQAR_RECORD);

        // arrange
        FixtureApplication.online = false;
        restart();

        // act
        openMySeason();

        // assert
        awaitText(VERIFIED_DATE);
        assertThat(visibleText()).contains("Mövsümüm", ILQAR, ILQAR_RECORD, activity().getString(R.string.offline_saved));

        // act
        clickText(ILQAR_RECORD);

        // assert
        assertThat(visibleText()).contains(SINGLES_RESULT);
    }

    @Test public void changesTheShortcutAndKeepsItWhenBrowsingAnotherPublicProfile() throws Exception {
        // arrange
        FixtureApplication.time = SeasonProductionFixtures.CLOCK;
        SeasonProductionFixtures.publish(website);
        openScreen();
        openMySeason();
        findAndSelect("İlq", ILQAR);

        // act
        clickText("Profili dəyiş");
        followNavigation();
        findAndSelect("elç", ELCIN);

        // assert
        awaitText(VERIFIED_DATE);
        assertThat(visibleText()).contains("Mövsümüm", ELCIN, ELCIN_RECORD);

        // act
        restart();
        openDirect(ProfileActivity.class, "playerId", ILQAR_ID);
        awaitText(ILQAR);
        clickText("Mövsüm");
        followNavigation();

        // assert
        awaitText(VERIFIED_DATE);
        assertThat(visibleText()).contains("Mövsüm", ILQAR, ILQAR_RECORD).doesNotContain("Profili dəyiş");

        // act
        back();
        back();
        openMySeason();

        // assert
        awaitText(VERIFIED_DATE);
        assertThat(visibleText()).contains("Mövsümüm", ELCIN, ELCIN_RECORD);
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
