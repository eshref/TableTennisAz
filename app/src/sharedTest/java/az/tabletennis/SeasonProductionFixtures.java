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
    static final String ERHAN = "Erhan Əliyev";
    static final String RAHIM = "Rəhim Hüseynov";
    static final long ILQAR_ID = 13;
    static final long ELCIN_ID = 22;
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
    static final Map<String, String> PORTRAITS = Map.of(
            "/uploads/players-13-small.png", "portraits/ilqar.png",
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

    private SeasonProductionFixtures() {}

    static void publish(Map<String, String> pages) throws JSONException {
        var ilqar = new JSONArray(ILQAR_MATCHES);
        var elcin = new JSONArray(ELCIN_MATCHES);
        var doubles = new JSONArray(DOUBLES_MATCHES);
        pages.put(SinglesSeasonFixtures.INDEX, snapshot()
                .put("players", new JSONObject().put("13", ilqar.length()).put("22", elcin.length()))
                .put("doublesPlayers", new JSONObject().put("22", doubles.length())).toString());
        pages.put("/singles-season-v1/13.json", snapshot().put("playerId", ILQAR_ID).put("matches", ilqar).toString());
        pages.put("/singles-season-v1/22.json", snapshot().put("playerId", ELCIN_ID).put("matches", elcin)
                .put("doublesMatches", doubles).toString());
        publishMatchDetails(pages, ilqar);
        publishMatchDetails(pages, doubles);
        pages.put("/search?query=ilq", search(ILQAR_ID, ILQAR, "/uploads/players-13-small.png"));
        pages.put("/search?query=el%C3%A7", search(ELCIN_ID, ELCIN, "/uploads/players-22.png"));
        profile(pages, ILQAR_ID, ILQAR, "/uploads/players-13-small.png");
        profile(pages, ELCIN_ID, ELCIN, "/uploads/players-22.png");
        profile(pages, 14, ERHAN, null);
        profile(pages, 25, RAHIM, "/uploads/players-25.png");
        profile(pages, 7, "Əlixan Əlizadə", "/uploads/players-7.png");
        profile(pages, 70, "Xəyal Həşimli", "/uploads/players-70.png");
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
            default -> "";
        };
        return "<a href='/players/" + id + "'>" + photo + "<span class='match-player-name'>"
                + player.getString("name") + "</span></a>";
    }
}
