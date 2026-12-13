package az.tabletennis;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class RankingsSource {
    private static final Pattern PLAYER_PATH = Pattern.compile("/players/([1-9]\\d*)/?(?:\\?scope=all)?");
    private static final Pattern POINTS = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s+Xal", Pattern.CASE_INSENSITIVE);
    private final WebsiteClient client;

    RankingsSource(WebsiteClient client) { this.client = client; }

    List<RankingSnapshot.Player> fetch() throws IOException {
        return fetchCategories("amateur", "pro");
    }

    List<RankingSnapshot.Player> fetchAmateurs() throws IOException {
        return fetchCategories("amateur");
    }

    List<RankingSnapshot.Player> fetchProfessionals() throws IOException {
        return fetchCategories("pro");
    }

    private List<RankingSnapshot.Player> fetchCategories(String... categories) throws IOException {
        Map<Long, RankingSnapshot.Player> combined = new LinkedHashMap<>();
        for (String category : categories) {
            for (RankingSnapshot.Player player : fetchCategory(category)) {
                RankingSnapshot.Player previous = combined.putIfAbsent(player.id, player);
                if (previous != null && (!previous.points.equals(player.points) || !previous.name.equals(player.name))) {
                    throw new IOException("Conflicting source player identity");
                }
            }
        }
        List<RankingSnapshot.Player> players = new ArrayList<>(combined.values());
        players.sort(Comparator.comparing((RankingSnapshot.Player p) -> p.points).reversed()
                .thenComparingLong(p -> p.id));
        return players;
    }

    private List<RankingSnapshot.Player> fetchCategory(String category) throws IOException {
        // The redesigned website defaults to players active in the last three months.
        var document = Jsoup.parse(client.get("/players?level=" + category + "&scope=all"));
        Element board = document.selectFirst("#ranking-results.ranking-board");
        Element selectedCategory = document.selectFirst("#category-filter option[selected]");
        if ((board != null && board.hasAttr("data-active-since"))
                || (selectedCategory != null && !category.equals(selectedCategory.val()))) {
            throw new IOException("Unexpected source ranking selection");
        }
        var rows = board == null ? document.select(".ranking-page-list > a") : board.children();
        if (rows.isEmpty()) throw new IOException("Missing source rankings");
        List<RankingSnapshot.Player> players = new ArrayList<>();
        for (Element row : rows) {
            Matcher identity = PLAYER_PATH.matcher(row.attr("href"));
            Element name = row.selectFirst(board == null ? ".rank-name" : ".ranking-name");
            Element points = row.selectFirst(board == null ? ".rank-points" : ".ranking-value");
            Matcher numericPoints = POINTS.matcher(points == null ? "" : points.text());
            if (!identity.matches() || name == null || name.text().trim().isEmpty() || !numericPoints.matches()) {
                throw new IOException("Unusable source ranking row");
            }
            try {
                Element photo = row.selectFirst("img[src]");
                players.add(new RankingSnapshot.Player(Long.parseLong(identity.group(1)),
                        name.text(), new BigDecimal(numericPoints.group(1)),
                        photo == null ? null : client.photoUrl(photo.attr("src"))));
            } catch (NumberFormatException invalidNumber) {
                throw new IOException("Invalid source ranking number", invalidNumber);
            }
        }
        return players;
    }
}
