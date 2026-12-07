package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import okhttp3.HttpUrl;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class HeadToHeadSearch {
    private static final Locale AZERBAIJANI = Locale.forLanguageTag("az");
    private static final Pattern PLAYER_PATH = Pattern.compile("/players/([1-9][0-9]*)/?");
    private final WebsiteClient client;

    HeadToHeadSearch(WebsiteClient client) {
        this.client = client;
    }

    record Player(long id, String name) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    record Suggestion(Player player, String photoUrl) {
        boolean hasNamesake(List<Suggestion> suggestions) {
            return suggestions.stream().map(Suggestion::player)
                    .anyMatch(other -> other.id() != player.id() && other.name().equals(player.name()));
        }
    }

    enum Winner { FIRST, SECOND, NONE }

    record Meeting(MatchSummary match, Winner winner, Boolean firstOnPublishedLeft) implements Serializable {
        private static final long serialVersionUID = 1L;

        MatchSummary matchInSelectedOrder() {
            // Comparisons saved before pair selection may lack the source-side identity.
            if (!Boolean.FALSE.equals(firstOnPublishedLeft)) return match;
            String[] scores = match.score.split("-", 2);
            return new MatchSummary(match.id, match.right, match.left, match.date, scores[1] + "-" + scores[0],
                    match.eventId, match.eventName, match.duel, match.teamChild, match.stage, match.publishedGroupLetters());
        }

        Meeting reverseSelection() {
            Winner reversed = switch (winner) {
                case FIRST -> Winner.SECOND;
                case SECOND -> Winner.FIRST;
                case NONE -> Winner.NONE;
            };
            return new Meeting(match, reversed, firstOnPublishedLeft == null ? null : !firstOnPublishedLeft);
        }
    }

    List<Suggestion> findPlayers(String query) throws IOException {
        // The public directory matches a dotted capital İ only when sent as lowercase i.
        HttpUrl url = client.websiteUrl().newBuilder().encodedPath("/search")
                .addQueryParameter("query", normalizeName(query)).build();
        Element center = Jsoup.parse(client.get(url.toString())).selectFirst("#center");
        if (center == null) throw new IOException("Missing player directory");
        Element list = center.selectFirst(".ranking-page-list");
        if (list == null) {
            if (center.selectFirst(".no-info") != null) return Collections.emptyList();
            throw new IOException("Missing player directory");
        }

        Map<Long, Suggestion> suggestions = new LinkedHashMap<>();
        for (Element link : list.children()) {
            var identity = PLAYER_PATH.matcher(link.attr("href"));
            Element name = link.selectFirst(".rank-name");
            if (!identity.matches() || name == null || name.text().isEmpty()) throw new IOException("Unusable player suggestion");
            try {
                long id = Long.parseLong(identity.group(1));
                Element photo = link.selectFirst(".rank-picture img[src]");
                String photoUrl = photo == null ? null : client.photoUrl(photo.attr("src"));
                suggestions.putIfAbsent(id, new Suggestion(new Player(id, name.text()), photoUrl));
            } catch (NumberFormatException failure) {
                throw new IOException("Unusable player identity", failure);
            }
        }
        return new ArrayList<>(suggestions.values());
    }

    static String normalizeName(String name) { return name.toLowerCase(AZERBAIJANI); }

    static List<Long> profileIds(List<Player> players) {
        return players.stream().map(Player::id).sorted().collect(Collectors.toCollection(ArrayList::new));
    }

    static Winner winner(String score, boolean firstSideOnLeft) {
        // The index validates the published score before tallying wins.
        String[] scores = score.split("-", 2);
        int comparison = new BigInteger(scores[0]).compareTo(new BigInteger(scores[1]));
        if (comparison == 0) return Winner.NONE;
        return (comparison > 0) == firstSideOnLeft ? Winner.FIRST : Winner.SECOND;
    }
}
