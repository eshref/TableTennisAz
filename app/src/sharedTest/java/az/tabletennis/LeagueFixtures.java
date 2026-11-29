package az.tabletennis;

final class LeagueFixtures {
    static final String INDEX_PATH = "/events/leagues";
    static final String LATEST_PATH = "/events/677";
    static final String HISTORICAL_PATH = "/events/260";
    static final String LATEST_SEASON = "League 2026";
    static final String HISTORICAL_SEASON = "Komanda liqası 2025";
    static final String ROSTER_PLAYER = "Məryəm İmanova";
    static final String RESULTS_2026 = "/matches/results/event/677";
    static final String RESULTS_2025 = "/matches/results/event/260";
    static final String RESULTS_2024 = "/matches/results/event/252";
    static final String UPCOMING_2025 = "/matches/upcoming/event/260";
    static final String UPCOMING_2026 = "/matches/upcoming/event/677";
    static final String GALLERY_2025 = "/images/event/260";
    static final String FIRST_THUMBNAIL = "/uploads/514-small.jpg";
    static final String LATER_THUMBNAIL = "/uploads/423-small.jpg";
    static final String LATER_PHOTO = "/uploads/423.jpg";
    static final String UNAVAILABLE_THUMBNAIL = "/uploads/422-small.jpg";
    static final String UNAVAILABLE_PHOTO = "/uploads/422.jpg";
    static final String SEASON_2024 = "Komanda liqası 2024";
    static final String CHANNEL_2024 = "https://www.youtube.com/@bakutabletennisclub917";
    static final String VIDEO_FIXTURE_ID = "fixtureClip";
    static final String MIXED_FIXTURE = "17 Apr. 2025 · TƏHSİL 3–6 VİTTA";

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

    static String indexIncluding2024() {
        String previous = season(260, HISTORICAL_SEASON, "Finished");
        return index().replace(previous, previous + season(252, SEASON_2024, "Finished"));
    }

    static String latest() {
        return seasonPage(LATEST_SEASON, """
                        <div class="tournament-player-count"><span>Oyunçular</span><span>46</span></div>
                        <div class="tournament-start-date"><span>Başlama tarixi</span><span>12.01.2026</span></div>
                        <div class="tournament-end-date"><span>Bitmə tarixi</span><span> </span></div>
                        <div class="tournament-prize-pool"><span>Status</span><span>Finished</span></div>
                        """, """
                        <div class="no-info"><div>Şəkillər mövcud deyil.</div></div>
                        """, team("XƏZƏR-ŞÜA", 23, 10, 3, 75, 39, ""));
    }

    static String historical() {
        return seasonPage(HISTORICAL_SEASON, """
                  <div class="tournament-player-count"><span>Oyunçular</span><span>49</span></div>
                  <div class="tournament-prize-pool"><span>Priz</span><span>3000 AZN</span></div>
                  <div class="tournament-prize-pool"><span>Status</span><span>Finished</span></div>
                  <div class="tournament-start-date"><span>Başlama tarixi</span><span>09.12.2024</span></div>
                  <div class="tournament-end-date"><span>Bitmə tarixi</span><span>19.04.2025</span></div>
                  <div class="tournament-prize-pool"><span>1-ci yer prizi</span><span>1500 AZN</span></div>
                  <div class="tournament-prize-pool"><span>2-ci yer prizi</span><span>900 AZN</span></div>
                  <div class="tournament-prize-pool"><span>3-cü yer prizi</span><span>600 AZN</span></div>
                """, """
                <div class="post">
                  <div class="post-header">Haqqında</div>
                  <div class="post-body"><p>Sayca 4-cü olan bu ənənəvi yarış yeni mövsümdə də bir birindən maraqlı oyunların meydançasına çevriləcək. 50-yə yaxın idmançı - 11 komanda tərkibində, 3 ay ərzində idman ustalıqlarını artıracaq, ən güclü heyət adı uğrunda mübarizə aparacaqlar! Həvəskar və Veteran stolüstü tennisçilər icmasının fəal üzvləri tərəfindən təşkil olunan bu yarış ölkəmizdə stolüstü tennis idman növünün inkişafına verfikləri bir töhfədir.</p><p><br></p><p>&nbsp;Bu layihəni gerçəkləşdirilməsində bizə inanıb dəstək olanlara, bizimlə birgə bu yola çıxan hər bir iştirakçıya hörmət və ehtiramımızı bildiririk. Hər bir komandaya uğurlar!</p></div>
                </div>
                <div class="location-div"><div class="location">
                  <div class="location-name">Baku Table Tennis Club</div>
                  <div class="address">Bakı, Tbilisi pr. 12</div>
                </div></div>
                """ + photos(photo(514, FIRST_THUMBNAIL, "/uploads/514.jpg"))
                + "<div class='no-info'><a href='" + GALLERY_2025 + "'>Bütün şəkillər</a></div>",
                team("SUPERNOVA", 15, 5, 5, 49, 41,
                        "<div class='team-rank-player'><a href='/players/74'>" + ROSTER_PLAYER + "</a></div>"
                        + "<div class='team-rank-player'>Şərmin Şirinova</div>"),
                team("FREDOMAX 666", 15, 5, 5, 46, 44,
                        "<div class='team-rank-player'><a href='/players/22'>Elçin Mustafayev</a></div>"));
    }

    static String firstGalleryPage() {
        return galleryPage(photo(514, FIRST_THUMBNAIL, "/uploads/514.jpg"), """
                <ul class="pagination">
                  <li class="disabled"><a href="/images/event/260?page=1">1</a></li>
                  <li><a href="/images/event/260?page=2">&gt;</a></li>
                  <li><a href="/images/event/260?page=2">Son</a></li>
                </ul>
                """);
    }

    static String secondGalleryPage() {
        return galleryPage(photo(423, LATER_THUMBNAIL, LATER_PHOTO)
                + photo(422, UNAVAILABLE_THUMBNAIL, UNAVAILABLE_PHOTO), """
                <ul class="pagination">
                  <li><a href="/images/event/260?page=1">&lt;</a></li>
                  <li class="disabled"><a href="/images/event/260?page=3">&gt;</a></li>
                </ul>
                """);
    }

    private static String galleryPage(String entries, String pagination) {
        return "<div id='center'><div class='divs-header-big'>Qalereya</div>"
                + photos(entries) + pagination + "</div>";
    }

    private static String photos(String entries) {
        return "<div class='photos-block row bs-gutter-0'>" + entries + "</div>";
    }

    private static String photo(int id, String thumbnail, String large) {
        return """
                <div class="photo col-6"><div class="gallery-div">
                  <img src="%s" alt="SMALL PHOTO">
                  <div class="photo-large-url-div" style="display:none">%s</div>
                  <div class="photo-id-div" style="display:none">%d</div>
                </div></div>
                """.formatted(thumbnail, large, id);
    }

    static String standings(String season, String... teams) {
        return seasonPage(season, "", "", teams);
    }

    static String seasonWithInlinePhotos() {
        return seasonPage(SEASON_2024, """
                <div class="tournament-player-count"><span>Oyunçular</span><span>50</span></div>
                <div class="tournament-start-date"><span>Başlama tarixi</span><span>19.01.2024</span></div>
                """, photos(photo(351, "/uploads/351.jpg", "/uploads/351.jpg")),
                team("BTTC N1", 20, 10, 2, 49, 36, ""));
    }

    static String seasonWithChannel() {
        return withMedia(seasonWithInlinePhotos(), "<div data-external-media='" + CHANNEL_2024 + "'></div>");
    }

    static String seasonWithVideo(String id) {
        return withMedia(historical(), """
                <div data-external-media="&lt;iframe src=&quot;https://www.youtube.com/embed/%s?si=source&quot; title=&quot;YouTube video player&quot;&gt;&lt;/iframe&gt;"></div>
                """.formatted(id));
    }

    static String seasonWithVideos(String unavailableId) {
        return withMedia(seasonWithVideo(VIDEO_FIXTURE_ID), """
                <a href="https://www.youtube.com/watch?v=%s">Təkrar keçid</a>
                <a href="https://www.youtube.com/watch?v=%s">Mövcud olmayan video</a>
                """.formatted(VIDEO_FIXTURE_ID, unavailableId));
    }

    private static String withMedia(String season, String publication) {
        return season.replace("<div class=\"team-ranking-list\">",
                "<div class=\"youtube-box\">" + publication + "</div><div class=\"team-ranking-list\">");
    }

    private static String seasonPage(String season, String facts, String information, String... teams) {
        return """
                <div id="center">
                  <div class="tournament-block">
                    <div class="tournament-head-info"><div class="tournament-title">%s</div>%s</div>
                  </div>
                  %s
                  <div class="team-ranking-list">
                    <div class="rank-box"><div>Yeri</div><div>Adı</div></div>
                    %s
                  </div>
                </div>
                """.formatted(season, facts, information, String.join("", teams));
    }

    static String firstResults() {
        // Published team score and two representative games from the 17 Apr. fixture.
        return results(day("17 Apr. 2025", fixture("TƏHSİL", "3-6", "VİTTA",
                individual(13111, "3-1", "Qadir İbrahimov", "Marina Kuvayeva", "", ""),
                individual(13114, "0-3", "Nurlan Paşayev", "Yaşar Mövlanov", "Qadir İbrahimov", "Marina Kuvayeva"))),
                """
                <ul class="pagination">
                  <li class="disabled"><a href="/matches/results/event/260?page=1">1</a></li>
                  <li><a href="/matches/results/event/260?page=3">Son</a></li>
                  <li><a href="/matches/results/event/260?page=2">&gt;</a></li>
                </ul>
                """);
    }

    static String upcomingFixtures() {
        return upcomingPage(HISTORICAL_SEASON,
                day("19 Apr. 2025", upcomingFixture("SUPERNOVA", "14:30", "FREDOMAX 666"))
                + "<div>" + upcomingFixture("AKM", "", "EVEREST") + "</div>");
    }

    private static String upcomingFixture(String home, String time, String away) {
        return """
                <div class="team-match-box">
                  <div class="team-match-main">
                    <div class="col-3">%s</div>
                    <div class="col-2"><div class="center">%s</div></div>
                    <div class="col-3">%s</div>
                  </div>
                </div>
                """.formatted(home, time, away);
    }

    static String emptySchedule() {
        return upcomingPage(LATEST_SEASON, """
                <div class="no-info">
                  <div class="normal-shadow background-2 color-2">
                    Göstərilən kriteriyalara uyğun matçlar mövcud deyil.
                  </div>
                  <div class="margin-3"></div>
                </div>
                """);
    }

    private static String upcomingPage(String season, String body) {
        return "<div id='center'><div class='divs-header-big'>" + season + " - NÖVBƏTİ MATÇLARI</div>"
                + "<div class='matches-box'>" + body + "</div></div>";
    }

    static String latestResults() {
        return results(day("24 May. 2026", fixture("VİTTA-SUPERNOVA", "1-5", "XƏZƏR-ŞÜA")), "");
    }

    static String secondResults() {
        return results(day("25 Feb. 2025", fixture("EVEREST", "7-2", "AKM")), """
                <ul class="pagination">
                  <li><a href="/matches/results/event/260?page=1">&lt;</a></li>
                  <li><a href="/matches/results/event/260?page=3">&gt;</a></li>
                </ul>
                """);
    }

    static String thirdResults() {
        return results(day("10 Jan. 2025", fixture("ZƏFƏR", "7-2", "BİRLİK")), "");
    }

    static String scoreOnlyAndStandaloneResults() {
        // The published 2024 team score has an empty child group. Add a standalone result to exercise mixed page content.
        return results(day("28 Feb. 2024", fixture("BTTC N1", "5-4", "FAN")) + day("27 Feb. 2024", """
                <a href="/matches/24101"><div class="match-box">
                  <div class="col-3"><div>Akif Zeynalov</div></div><div class="col-2"><div class="center">3-2</div></div>
                  <div class="col-3"><div>Əzim Poladxanov</div></div>
                </div></a>
                """), "");
    }

    static String mixedFixtureMatch() {
        return matchDetails("17 Apr. 2025", HISTORICAL_SEASON, "0", "3",
                participant(23, "Nurlan Paşayev") + participant(460, "Qadir İbrahimov"),
                participant(28, "Yaşar Mövlanov") + participant(56, "Marina Kuvayeva"));
    }

    static String standaloneMatch() {
        return matchDetails("27 Feb. 2024", SEASON_2024, "3", "2",
                participant(29, "Akif Zeynalov"), participant(161, "Əzim Poladxanov"));
    }

    private static String results(String days, String pagination) {
        return "<div id='center'><div class='matches-box'></div><div class='matches-box'>"
                + days + "</div>" + pagination + "</div>";
    }

    private static String day(String date, String rows) {
        return "<div><div class='divs-header'>" + date + "</div>" + rows + "</div>";
    }

    private static String fixture(String home, String score, String away, String... matches) {
        return """
                <div class="team-match-box">
                  <div class="team-match-main">
                    <div class="col-3">%s</div><div class="col-2"><div class="center">%s</div></div><div class="col-3">%s</div>
                  </div>
                  <div class="child-matches-group" style="display: none;">%s</div>
                </div>
                """.formatted(home, score, away, String.join("", matches));
    }

    private static String individual(int id, String score, String home, String away, String partner, String opponentPartner) {
        return """
                <div class="team-matches-matches-box"><a href="/matches/%d"><div class="team-matches-match">
                  <div class="col-5"><div>%s</div><div>%s</div></div>
                  <div class="col-2"><div class="center">%s</div></div>
                  <div class="col-5"><div>%s</div><div>%s</div></div>
                </div></a></div>
                """.formatted(id, home, partner, score, away, opponentPartner);
    }

    private static String matchDetails(String date, String season, String leftScore, String rightScore,
                                       String left, String right) {
        return """
                <div id="center"><div class="match-players-box">
                  <div class="match-player-box">%s</div>
                  <div class="match-info"><div class="match-date">%s</div><div class="match-tournament">%s</div>
                    <div class="match-score"><div class="match-player-score">%s</div>-<div class="match-player-score">%s</div></div>
                  </div>
                  <div class="match-player-box">%s</div>
                </div></div>
                """.formatted(left, date, season, leftScore, rightScore, right);
    }

    private static String participant(int id, String name) {
        return "<a href='/players/" + id + "'><div class='match-player-name'>" + name + "</div></a>";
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
