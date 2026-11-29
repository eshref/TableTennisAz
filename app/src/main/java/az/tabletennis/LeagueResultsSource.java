package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Map;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class LeagueResultsSource {
    private static final Pattern SCORE = Pattern.compile("(\\d+)\\s*-\\s*(\\d+)");
    private final WebsiteClient client;
    private final WebsiteSource website;

    sealed interface Entry extends Serializable permits TeamFixture, IndividualResult {}
    record TeamFixture(String date, String home, String away, String score,
                       ArrayList<MatchSummary> matches) implements Entry {}
    record IndividualResult(MatchSummary match) implements Entry {}
    record Results(ArrayList<Entry> entries, int loadedPages, ResultsFeed.Page next) implements Serializable {}

    LeagueResultsSource(WebsiteClient client) {
        this.client = client;
        website = new WebsiteSource(client);
    }

    Results load(EventCatalog.Event season, Results previous, boolean more) throws IOException {
        if (more && previous != null) {
            if (previous.next() == null) return previous;
            var entries = new ArrayList<>(previous.entries());
            var next = appendPage(previous.next(), entries);
            return new Results(entries, previous.loadedPages() + 1, next);
        }

        // Refresh the pages already browsed as one snapshot, following their current published links.
        var entries = new ArrayList<Entry>();
        var next = WebsiteSource.eventResultsPage(season);
        int loaded = 0;
        int pages = previous == null ? 1 : previous.loadedPages();
        while (next != null && loaded < pages) {
            next = appendPage(next, entries);
            loaded++;
        }
        if (entries.isEmpty() && previous != null && !previous.entries().isEmpty())
            throw new IOException("Previously published league results are missing");
        return new Results(entries, loaded, next);
    }

    private ResultsFeed.Page appendPage(ResultsFeed.Page page, ArrayList<Entry> entries) throws IOException {
        var document = Jsoup.parse(client.get(page.path));
        var matches = website.resultRows(document, page.eventId, page.eventName, page.duel);
        for (Element day : document.select("#center .matches-box > *")) {
            for (Element row : day.select(".team-match-box, a[href] > .match-box")) {
                if (row.hasClass("team-match-box")) {
                    entries.add(fixture(day, row, matches));
                } else if (row.closest(".team-match-box") == null) {
                    entries.add(new IndividualResult(matches.get(row)));
                }
            }
        }
        return website.nextResultPage(document, page);
    }

    private TeamFixture fixture(Element day, Element row, Map<Element, MatchSummary> matches) throws IOException {
        Element main = row.selectFirst("> .team-match-main");
        if (main == null) throw new IOException("Missing league team score");
        var teams = main.select("> .col-3");
        var score = SCORE.matcher(requiredText(main.selectFirst("> .col-2 .center")));
        if (teams.size() != 2 || !score.matches()) throw new IOException("Unusable league team score");
        var games = new ArrayList<MatchSummary>();
        for (Element match : row.select("a[href] > .team-matches-match, a[href] > .match-box")) {
            games.add(matches.get(match));
        }
        return new TeamFixture(requiredText(day.selectFirst(".divs-header")), requiredText(teams.get(0)),
                requiredText(teams.get(1)), score.group(1) + "–" + score.group(2), games);
    }

    private String requiredText(Element element) throws IOException {
        if (element == null || element.text().isEmpty()) throw new IOException("Missing league result text");
        return element.text();
    }
}
