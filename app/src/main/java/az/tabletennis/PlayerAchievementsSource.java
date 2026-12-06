package az.tabletennis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

final class PlayerAchievementsSource {
    private static final Pattern EVENT_LINK = Pattern.compile("/events/([1-9][0-9]*)/?");

    private PlayerAchievementsSource() { }

    record Load(TournamentAchievements achievements, boolean retryOnOpen) { }

    static Load read(Document page, TournamentAchievements previous) {
        Element total = page.selectFirst("#center .player-block .trophies-count .list-right");
        Integer publishedCount = total == null ? null : nonNegativeInteger(total.text());

        Element list = null;
        for (Element heading : page.select("#center > .divs-header-big")) {
            if (heading.text().equalsIgnoreCase("NAİLİYYƏTLƏR")) {
                list = heading.nextElementSibling();
                break;
            }
        }
        if (list == null && publishedCount != null && publishedCount > 0) {
            List<TournamentAchievements.Entry> saved = previous == null ? Collections.emptyList() : previous.entries;
            return new Load(new TournamentAchievements(saved, publishedCount > saved.size()), true);
        }
        var entries = new ArrayList<TournamentAchievements.Entry>();
        var seen = new HashSet<Long>();
        if (list != null) {
            for (Element link : list.select("a[href]:has(.tournament-title)")) {
                TournamentAchievements.Entry entry = readEntry(link);
                if (entry != null && seen.add(entry.eventId())) entries.add(entry);
            }
        }
        if (entries.isEmpty() && publishedCount == null) {
            Element empty = list == null ? null : list.selectFirst(".no-info");
            if (empty == null || !empty.text().equals("Oyunçunun hələlik heç bir nailiyyəti sistemdə yoxdur."))
                return new Load(previous, previous != null);
        }
        return new Load(new TournamentAchievements(entries, publishedCount != null && publishedCount > entries.size()), false);
    }

    private static TournamentAchievements.Entry readEntry(Element link) {
        var identity = EVENT_LINK.matcher(link.attr("href"));
        Element title = link.selectFirst(".tournament-title");
        if (!identity.matches() || title == null || title.text().isEmpty()) return null;
        long id;
        try {
            id = Long.parseLong(identity.group(1));
        } catch (NumberFormatException invalidId) {
            return null;
        }
        for (Element place : link.select(".tournament-start-date span")) {
            TournamentCatalogue.Medal medal = switch (place.text()) {
                case "1-ci yer" -> TournamentCatalogue.Medal.GOLD;
                case "2-ci yer" -> TournamentCatalogue.Medal.SILVER;
                case "3-cü yer" -> TournamentCatalogue.Medal.BRONZE;
                default -> null;
            };
            if (medal != null) return new TournamentAchievements.Entry(id, title.text(), medal, null);
        }
        return null;
    }

    private static Integer nonNegativeInteger(String text) {
        try {
            int value = Integer.parseInt(text);
            return value < 0 ? null : value;
        } catch (NumberFormatException invalidCount) {
            return null;
        }
    }
}
