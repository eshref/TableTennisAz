package az.tabletennis;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Selected matches from the verified TableTennisAz indexes on 7 December 2026. */
final class SeasonProductionFixtures {
    static final int YEAR = 2026;
    static final String REFRESHED = "2026-12-07T08:23:56.299741Z";
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    static final String VERIFIED_DATE = "Mənbənin yenilənmə tarixi: 07.12.2026";
    static final String ILQAR = "İlqar Həsənov";
    static final String ELCIN = "Elçin Mustafayev";
    static final String ETIBAR = "Etibar Yunusov";
    static final String ERHAN = "Erhan Əliyev";
    static final String RAHIM = "Rəhim Hüseynov";
    static final long ILQAR_ID = 13;
    static final long ELCIN_ID = 22;
    static final long ETIBAR_ID = 20;
    static final String ETIBAR_RECAP = "/singles-season-v1/20.json";
    static final String ETIBAR_SINGLES = "Şəxsi\n1–1";
    static final String ETIBAR_DOUBLES = "Qoşa\n1–0";
    static final String ETIBAR_DUELS = "Duellər. 1 qələbə, 1 məğlubiyyət.";
    static final String ETIBAR_SINGLES_DUEL = "04 Dec. 2026 · " + ETIBAR + " — Xəqani Abbasov · 4-0 · Duello · Tək · Duel";
    static final String ETIBAR_DOUBLES_DUEL = "02 Dec. 2026 · Əlixan Əlizadə / Xəyal Həşimli — Məryəm İmanova / "
            + ETIBAR + " · 3-1 · Duello · Qoşalar · Duel";
    static final String ILQAR_RECORD = "Şəxsi\n7–1";
    static final String ELCIN_RECORD = "Şəxsi\n2–1";
    static final String DOUBLES_RECORD = "Qoşa\n3–4";
    static final String ERHAN_ROW = ERHAN + " ilə. 3 qələbə, 3 məğlubiyyət.";
    static final String RAHIM_ROW = RAHIM + " ilə. 0 qələbə, 1 məğlubiyyət.";
    static final String SINGLES_EVENT = "Ping Pong Club Şəxsi Reytinq Turniri";
    static final String RAHIM_EVENT = "BTTC Qoşa Reytinq Turniri #122";
    static final String SINGLES_RESULT = "15 Nov. 2026 · " + ILQAR + " — " + ERHAN + " · 3-2 · " + SINGLES_EVENT + " · Tək · Turnir · Final";
    static final String ERHAN_RESULT = "19 Oct. 2026 · Əlixan Əlizadə / Xəyal Həşimli — " + ELCIN + " / " + ERHAN
            + " · 1-3 · Ping Pong Club Qoşa Reytinq Turniri · Qoşalar · Turnir · Qrup oyunu";
    static final String HISTORICAL_ERHAN_RESULT = ERHAN_RESULT.replace("2026", "2025");
    static final String MEDAL_EVENT = "Ping Pong Club Qoşa Reytinq Turniri";
    static final String MEDAL_HIGHLIGHT = "1-ci yer\n" + MEDAL_EVENT + "\n" + ERHAN + " / " + ELCIN;
    static final String OTHER_MEDAL_ROW = "3-cü yer, " + MEDAL_EVENT + ", " + RAHIM + " / " + ELCIN + ", 30 noyabr 2026";
    static final String MEDAL_RESULT = "09 Nov. 2026 · " + ERHAN + " / " + ELCIN
            + " — Xəyal Həşimli / Əlixan Əlizadə · 3-2 · " + MEDAL_EVENT + " · Qoşalar · Turnir · 1/2";
    static final Map<String, String> PORTRAITS = Map.of(
            "/uploads/players-13-small.png", "portraits/ilqar.png",
            "/uploads/players-20-small.png", "portraits/etibar.png",
            "/uploads/players-22.png", "acceptance/portraits/22.png",
            "/uploads/players-25.png", "portraits/rahim.png",
            "/uploads/players-7.png", "portraits/elixan.png",
            "/uploads/players-70.png", "portraits/xeyal.png");

    // Singles shards 13 and 22. Doubles shard 7 contains duos 584, 151, and 5.
    private static final String ILQAR_MATCHES = """
            [
            {"id":31397,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":997,"name":"Rufa Əliyeva"},"date":"28 Nov. 2026","score":"2-3","event":"Champions Cup by BTTC","eventId":953,"duel":false,"stage":"1/8"},
            {"id":31373,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":803,"name":"Şahin Ələkbərli"},"date":"28 Nov. 2026","score":"3-0","event":"Champions Cup by BTTC","eventId":953,"duel":false,"stage":"Play-in"},
            {"id":31372,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":161,"name":"Əzim Poladxanov"},"date":"28 Nov. 2026","score":"3-2","event":"Champions Cup by BTTC","eventId":953,"duel":false,"stage":"Play-in"},
            {"id":31214,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":98,"name":"Elşad Vahidov"},"date":"20 Nov. 2026","score":"3-0","event":"Təhsil Şəxsi Reytinq Turniri","eventId":945,"duel":false,"stage":"Play-in"},
            {"id":31057,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":333,"name":"Aqil Qurbanəliyev"},"date":"20 Nov. 2026","score":"3-0","event":"Təhsil Şəxsi Reytinq Turniri","eventId":945,"duel":false,"stage":"Play-in"},
            {"id":31050,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":19,"name":"Mahir Cəbiyev"},"date":"20 Nov. 2026","score":"3-0","event":"Təhsil Şəxsi Reytinq Turniri","eventId":945,"duel":false,"stage":"Play-in"},
            {"id":30837,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":14,"name":"Erhan Əliyev"},"date":"15 Nov. 2026","score":"3-2","event":"Ping Pong Club Şəxsi Reytinq Turniri","eventId":938,"duel":false,"stage":"Final"},
            {"id":30833,"left":{"id":13,"name":"İlqar Həsənov"},"right":{"id":455,"name":"Ülvi Hacıyev"},"date":"15 Nov. 2026","score":"3-0","event":"Ping Pong Club Şəxsi Reytinq Turniri","eventId":938,"duel":false,"stage":"1/4"}
            ]
            """;
    private static final String ELCIN_MATCHES = """
            [
            {"id":26716,"left":{"id":22,"name":"Elçin Mustafayev"},"right":{"id":138,"name":"Zakir Aslanov"},"date":"14 Jul. 2026","score":"2-3","event":"Ping Pong Club Komanda Reytinq Turniri","eventId":805,"duel":false,"stage":"Play-in"},
            {"id":24450,"left":{"id":22,"name":"Elçin Mustafayev"},"right":{"id":457,"name":"Xaliq Becanov"},"date":"11 Apr. 2026","score":"3-0","event":"League 2026","eventId":677,"duel":false},
            {"id":24015,"left":{"id":49,"name":"Zabit Bağırov"},"right":{"id":22,"name":"Elçin Mustafayev"},"date":"28 Mar. 2026","score":"2-3","event":"League 2026","eventId":677,"duel":false}
            ]
            """;
    private static final String DOUBLES_MATCHES = """
            [
            {"id":31561,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":22,"name":"Elçin Mustafayev"},{"id":25,"name":"Rəhim Hüseynov"}],"date":"02 Dec. 2026","score":"3-1","event":"BTTC Qoşa Reytinq Turniri #122","eventId":958,"duel":false,"stage":"Play-in"},
            {"id":30583,"left":[{"id":14,"name":"Erhan Əliyev"},{"id":22,"name":"Elçin Mustafayev"}],"right":[{"id":70,"name":"Xəyal Həşimli"},{"id":7,"name":"Əlixan Əlizadə"}],"date":"09 Nov. 2026","score":"3-2","event":"Ping Pong Club Qoşa Reytinq Turniri","eventId":931,"duel":false,"stage":"1/2"},
            {"id":30405,"left":[{"id":14,"name":"Erhan Əliyev"},{"id":22,"name":"Elçin Mustafayev"}],"right":[{"id":70,"name":"Xəyal Həşimli"},{"id":7,"name":"Əlixan Əlizadə"}],"date":"02 Nov. 2026","score":"3-1","event":"Ping Pong Club Qoşa Reytinq Turniri","eventId":925,"duel":false,"stage":"Final"},
            {"id":30173,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":22,"name":"Elçin Mustafayev"},{"id":14,"name":"Erhan Əliyev"}],"date":"30 Oct. 2026","score":"3-1","event":"Təhsil Qoşa Reytinq Turniri","eventId":920,"duel":false,"stage":"Play-in"},
            {"id":29955,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":22,"name":"Elçin Mustafayev"},{"id":14,"name":"Erhan Əliyev"}],"date":"24 Oct. 2026","score":"3-2","event":"Təhsil Qoşa Reytinq Turniri","eventId":911,"duel":false,"stage":"1/2"},
            {"id":29693,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":22,"name":"Elçin Mustafayev"},{"id":14,"name":"Erhan Əliyev"}],"date":"19 Oct. 2026","score":"3-1","event":"Ping Pong Club Qoşa Reytinq Turniri","eventId":905,"duel":false,"stage":"Final"},
            {"id":29681,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":22,"name":"Elçin Mustafayev"},{"id":14,"name":"Erhan Əliyev"}],"date":"19 Oct. 2026","score":"1-3","event":"Ping Pong Club Qoşa Reytinq Turniri","eventId":905,"duel":false,"stage":"Play-in"}
            ]
            """;
    private static final String ETIBAR_MATCHES = """
            [
            {"id":23150,"left":{"id":49,"name":"Zabit Bağırov"},"right":{"id":20,"name":"Etibar Yunusov"},"date":"10 Feb. 2026","score":"2-3","event":"League 2026","eventId":677,"duel":false},
            {"id":31311,"left":{"id":669,"name":"Nihad Quluzadə"},"right":{"id":20,"name":"Etibar Yunusov"},"date":"27 Nov. 2026","score":"3-1","event":"SpinZone by BTTC Şəxsi Reytinq Turniri #93 [Liqa B-C-D]","eventId":951,"duel":false,"stage":"Final"}
            ]
            """;
    private static final String ETIBAR_DOUBLES_MATCHES = """
            [{"id":31656,"left":[{"id":74,"name":"Məryəm İmanova"},{"id":20,"name":"Etibar Yunusov"}],"right":[{"id":15,"name":"Əşrəf Səfərov"},{"id":19,"name":"Mahir Cəbiyev"}],"date":"04 Dec. 2026","score":"3-0","event":"Təhsil Qoşa Reytinq Turniri","eventId":961,"duel":false,"stage":"Final"}]
            """;
    // The singles duel is published. The doubles duel is a fixture for the same profile.
    private static final String ETIBAR_DUEL_MATCHES = """
            [
            {"id":32005,"left":[{"id":7,"name":"Əlixan Əlizadə"},{"id":70,"name":"Xəyal Həşimli"}],"right":[{"id":74,"name":"Məryəm İmanova"},{"id":20,"name":"Etibar Yunusov"}],"date":"02 Dec. 2026","score":"3-1","event":"Duello","eventId":0,"duel":true},
            {"id":31658,"left":{"id":20,"name":"Etibar Yunusov"},"right":{"id":66,"name":"Xəqani Abbasov"},"date":"04 Dec. 2026","score":"4-0","event":"Duello","eventId":0,"duel":true}
            ]
            """;

    private SeasonProductionFixtures() {}

    static void publish(Map<String, String> pages) throws JSONException {
        var ilqar = new JSONArray(ILQAR_MATCHES);
        var elcin = new JSONArray(ELCIN_MATCHES);
        var doubles = new JSONArray(DOUBLES_MATCHES);
        var etibar = new JSONArray(ETIBAR_MATCHES);
        var etibarDoubles = new JSONArray(ETIBAR_DOUBLES_MATCHES);
        var etibarDuels = new JSONArray(ETIBAR_DUEL_MATCHES);
        pages.put(SinglesSeasonFixtures.INDEX, snapshot()
                .put("players", new JSONObject().put("13", ilqar.length()).put("22", elcin.length()).put("20", etibar.length()))
                .put("doublesPlayers", new JSONObject().put("22", doubles.length()).put("20", etibarDoubles.length()))
                .put("duelPlayers", new JSONObject().put("20", etibarDuels.length())).toString());
        pages.put("/singles-season-v1/13.json", snapshot().put("playerId", ILQAR_ID).put("matches", ilqar).toString());
        pages.put("/singles-season-v1/22.json", snapshot().put("playerId", ELCIN_ID).put("matches", elcin)
                .put("doublesMatches", doubles).toString());
        pages.put(ETIBAR_RECAP, snapshot().put("playerId", ETIBAR_ID).put("matches", etibar)
                .put("doublesMatches", etibarDoubles).put("duelMatches", etibarDuels).toString());
        publishMatchDetails(pages, ilqar);
        publishMatchDetails(pages, doubles);
        publishMatchDetails(pages, etibarDoubles);
        publishMatchDetails(pages, etibarDuels);
        pages.put("/search?query=ilq", search(ILQAR_ID, ILQAR, "/uploads/players-13-small.png"));
        pages.put("/search?query=el%C3%A7", search(ELCIN_ID, ELCIN, "/uploads/players-22.png"));
        profile(pages, ILQAR_ID, ILQAR, "/uploads/players-13-small.png");
        profile(pages, ELCIN_ID, ELCIN, "/uploads/players-22.png");
        profile(pages, ETIBAR_ID, ETIBAR, "/uploads/players-20-small.png");
        profile(pages, 14, ERHAN, null);
        profile(pages, 25, RAHIM, "/uploads/players-25.png");
        profile(pages, 7, "Əlixan Əlizadə", "/uploads/players-7.png");
        profile(pages, 70, "Xəyal Həşimli", "/uploads/players-70.png");
    }

    static void publishPreviousSeason(Map<String, String> pages) throws JSONException {
        // Reuse the captured doubles pair for a synthetic previous season with distinct match IDs.
        var source = new JSONArray(DOUBLES_MATCHES);
        var history = new JSONArray();
        for (int i = 1; i < source.length(); i++) {
            var match = source.getJSONObject(i);
            history.put(match.put("id", match.getLong("id") - 9_000)
                    .put("date", match.getString("date").replace("2026", "2025")));
        }
        var index = new JSONObject(pages.get(SinglesSeasonFixtures.INDEX));
        index.put("previousYears", new JSONObject("{\"22\":{\"2025\":{\"singles\":0,\"doubles\":6,\"duels\":0}}}"));
        pages.put(SinglesSeasonFixtures.INDEX, index.toString());
        pages.put("/singles-season-v1/2025/22.json", snapshot().put("year", 2025).put("playerId", ELCIN_ID)
                .put("matches", new JSONArray()).put("doublesMatches", history).toString());
        publishMatchDetails(pages, history);
    }

    static void publishPodiums(Map<String, String> pages) {
        pages.put("/tournaments-v1.json", """
                {"version":1,"sourceObservedAt":1796617201931,"tournaments":[
                  {"id":957,"name":"Ping Pong Club Qoşa Reytinq Turniri","format":"doubles","start":"2026-11-30","end":"2026-11-30",
                   "podium":{"bronze":[{"id":25,"name":"Rəhim Hüseynov"},{"id":22,"name":"Elçin Mustafayev"}]}},
                  {"id":938,"name":"Ping Pong Club Şəxsi Reytinq Turniri","format":"singles","start":"2026-11-15","end":"2026-11-15",
                   "podium":{"gold":[{"id":13,"name":"İlqar Həsənov"}]}},
                  {"id":931,"name":"Ping Pong Club Qoşa Reytinq Turniri","format":"doubles","start":"2026-11-09","end":"2026-11-09",
                   "podium":{"gold":[{"id":14,"name":"Erhan Əliyev"},{"id":22,"name":"Elçin Mustafayev"}]}}
                ]}
                """);
        pages.put("/matches/results/event/931", """
                <main id="center"><div class="matches-box"><div><div class="divs-header">09 Nov. 2026</div>
                <div><a href="/matches/30583"><div class="match-box">
                <div class="col-3"><div>Erhan Əliyev</div><div>Elçin Mustafayev</div></div>
                <div class="col-2"><div class="center">3-2</div></div>
                <div class="col-3"><div>Xəyal Həşimli</div><div>Əlixan Əlizadə</div></div>
                <div class="match-box-stage">1/2</div></div></a></div></div></div></main>
                """);
    }

    private static JSONObject snapshot() throws JSONException {
        return new JSONObject().put("schema", 1).put("year", YEAR).put("refreshedAt", REFRESHED);
    }

    private static String search(long id, String name, String photo) {
        return """
                <main id="center"><div class="ranking-page-list"><a href="/players/%d">
                <span class="rank-picture"><img src="%s"></span><span class="rank-name">%s</span></a></div></main>
                """.formatted(id, photo, name);
    }

    private static void profile(Map<String, String> pages, long id, String name, String photo) {
        String portrait = photo == null ? "" : "<div class='player-block-picture'><img src='" + photo + "'></div>";
        pages.put("/players/" + id, """
                <main id="center"><div class="player-block"><div class="name-div">%s</div>%s</div>
                <div id="chart-user-id">%d</div></main>
                """.formatted(name, portrait, id));
        pages.put("/matches/results/player/" + id, "<main id='center'><div class='matches-box'><div class='no-info'></div></div></main>");
    }

    private static void publishMatchDetails(Map<String, String> pages, JSONArray rows) throws JSONException {
        for (int index = 0; index < rows.length(); index++) {
            JSONObject match = rows.getJSONObject(index);
            String[] scores = match.getString("score").split("-");
            pages.put("/matches/" + match.getLong("id"), """
                    <main id="center"><div class="match-players-box">
                    %s%s<div class="match-date">%s</div><div class="match-tournament">%s</div></div></main>
                    """.formatted(side(match.get("left"), scores[0]), side(match.get("right"), scores[1]),
                    match.getString("date"), match.getString("event")));
        }
    }

    private static String side(Object players, String score) throws JSONException {
        String names = players instanceof JSONArray pair ? playerLink(pair.getJSONObject(0)) + playerLink(pair.getJSONObject(1))
                : playerLink((JSONObject) players);
        return "<div class='match-player-box'>" + names + "<div class='match-player-score'>" + score + "</div></div>";
    }

    private static String playerLink(JSONObject player) throws JSONException {
        long id = player.getLong("id");
        String photo = switch ((int) id) {
            case 7, 22, 25, 70 -> "<img src='/uploads/players-" + id + ".png'>";
            case 13 -> "<img src='/uploads/players-13-small.png'>";
            case 20 -> "<img src='/uploads/players-20-small.png'>";
            default -> "";
        };
        return "<a href='/players/" + id + "'>" + photo + "<span class='match-player-name'>"
                + player.getString("name") + "</span></a>";
    }
}
