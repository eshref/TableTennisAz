package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

final class LeagueAboutSource {
    private static final Pattern PLACEMENT = Pattern.compile("(?iu)^([0-9]+-\\p{L}+ yer) prizi$");
    private static final Pattern ARTICLE_LINK =
            Pattern.compile("(?i)^(?:https://(?:www\\.)?tabletennis\\.az)?(/posts/[1-9][0-9]*/?)$");
    private static final Safelist DESCRIPTION_TAGS = Safelist.basic().removeTags("a")
            .addTags("div", "h1", "h2", "h3", "h4", "h5", "h6");
    private final WebsiteClient website;

    record PlacementPrize(String place, String amount) implements Serializable {}
    record Information(String start, String end, String playerCount, String totalPrize,
                       ArrayList<PlacementPrize> placementPrizes, String descriptionHtml,
                       String venue, String address, LeagueGallerySource.Publication photos) implements Serializable {}
    record Snapshot(Information information, ArrayList<LeagueMedia> media) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    LeagueAboutSource(WebsiteClient website) { this.website = website; }

    Snapshot load(long seasonId) throws IOException {
        var page = Jsoup.parse(website.get("/events/" + seasonId));
        Element header = page.selectFirst("#center > .tournament-block > .tournament-head-info");
        if (text(header, "> .tournament-title").isEmpty()) throw new IOException("Missing league information");

        var prizes = new ArrayList<PlacementPrize>();
        String totalPrize = "";
        for (Element row : header.select("> .tournament-prize-pool")) {
            String label = text(row, "> span:first-child");
            String amount = text(row, "> span:nth-child(2)");
            if (amount.isEmpty()) continue;
            if (label.equalsIgnoreCase("Priz")) {
                totalPrize = amount;
            } else {
                var place = PLACEMENT.matcher(label);
                if (place.matches()) prizes.add(new PlacementPrize(place.group(1), amount));
            }
        }

        Element description = page.selectFirst("#center > .post:has(> .post-header:matchesOwn((?iu)^Haqqında$)) > .post-body");
        Element venue = page.selectFirst("#center > .location-div > .location");
        var information = new Information(text(header, "> .tournament-start-date > span:nth-child(2)"),
                text(header, "> .tournament-end-date > span:nth-child(2)"),
                text(header, "> .tournament-player-count > span:nth-child(2)"),
                totalPrize, prizes, descriptionHtml(description), text(venue, "> .location-name"),
                text(venue, "> .address"), new LeagueGallerySource(website).publication(page, seasonId));
        return new Snapshot(information, LeagueMedia.publishedOn(page));
    }

    private String descriptionHtml(Element description) throws IOException {
        if (description == null || description.text().isEmpty()) return "";
        var links = description.select("a[href]");
        // Older seasons can publish their regulations article as the entire description.
        if (links.size() == 1 && description.text().equals(links.get(0).text())) {
            var article = ARTICLE_LINK.matcher(links.get(0).attr("href"));
            if (article.matches()) description = loadArticle(article.group(1));
        }
        return Jsoup.clean(description.html(), DESCRIPTION_TAGS);
    }

    private Element loadArticle(String path) throws IOException {
        var page = Jsoup.parse(website.get(path));
        Element article = page.selectFirst("#center > .post");
        if (article == null || article.text().isEmpty()) throw new IOException("Missing league regulations");
        String title = text(page, "#center > .divs-header-big");
        if (!title.isEmpty()) article.prependElement("h3").text(title);
        return article;
    }

    private String text(Element parent, String selector) {
        Element element = parent == null ? null : parent.selectFirst(selector);
        return element == null ? "" : element.text();
    }
}
