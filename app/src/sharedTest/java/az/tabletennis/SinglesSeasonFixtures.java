package az.tabletennis;

import java.util.Map;

final class SinglesSeasonFixtures {
    static final String INDEX = "/singles-season-v1/index.json";
    static final String RECAP = "/singles-season-v1/12.json";
    static final String PLAYER = "İlqar Həsənov";
    static final String OTHER_PLAYER = "Işıl Əliyeva";
    static final String LEAGUE = "Komanda Liqası";
    static final String TOURNAMENT = "Yanvar turniri";

    private SinglesSeasonFixtures() {}

    static void publishProfileSearch(Map<String, String> pages) {
        pages.put("/search?query=ilq", directory(12, PLAYER));
        pages.put("/search?query=%C9%99li", directory(14, OTHER_PLAYER));
    }

    private static String directory(long id, String name) {
        return "<main id='center'><div class='ranking-page-list'><a href='/players/" + id
                + "'><span class='rank-name'>" + name + "</span></a></div></main>";
    }

    static void publish(Map<String, String> pages, int year, String refreshedAt) {
        String header = "\"schema\":1,\"year\":" + year + ",\"refreshedAt\":\"" + refreshedAt + "\"";
        pages.put(INDEX, "{" + header + ",\"players\":{\"12\":8}}");
        StringBuilder rows = new StringBuilder();
        for (int match = 0; match < 7; match++) {
            rows.append(row(601 + match, PLAYER, 12, "Turnir rəqibi", 21, "3-1",
                    (10 + match) + " Jan. " + year, TOURNAMENT)).append(',');
        }
        rows.append(row(608, "Liqa rəqibi", 22, PLAYER, 12, "3-2", "01 Jan. " + year, LEAGUE));
        pages.put(RECAP, "{" + header + ",\"playerId\":12,\"matches\":[" + rows + "]}");
        pages.put("/matches/608", "<main id='center'><div class='match-players-box'>"
                + "<div class='match-player-box'><a href='/players/22'><span class='match-player-name'>Liqa rəqibi</span></a>"
                + "<span class='match-player-score'>3</span></div>"
                + "<div class='match-player-box'><a href='/players/12'><span class='match-player-name'>" + PLAYER
                + "</span></a><span class='match-player-score'>2</span></div>"
                + "<div class='match-date'>01 Jan. " + year + "</div><div class='match-tournament'>" + LEAGUE + "</div>"
                + "</div></main>");
    }

    private static String row(long id, String left, long leftId, String right, long rightId,
                              String score, String date, String event) {
        return """
                {"id":%d,"left":{"id":%d,"name":"%s"},"right":{"id":%d,"name":"%s"},
                "score":"%s","date":"%s","event":"%s","eventId":7,"duel":false}
                """.formatted(id, leftId, left, rightId, right, score, date, event);
    }
}
