# Installed Android verification

## GitHub Actions

Open **Android installed check** from the pull request's **Checks** tab. Keep
the run URL. The summary shows the journeys selected from the PR's changes.
Each selected journey runs in standard light after installed preflight on an
accelerated API 36 emulator. The `results`, `head-to-head`, and `singles-season` journeys also
require `landscape-large` on the same emulator and APK. Unrelated PRs receive
a successful applicability result before emulator setup. Host integration
tests, lint, and the debug build have their own check.
[Android Actions](https://github.com/eshref/TableTennisAz/actions/workflows/android.yml)

Confirm the selected journeys reach the changed screens. The selector uses a
focused journey for each affected screen it recognizes. Shared code and rankings
also select the combined journey. Shared string resources select all journeys
to reach screen-specific states such as the empty duel list. Each journey publishes
its own evidence.
[Changed-file selector](../../scripts/android/pr-journey)

| Changed screens | Journey | Installed test class |
| --- | --- | --- |
| Singles and doubles match details | `match` | `MatchDeviceTest` |
| Player profile and links to history and matches | `profile` | `ProfileDeviceTest` |
| Mövsümüm profile selection and change, public-profile Mövsüm, year selection, singles and doubles records, partner results, duels, season achievements, poster highlight navigation, and share preview | `singles-season` | `SinglesSeasonDeviceTest` |
| Dedicated singles rating history | `rating-history` | `RatingHistoryDeviceTest` |
| Şəxsi turnirlər, Qoşa turnirlər, tournament results, tournament alerts, and Duellər | `results` | `ResultsDeviceTest` |
| Doubles profile, rating and ranking histories, and linked partners | `doubles-profile` | `DoublesProfileDeviceTest` |
| Rankings, app menu, or shared UI | `native-acceptance` | `NativeAcceptanceDeviceTest` |
| Üz-üzə singles and doubles search and return from match details | `head-to-head` | `HeadToHeadDeviceTest` |
| Liqalar menu, season standings, inline roster, season information, photo gallery and enlargement, video and channel navigation, season results, team fixture details, and the upcoming schedule including retry and Back | `leagues` | `LeagueDeviceTest` |

The `head-to-head` journey completes comparisons and retries an unavailable
index in standard light. It then disables networking and force-stops the app
before a second instrumentation run reopens the saved comparisons through
the search form. The evidence contains this second run under
`captures/light-offline/`.

The `singles-season` journey loads İlqar Həsənov’s real portrait in the
**Mövsümüm** profile picker, checks his singles record, and switches the shortcut
to Elçin Mustafayev. It opens İlqar’s public-profile **Mövsüm** and returns to
Elçin’s recap through the menu. Both recaps use a captured set of 2026 matches
and portraits served over loopback HTTPS. Elçin’s doubles record includes
matches against Əlixan Əlizadə and Xəyal Həşimli, with Erhan Əliyev or Rəhim
Hüseynov as his partner. The journey checks the filter and scroll position
after returning from match details. It checks the year selector with only
İlqar's current year, then uses the compact **Mövsüm** dropdown above Elçin's
poster to open his 2025 season. It checks the different record and verifies
that Back restores the historical partner results at the same scroll position.
Find `season-year-selector`, `season-previous-poster`, `season-previous-results`,
and `season-previous-return` in `captures/light/`. A second run after an offline
process restart reopens the saved recaps and their original verification date.
Find `season-offline-previous-results` in `captures/light-offline/`. The
journey opens the tournament results from Elçin’s featured first place with
Erhan Əliyev and finds his third place with Rəhim Hüseynov. Find
`season-medal-highlight`, `season-medal-tournament`, and `season-achievements`
in `captures/light/` and `season-offline-achievements` in `captures/light-offline/`.
The journey opens Etibar Yunusov’s **Duellər** from his public-profile recap, checks
both formats, opens doubles match details, returns to the list, and reopens it
offline. Find `season-duels-record`, `season-duel-results`, `season-duel-match`,
and `season-duel-return` in `android-api36-singles-season` under `captures/light/`.
The `season-offline-duels` capture is under `captures/light-offline/`.
The journey previews Elçin's 2025 poster and captures the Android share handoff
both online and after the offline restart. Find `season-share-preview` and
the actual 720×1280 `season-shared-image` PNG in both capture sets.

On the run page, open **Run installed preflight and saved-fixture journey** for
live progress. Download `android-api36-<journey>` from **Artifacts** on the same
page, including after failure. The archive contains the exact installed
`app-debug.apk` and test APK when built, `verification.md`, `progress.log`, and
the per-run `result.properties` with both APK checksums and phase outcomes.
It is retained for seven days. Inspect the PNGs in `checkpoints/light/`, where
the host validates required light captures as the test reaches them. Completed
configurations have validated PNGs under `captures/`. A failed run can also
contain diagnostics and unvalidated guest files under `failure-captures/`.
A required screenshot or instrumentation failure fails the check.

### Diagnose a failed run

Open `verification.md` and the run's `result.properties` to identify the failed
phase. Preflight runs the installed singles and doubles match score checks and
verifies window focus and nonblank 412×891 screenshots. Instrumentation and
screenshot collection each have their own result. For a failed journey, inspect
`tests-light.log` or the configuration's test log. When present, compare the
timestamp and process in `failure-anr.log` with the failure and check the window
and logcat diagnostics.

For visual acceptance, inspect the validated screenshots for the changed
screens. Report the run URL, selected journeys, result and evidence.

### Required landscape evidence

After standard light, the runner uses the same offline fixture setup as the
full matrix and switches to dark appearance at 891×320 with 150% text.
**Android installed check** requires both configurations to pass for each
applicable journey.

Open the **Android API 36** job summary for the tested revision and the
**landscape-large** result. A pass requires successful instrumentation and
validation of the journey's expected screenshots. **Never reached** means the
runner stopped before landscape instrumentation.

Download `android-api36-<journey>` from the run's **Artifacts**. Validated
landscape PNGs are in `captures/landscape-large/`. The season captures show
the saved poster, historical doubles results, and the preview before and after
scrolling with the share action visible. The Results captures show
the tournament groups and match cards. The Üz-üzə captures show the doubles
pair picker and comparison results. On failure, check `result.properties`,
`tests-landscape-large.log` if landscape started, and any partial screenshots
under `failure-captures/`.

## Full matrix on demand

Choose **Run workflow** in Android Actions, select the branch, and choose a
`fixture_journey` from the table. Each journey runs after preflight in four
configurations. [Android Actions](https://github.com/eshref/TableTennisAz/actions/workflows/android.yml)

| Configuration | Viewport | Text scale |
| --- | --- | --- |
| Standard light | 412×891 | 100% |
| Dark, offline | 412×891 | 100% |
| Narrow light | 320×568 | 150% |
| Landscape dark | 891×320 | 150% |

After standard light, the runner disables networking and restarts the app
process. The match, profile, doubles profile, rating history, and combined
journeys reuse saved data. The Results journey prepares its saved fixtures
for each configuration to check offline rendering.
The doubles-profile journey loads the tournament catalogue and pair metadata
over loopback HTTPS in standard light. It reopens the saved achievements and
tournament results after the restart. The `achievement-long-name`,
`achievement-more`, and `achievement-results` captures show the numbered medal,
the incomplete-list note and paging control, and the tournament destination.
The head-to-head journey serves its player directory, index shards, and match
details over HTTPS on emulator loopback in each configuration.
The leagues journey serves its season index, standings, rosters, season
information, photo gallery, results, upcoming schedules, and linked match
details over HTTPS on emulator loopback in each configuration. The
`league-about` and `league-about-venue` captures show the published season facts
and venue. The gallery captures show a photo from the second page, its enlarged
view, and the return to the gallery. The journey also captures an unavailable
photo and season information for a season with zero photos.
The media captures show the dedicated video player, an unavailable video, the
2024 channel browser, and both returns to the originating season information.

For a pinned doubles profile run, set `app_revision` to the full app commit SHA.
The run uses the installed test and fixtures from the pinned app revision with
the current verifier's screenshot checkpoint helper. The summary records the
app and verifier revisions. To test failure evidence,
enable `fail_after_history_checkpoint`. The light journey fails after the host
validates both history PNGs. The images remain downloadable and the later
configurations show `not-run`.

## Live league video

Dispatch **Android** with `live_league_video` enabled. The test opens a
fixture-backed season on an API 34 Google Play emulator and plays YouTube's
IFrame API sample clip in the installed app. Set `live_league_video_id` to
check another clip that allows embedded playback. The test checks that the
provider's playback position advances after tapping Play. The
`live-league-video` artifact contains the instrumentation result, provider log,
and the playing screen or the last screen reached on failure.
[Android Actions](https://github.com/eshref/TableTennisAz/actions/workflows/android.yml)

## Live website check

Choose `fixture_journey: none` and enable `live_site` under **Run workflow**.
Open **live-smoke** to inspect the installed live website journeys on API 26.
The job summary shows the Amateur ranking refresh outcome from the installed
app. Download the **live-smoke** artifact for the instrumentation and ranking
logs, including after a test failure. The job fails if a live journey fails,
including when the website denies the app's request. [Android Actions](https://github.com/eshref/TableTennisAz/actions/workflows/android.yml)

After the daily Pages deployment succeeds, dispatch **Android** with
**singles_index_live** to time Əşrəf Səfərov against Etibar Yunusov or
**doubles_index_live** to time Elçin Mustafayev / Erhan Əliyev against
Xəyal Həşimli / Əlixan Əlizadə. Each selected check starts with a fresh
installation on an API 36 emulator with internet access and measures from
**Axtar** to the displayed **Qələbə sayı**. The run summary and corresponding
**live-singles-index** or **live-doubles-index** artifact record the device,
connection, source refresh date, score, and elapsed time. The artifact
includes the result screenshot.

## Live Firebase test alert

Register `az.tabletennis` in a Firebase test project with the Cloud Messaging
API enabled. Store its `google-services.json` in the
`FIREBASE_TEST_ANDROID_CONFIG` Actions secret and its service account JSON in
`FIREBASE_TEST_SERVICE_ACCOUNT`. The service account needs
`cloudmessaging.messages.create` and permission to mint its own access token
(`roles/iam.serviceAccountTokenCreator` on the account).

Dispatch **Android** with `live_firebase_alert` enabled. The check installs the
test-configured app on an API 36 Google APIs emulator, opts in through **Turnir
bildirişləri**, and leaves the app at the launcher. It publishes completed
singles tournament 944 for the first time in a catalogue served on runner
loopback. The regular publisher confirms the published catalogue and sends to
`tournament-results-test` in the test project. The check opens the Android
notification shade, taps the tournament alert, and verifies the heading and a
published match score on the results screen.

Record the workflow URL, result, and the emulator image from the run summary.
Download the `live-firebase-alert` artifact for `notification.png` and
`match-results.png`, or the available diagnostics on failure. The live check
uses the test catalogue and leaves the public Pages deployment untouched.
[Android Actions](https://github.com/eshref/TableTennisAz/actions/workflows/android.yml)

The installed `results` fixture journey declines Android permission on a fresh
install and holds Firebase topic confirmations to exercise opt-in and opt-out.
It checks posted Android notifications for publications before, during, and
after those changes. It also opens the tournament list while alerts are off
and opens match results for both formats through their posted notifications.
The `tournament-alerts-denied`, `tournament-alerts-off`, and
`tournament-alerts-setting` captures show the setting states.
The `singles-alert-results` and `doubles-alert-results` captures show filtered
results after opening each alert with an empty player search. The journey
disables external networking before the standard light run. It checks the
saved doubles search while offline and uses the emulator's loopback website
for the online fixtures. The `doubles-offline-player-search` capture shows
saved matches during a search. The `tournament-search-return` capture shows
the query and results after returning from singles match details.

In the Android workflow, the `results` journey also posts two background alerts
with a recently saved catalogue, force-stops the app, and starts a second
instrumentation run using the launcher intent. Its
`captures/light-alert-relaunch/` directory shows the saved singles list while
the fixture response is held and the list after both announced cards arrive.
The first response adds one card in place. Reopening **Şəxsi turnirlər** retries
the catalogue and adds the other card.
The verifier validates each PNG in `checkpoints/light-alert-relaunch/` as the
test reaches it.
The background delivery and relaunch results are recorded separately in
`result.properties`.

### Production rollout

Confirm the live privacy policy describes Firebase and the alert controls.
Use a production Firebase project with the Cloud Messaging API enabled and
an Android app registered as `az.tabletennis`. Add its Android configuration
as `FIREBASE_TOURNAMENT_ALERTS_ANDROID_CONFIG` in the `android-release`
environment. For a local Google Play bundle, put the same `google-services.json`
in `app/src/release/` before building `:app:bundleRelease`. Keep the existing
production signer for GitHub APKs and Play App Signing, and the separate Play
upload key. Both release distributions subscribe to `tournament-results`.

Add the production sender as `FIREBASE_TOURNAMENT_ALERTS_SERVICE_ACCOUNT`
in repository secrets. It needs the Cloud Messaging and token permissions
described for the test sender. Store both secrets as compact, single-line JSON
so GitHub Actions preserves the signed fixture matrix output. After verifying
live delivery and publishing the Firebase-configured signed GitHub APK, set
the repository variable `TOURNAMENT_ALERTS_ENABLED` to `true`.
The next catalogue build seeds already published tournaments and subsequent
publications are eligible for alerts. Clear the variable to pause sending.
[Live privacy policy](https://eshref.github.io/TableTennisAz/privacy-policy.html)

## Required check

The **Protect main** ruleset requires **Android installed check**. When
changing the gate, verify an applicable PR with downloadable evidence, an
unrelated PR with a successful applicability result, and a failed installed
check with downloadable partial evidence. [Protect main ruleset](https://github.com/eshref/TableTennisAz/rules/27339222)

## Signed release candidate matrix

After the workflow is merged to `main`, dispatch **Publish Android release**
from `main`. Leave **verify_only** enabled for a verification run. The
protected `android-release` environment provides the production-signed
candidate. Eight parallel jobs each download the same APK, check its SHA-256,
and install it on a KVM-accelerated API 36 emulator. Each job runs preflight
and one journey in the signed release matrix through all four configurations,
with the same fixture and restart behavior. The singles season runs in the
Android pull request workflow.
The instrumentation APK is built against the release variant with the debug
signer. The disposable userdebug emulator allows root to start instrumentation
with that signer. A verify-only run can use the latest published version number
on a newer commit and skips publication.
[Release workflow](https://github.com/eshref/TableTennisAz/actions/workflows/android-release.yml)

Open **Summarize signed fixture matrix** for the candidate identity and all
32 display configurations and the additional head-to-head offline restart.
A complete run reports nonzero passing instrumentation and all required PNGs
for each. Download
`android-signed-fixture-matrix` for `verification.md`, validated screenshots
by journey and configuration, and the recorded APK checksums.

Download `android-signed-api36-<journey>` for both installed APKs, the light
checkpoints, progress and test logs, and available failure diagnostics. These
artifacts are retained for seven days, including available evidence from
failed runs. Record the run URL, result, and screenshots when reviewing the
candidate. Live website checks remain available on demand through **Android**.

## Signed in-place upgrade

The same dispatch runs **Verify in-place Android upgrade** in
parallel with the fixture matrix. The job downloads the latest official APK
from GitHub Releases and checks that it and the candidate have the same
application ID and signing certificates. It installs the official APK first,
prepares two dated doubles observations under that version, and opens the pair
profile from the rankings. The test checks both names and the changes from
800 to 858 points and from rank #9 to #2.

On the same emulator, the job replaces the official APK in place with the
checksum-verified candidate. It confirms there is no active network, restarts
the app process, and checks the same UI observations again. Fixture preparation
runs only for the official APK.

Download `android-signed-upgrade` for `verification.md`, the two installed APKs,
their versions and checksums, the phase outcomes in `result.properties`, and
the before and after screenshots under `captures/`. A failed job retains the
available evidence and diagnostics. Record the run URL, result, and screenshots
when reviewing the upgrade. [Release workflow](https://github.com/eshref/TableTennisAz/actions/workflows/android-release.yml)

## Official release evidence

With **verify_only** disabled, publication requires both installed checks
and verifies the collected results and screenshots against the APK SHA-256
and commit. The release publishes the APK and
`TableTennisAz-<version>-verification.zip` together. Open `verification.md` in
the ZIP for the workflow run, candidate identity, and test results. The ZIP
also contains the validated screenshots and recorded phase outcomes. Review
these assets before installing the APK over the official app on the phone.
[GitHub Releases](https://github.com/eshref/TableTennisAz/releases)
