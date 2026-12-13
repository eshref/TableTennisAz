package az.tabletennis;

import static az.tabletennis.PublishedResultsFixtures.day;
import static az.tabletennis.PublishedResultsFixtures.page;
import static az.tabletennis.PublishedResultsFixtures.row;
import static az.tabletennis.PublishedResultsFixtures.teamFixture;
import static az.tabletennis.PublishedResultsFixtures.teamGame;

import java.util.List;

final class AmateurProfileFixtures {
    static final String PLAYER = "İlqar Həsənov";
    static final String OPPONENT = "Şəms Quliyeva";
    static final String RANKING_ROW = "2. İlqar Həsənov — 800.75 xal";
    static final String HISTORY = "/matches/results/player/12";
    static final String OLDER_HISTORY = HISTORY + "?page=2";
    static final String FIRST_MATCH = "16 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · Bakı Kuboku · Tək · Turnir · Qrup oyunu";
    static final String TEAM_MATCH = "15 Nov. 2026 · İlqar Həsənov — Şəms Quliyeva · 3-1 · Komanda Liqası · Tək · Turnir · 1/4";
    static final String OLDER_MATCH = "14 Nov. 2026 · İlqar Həsənov / Əli Məmmədov — Şəms Quliyeva / Işıl Əliyeva · 3-2 · Duello · Qoşalar · Duel";
    static final String PROFILE_HISTORY = history(PLAYER,
            day("2026-11-16", "16 Nov. 2026", row(502, "Bakı Kuboku", "Play-in", List.of(PLAYER), 3, 1, List.of(OPPONENT)))
                    + day("2026-11-15", "15 Nov. 2026", teamFixture("Komanda Liqası", "1/4",
                    teamGame(601, PLAYER, 3, 1, OPPONENT), teamGame(603, PLAYER, 3, 1, "Eyni ada rəqib"),
                    teamGame(604, "Başqa oyunçu", 3, 0, OPPONENT))).replace("1 matç", "1 komanda matçı"),
            "<ul class='pagination'><li><a href='" + OLDER_HISTORY + "'>&gt;</a></li></ul>");
    static final String PROFILE_OLDER_HISTORY = history(PLAYER,
            day("2026-11-14", "14 Nov. 2026", PublishedResultsFixtures.DOUBLES_DUEL), "");
    static final String TEAM_DETAIL = PublishedResultsFixtures.SINGLES_DETAIL
            .replace("16 Nov. 2026", "15 Nov. 2026").replace("Duello", "Komanda Liqası");
    static final String EMPTY_HISTORY = history(OPPONENT,
            "<div class='no-info'>Göstərilən kriteriyalara uyğun matçlar mövcud deyil.</div>", "");
    static final String PROFESSIONALS = """
            <main id='center'><div class='ranking-board' id='ranking-results'>
              <a class='ranking-row' href='/players/11?scope=all' data-place='1'>
                <span class='ranking-person'><span class='ranking-name'>Şəms Quliyeva</span></span>
                <span class='ranking-score'><span class='ranking-value'><strong>950</strong> xal</span></span>
              </a>
            </div></main>
            """;

    static String profile(long id, String name) {
        return """
                <main id='center'><div class='player-block'><h1 class='name-div'>%s</h1></div>
                  <div id='chart-user-id'>%d</div>
                </main>
                """.formatted(name, id);
    }

    private static String history(String name, String days, String next) {
        return page(days, next).replace("<main id='center'>",
                "<main id='center'><h1 class='divs-header-big'>" + name + " - NƏTİCƏLƏRİ</h1>");
    }

    static final String AMATEURS = """
            <main id='center'>
              <div class='ranking-board has-podium' id='ranking-results'>
                <a class='ranking-row medalist' href='/players/15?scope=all' data-place='1'>
                  <span class='ranking-person'><span class='ranking-name'>Nigar Əliyeva</span></span>
                  <span class='ranking-score'><span class='ranking-value'><strong>900</strong> xal</span></span>
                </a>
                <a class='ranking-row medalist' href='/players/13?scope=all' data-place='2'>
                  <span class='ranking-person'><span class='ranking-name'>Əli Məmmədov</span></span>
                  <span class='ranking-score'><span class='ranking-value'><strong>800.75</strong> xal</span></span>
                </a>
                <a class='ranking-row medalist' href='/players/12?scope=all' data-place='3'>
                  <span class='ranking-person'><span class='ranking-name'>İlqar Həsənov</span></span>
                  <span class='ranking-score'><span class='ranking-value'><strong>800.75</strong> xal</span></span>
                </a>
                <a class='ranking-row' href='/players/14?scope=all' data-place='4'>
                  <span class='ranking-person'><span class='ranking-name'>Işıl Əliyeva</span></span>
                  <span class='ranking-score'><span class='ranking-value'><strong>800.50</strong> xal</span></span>
                </a>
                <a class='ranking-row' href='/players/16?scope=all' data-place='5'>
                  <span class='ranking-person'><span class='ranking-name'>Əşrəf Səfərov</span></span>
                  <span class='ranking-score'><span class='ranking-value'><strong>550</strong> xal</span></span>
                </a>
              </div>
            </main>
            """;
}
