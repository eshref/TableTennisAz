package az.tabletennis;

final class LeagueFixtures {
    static final String INDEX_PATH = "/events/leagues";
    static final String LATEST_PATH = "/events/677";
    static final String HISTORICAL_PATH = "/events/260";
    static final String LATEST_SEASON = "League 2026";
    static final String HISTORICAL_SEASON = "Komanda liqası 2025";
    static final String ROSTER_PLAYER = "Məryəm İmanova";

    static String index(String... inProgress) {
        return "<div id='center'><div class='tournament-list'>"
                + "<div class='divs-header'>BİTMİŞ LİQALAR</div>"
                + season(677, LATEST_SEASON, "Finished")
                + season(260, HISTORICAL_SEASON, "Finished")
                + "</div><div class='tournament-list'>"
                + "<div class='divs-header'>DAVAM EDƏN LİQALAR</div>"
                + String.join("", inProgress)
                + "</div></div>";
    }

    static String season(int id, String name, String status) {
        return """
                <div><a href="/events/%d"><div class="tournament-block">
                  <div class="tournament-head-info">
                    <div class="tournament-title">%s</div>
                    <div class="tournament-prize-pool"><span>Priz</span><span>3000 AZN</span></div>
                    <div class="tournament-prize-pool"><span>Status</span><span>%s</span></div>
                  </div>
                </div></a></div>
                """.formatted(id, name, status);
    }

    static String latest() {
        return standings(LATEST_SEASON, team("XƏZƏR-ŞÜA", 23, 10, 3, 75, 39, ""));
    }

    static String historical() {
        return standings(HISTORICAL_SEASON,
                team("SUPERNOVA", 15, 5, 5, 49, 41,
                        "<div class='team-rank-player'><a href='/players/74'>" + ROSTER_PLAYER + "</a></div>"
                        + "<div class='team-rank-player'>Şərmin Şirinova</div>"),
                team("FREDOMAX 666", 15, 5, 5, 46, 44,
                        "<div class='team-rank-player'><a href='/players/22'>Elçin Mustafayev</a></div>"));
    }

    static String standings(String season, String... teams) {
        return """
                <div id="center">
                  <div class="tournament-head-info"><div class="tournament-title">%s</div></div>
                  <div class="team-ranking-list">
                    <div class="rank-box"><div>Yeri</div><div>Adı</div></div>
                    %s
                  </div>
                </div>
                """.formatted(season, String.join("", teams));
    }

    private static String team(String name, int points, int wins, int losses, int matchWins, int matchLosses,
                               String players) {
        return """
                <div class="rank-box">
                  <div class="rank-position">#</div><div class="rank-name">%s</div>
                  <div class="rank-stats">
                    <div class="rank-points">%d Xal</div>
                    <div class="rank-wins">%d</div><div class="rank-loses">%d</div>
                    <div class="rank-wins">%d</div><div class="rank-loses">%d</div>
                  </div>
                  <div class="hidden-players"><div class="team-rank-players">%s</div></div>
                </div>
                """.formatted(name, points, wins, losses, matchWins, matchLosses, players);
    }
}
