package az.tabletennis;

import java.util.List;

final class PublishedResultsFixtures {
    static final String SINGLES_DUEL = row(502, "Duello", "", List.of("İlqar Həsənov"),
            3, 1, List.of("Şəms Quliyeva"));
    static final String DOUBLES_DUEL = row(501, "Duello", "", List.of("İlqar Həsənov", "Əli Məmmədov"),
            3, 2, List.of("Şəms Quliyeva", "Işıl Əliyeva"));

    static final String SINGLES_DETAIL = """
            <main id='center'><div class='match-players-box'>
              <div class='match-player-box'>
                <a href='/players/12'><div class='match-player-name'>İlqar Həsənov</div></a>
              </div>
              <div class='match-info'>
                <div class='match-date'>16 Nov. 2026</div><div class='match-tournament'>Duello</div>
                <div class='match-score'><b class='leading'>3</b> <b>1</b></div>
                <div class='match-status'>Matç bitib</div>
              </div>
              <div class='match-player-box'>
                <a href='/players/11'><div class='match-player-name'>Şəms Quliyeva</div></a>
              </div>
            </div></main>
            """;

    static final String DOUBLES_DETAIL = """
            <main id='center'><div class='match-players-box'>
              <div class='match-player-box'>
                <a href='/players/12'><div class='match-player-name'>İlqar Həsənov</div></a>
                <a href='/players/13'><div class='match-player-name'>Əli Məmmədov</div></a>
              </div>
              <div class='match-info'>
                <div class='match-date'>15 Nov. 2026</div><div class='match-tournament'>Duello</div>
                <div class='match-score'><b class='leading'>3</b> <b>2</b></div>
                <div class='match-status'>Matç bitib</div>
              </div>
              <div class='match-player-box'>
                <a href='/players/11'><div class='match-player-name'>Şəms Quliyeva</div></a>
                <a href='/players/14'><div class='match-player-name'>Işıl Əliyeva</div></a>
              </div>
            </div></main>
            """;

    static String page(String days, String next) {
        return "<main id='center'><div class='matches-box'>" + days + "</div>" + next + "</main>";
    }

    static String day(String isoDate, String date, String... matches) {
        return """
                <section class='match-day'>
                  <h2 class='match-day-heading'><time datetime='%s'>%s</time>
                    <span class='match-count'>%d matç</span>
                  </h2>
                  <div class='match-list panel'>%s</div>
                </section>
                """.formatted(isoDate, date, matches.length, String.join("", matches));
    }

    static String row(long id, String event, String stage, List<String> left, int leftScore,
                      int rightScore, List<String> right) {
        return """
                <a class='match-row' href='/matches/%d'>
                  <span class='match-context'><span>%s</span>%s</span>
                  <span class='match-board'>%s<b>%d</b><b>%d</b>%s</span>
                  <span class='match-action more'><span>Baxış</span></span>
                </a>
                """.formatted(id, event, stage.isEmpty() ? "" : "<strong>" + stage + "</strong>",
                side(left), leftScore, rightScore, side(right));
    }

    private static String side(List<String> names) {
        return "<span class='match-side'><span>" + String.join("</span><span>", names) + "</span></span>";
    }
}
