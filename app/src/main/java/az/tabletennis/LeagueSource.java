package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class LeagueSource {
    private static final Pattern EVENT_LINK = Pattern.compile("/events/([1-9][0-9]*)/?");
    private static final Pattern PLAYER_LINK = Pattern.compile("/players/([1-9][0-9]*)/?");
    private final WebsiteClient website;

    record Season(long id, String name, String status) implements Serializable {
        boolean inProgress() {
            return switch (status.toLowerCase(Locale.ROOT)) {
                case "in progress", "in-progress", "ongoing", "davam edir" -> true;
                default -> false;
            };
        }

        boolean finished() {
            return "Finished".equalsIgnoreCase(status) || "Bitmiş".equalsIgnoreCase(status);
        }
    }

    record Player(long id, String name) implements Serializable {}
    record Team(String name, int points, int fixtureWins, int fixtureLosses, int matchWins, int matchLosses,
                ArrayList<Player> roster) implements Serializable {}
    record Standings(ArrayList<Team> teams, long updatedAt) implements Serializable {}

    LeagueSource(WebsiteClient website) { this.website = website; }

    ArrayList<Season> seasons() throws IOException {
        var page = Jsoup.parse(website.get("/events/leagues"));
        var seasons = new LinkedHashMap<Long, Season>();
        for (Element link : page.select("#center .tournament-list a[href]:has(.tournament-title)")) {
            long id = sourceId(EVENT_LINK, link.attr("href"));
            String name = requiredText(link.selectFirst(".tournament-title"));
            String status = requiredText(link.selectFirst(".tournament-head-info span:matchesOwn((?i)^Status$) + span"));
            if (id == 0) throw new IOException("Unusable league season link");
            seasons.putIfAbsent(id, new Season(id, name, status));
        }
        if (seasons.isEmpty()) throw new IOException("Missing league seasons");
        return new ArrayList<>(seasons.values());
    }

    ArrayList<Team> standings(Season season) throws IOException {
        var page = Jsoup.parse(website.get("/events/" + season.id()));
        Element table = page.selectFirst("#center .team-ranking-list");
        if (table == null) {
            if (season.inProgress() && page.selectFirst("#center .tournament-head-info .tournament-title") != null)
                return new ArrayList<>();
            throw new IOException("Missing league standings");
        }
        var teams = new ArrayList<Team>();
        for (Element row : table.children()) {
            if (row.hasClass("rank-box") && row.selectFirst(".rank-position, .rank-name, .rank-stats") != null)
                teams.add(team(row));
        }
        if (teams.isEmpty() && !season.inProgress()) throw new IOException("Missing league teams");
        return teams;
    }

    private Team team(Element row) throws IOException {
        String name = requiredText(row.selectFirst(".rank-name"));
        Element stats = row.selectFirst(".rank-stats");
        if (stats == null) throw new IOException("Missing standings statistics");
        var wins = stats.select(".rank-wins");
        var losses = stats.select(".rank-loses");
        if (wins.size() != 2 || losses.size() != 2) throw new IOException("Unusable standings statistics");
        var roster = new ArrayList<Player>();
        for (Element member : row.select(".team-rank-player")) {
            String playerName = requiredText(member);
            Element link = member.selectFirst("a[href]");
            long id = link == null ? 0 : sourceId(PLAYER_LINK, link.attr("href"));
            roster.add(new Player(id, playerName));
        }
        return new Team(name, number(stats.selectFirst(".rank-points")), number(wins.get(0)), number(losses.get(0)),
                number(wins.get(1)), number(losses.get(1)), roster);
    }

    private long sourceId(Pattern pattern, String link) throws IOException {
        var identity = pattern.matcher(link);
        if (!identity.matches()) return 0;
        try {
            return Long.parseLong(identity.group(1));
        } catch (NumberFormatException invalid) {
            throw new IOException("Unusable league source identity", invalid);
        }
    }

    private String requiredText(Element element) throws IOException {
        if (element == null || element.text().isEmpty()) throw new IOException("Missing league text");
        return element.text();
    }

    private int number(Element element) throws IOException {
        try {
            int value = Integer.parseInt(requiredText(element).replaceFirst("(?i)\\s+xal$", ""));
            if (value < 0) throw new NumberFormatException("Negative standings statistic");
            return value;
        } catch (NumberFormatException invalid) {
            throw new IOException("Unusable standings statistic", invalid);
        }
    }
}
