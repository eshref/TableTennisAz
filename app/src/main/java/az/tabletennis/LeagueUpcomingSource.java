package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class LeagueUpcomingSource {
    private final WebsiteClient client;

    record Fixture(String date, String home, String time, String away) implements Serializable {}
    record Schedule(ArrayList<Fixture> fixtures) implements Serializable {}

    LeagueUpcomingSource(WebsiteClient client) { this.client = client; }

    Schedule load(long seasonId) throws IOException {
        var document = Jsoup.parse(client.get("/matches/upcoming/event/" + seasonId));
        var fixtures = new ArrayList<Fixture>();
        for (Element day : document.select("#center .matches-box > *")) {
            String date = text(day.selectFirst("> .divs-header"));
            for (Element row : day.select(".team-match-box")) {
                Element main = row.selectFirst("> .team-match-main");
                if (main == null) throw new IOException("Missing upcoming team fixture");
                var teams = main.select("> .col-3");
                if (teams.size() != 2 || teams.get(0).text().isEmpty() || teams.get(1).text().isEmpty())
                    throw new IOException("Missing upcoming fixture teams");
                fixtures.add(new Fixture(date, teams.get(0).text(), text(main.selectFirst("> .col-2 .center")),
                        teams.get(1).text()));
            }
        }
        if (fixtures.isEmpty() && document.selectFirst("#center .matches-box > .no-info") == null)
            throw new IOException("Missing upcoming fixture schedule");
        return new Schedule(fixtures);
    }

    private String text(Element element) { return element == null ? "" : element.text(); }
}
