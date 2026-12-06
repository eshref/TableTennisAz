package az.tabletennis;

import java.util.Map;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.RecordedRequest;

final class DoublesAchievementFixtures {
    private DoublesAchievementFixtures() { }

    static Dispatcher dispatcher(String longTournament, String oldestTournament, String sharedTournament, String olderMatch) {
        String mainPair = """
                {"player1Id":7,"player1FullName":"Əlixan Əlizadə","player2Id":70,"player2FullName":"Xəyal Həşimli",
                 "resultsUrl":"/matches/results/duo/151","firstPlaceCount":41,"secondPlaceCount":10,"thirdPlaceCount":12}
                """;
        String sharedPair = """
                {"player1Id":13,"player1FullName":"İlqar Həsənov","player2Id":7,"player2FullName":"Əlixan Əlizadə",
                 "resultsUrl":"/matches/results/duo/152","firstPlaceCount":0,"secondPlaceCount":0,"thirdPlaceCount":1}
                """;
        var responses = Map.of(
                "/tournaments-v1.json", catalogue(longTournament, oldestTournament, sharedTournament),
                "/api/getDuoInfo?id=151", mainPair,
                "/api/getDuoInfo?id=152", sharedPair,
                "/matches/results/duo/151", match(501, "16 Nov. 2026", "3-2", "Bakı həvəskarlar kuboku", "3-cü yer oyunu")
                        + "<ul class='pagination'><li><a href='/matches/results/duo/151?page=2'>2</a></li></ul>",
                "/matches/results/duo/151?page=2", match(502, "15 Nov. 2026", "2-3", olderMatch, "1/4"),
                "/matches/results/duo/152", "<div id='center'><div class='matches-box'><div class='no-info'>Matç yoxdur</div></div></div>",
                "/matches/results/event/19706", match(503, "25 May 2026", "3-1", oldestTournament, "Final"));
        return new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String body = responses.get(request.getPath());
                return body == null ? new MockResponse().setResponseCode(404)
                        : new MockResponse().setHeader("Content-Type", "text/plain; charset=utf-8").setBody(body);
            }
        };
    }

    private static String catalogue(String longTournament, String oldestTournament, String sharedTournament) {
        String elixan = "{\"id\":7,\"name\":\"Əlixan Əlizadə\"}";
        String xeyal = "{\"id\":70,\"name\":\"Xəyal Həşimli\"}";
        String ilqar = "{\"id\":13,\"name\":\"İlqar Həsənov\"}";
        String pair = "[" + elixan + "," + xeyal + "]";
        String reversed = "[" + xeyal + "," + elixan + "]";
        return "{\"version\":1,\"tournaments\":[" + String.join(",",
                tournament(19701, "Bakı qoşa kuboku", "2026-11-18", "\"gold\":" + pair),
                tournament(19702, "Payız qoşa kuboku", "2026-11-17", "\"silver\":" + reversed),
                tournament(19703, "Şəhər qoşa kuboku", "2026-11-16", "\"gold\":" + pair),
                tournament(19704, longTournament, "2026-11-14", "\"bronze\":" + reversed + ",\"silver\":[" + elixan + "]"),
                tournament(19705, "Yay qoşa kuboku", "2026-07-20", "\"silver\":" + pair),
                tournament(19706, oldestTournament, "2026-05-25", "\"gold\":" + reversed),
                tournament(19707, sharedTournament, "2026-11-19", "\"bronze\":[" + elixan + "," + ilqar + "]")) + "]}";
    }

    private static String tournament(int id, String name, String date, String podium) {
        return """
                {"id":%d,"name":"%s","format":"doubles","start":"%s","end":"%s","podium":{%s}}
                """.formatted(id, name, date, date, podium);
    }

    private static String match(int id, String date, String score, String event, String stage) {
        return """
                <div id='center'><div class='matches-box'><div><div class='divs-header'>%s</div>
                <a href='/matches/%d'><div class='match-box'>
                <div class='col-3'><div>Əlixan Əlizadə</div><div>Xəyal Həşimli</div></div>
                <div class='col-2'><div class='center'>%s</div></div>
                <div class='col-3'><div>İlqar Həsənov</div><div>Məryəm İmanova</div></div>
                <div class='col-4'>%s</div><div class='match-box-stage'>%s</div>
                </div></a></div></div></div>
                """.formatted(date, id, score, event, stage);
    }
}
