package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import okhttp3.HttpUrl;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

final class LeagueGallerySource {
    record Photo(String thumbnail, String large) implements Serializable {}
    record Publication(ArrayList<Photo> preview, boolean hasGallery) implements Serializable {
        boolean hasPhotos() { return hasGallery || !preview.isEmpty(); }
    }
    record Gallery(ArrayList<Photo> photos, int loadedPages, int nextPage) implements Serializable {}

    private final WebsiteClient website;

    LeagueGallerySource(WebsiteClient website) { this.website = website; }

    Publication publication(Element page, long seasonId) {
        String path = galleryPath(seasonId);
        boolean hasGallery = page.select("#center a[href]").stream()
                .anyMatch(link -> galleryLink(link, path) != null);
        return new Publication(photos(page), hasGallery);
    }

    Gallery load(long seasonId, Publication publication, Gallery previous, boolean more) throws IOException {
        if (!publication.hasGallery()) return new Gallery(publication.preview(), 1, 0);
        var photos = new LinkedHashSet<Photo>();
        String path = galleryPath(seasonId);
        int loadedPages = 0;
        int page = 1;
        int pagesToLoad = previous == null ? 1 : previous.loadedPages();
        if (more && previous != null) {
            if (previous.nextPage() == 0) return previous;
            photos.addAll(previous.photos());
            loadedPages = previous.loadedPages();
            page = previous.nextPage();
            pagesToLoad = loadedPages + 1;
        }
        while (page != 0 && loadedPages < pagesToLoad) {
            Element document = Jsoup.parse(website.get(page == 1 ? path : path + "?page=" + page));
            var published = photos(document);
            if (published.isEmpty() && document.select("#center .no-info").stream()
                    .noneMatch(message -> message.text().startsWith("Şəkillər mövcud deyil"))) {
                throw new IOException("Missing league gallery photos");
            }
            photos.addAll(published);
            loadedPages++;
            page = nextPage(document, path, page);
        }
        return new Gallery(new ArrayList<>(photos), loadedPages, page);
    }

    private int nextPage(Element document, String path, int page) {
        int next = Integer.MAX_VALUE;
        for (Element link : document.select("#center .pagination li:not(.disabled) a[href]")) {
            HttpUrl target = galleryLink(link, path);
            String value = target == null ? null : target.queryParameter("page");
            if (value == null || !value.matches("[0-9]{1,8}")) continue;
            int candidate = Integer.parseInt(value);
            if (candidate > page) next = Math.min(next, candidate);
        }
        return next == Integer.MAX_VALUE ? 0 : next;
    }

    private HttpUrl galleryLink(Element link, String path) {
        HttpUrl target = website.websiteUrl().resolve(link.attr("href"));
        if (!website.allowed(target) || !target.encodedPath().equals(path)) return null;
        return target;
    }

    private ArrayList<Photo> photos(Element page) {
        var photos = new ArrayList<Photo>();
        for (Element row : page.select("#center > .photos-block > .photo > .gallery-div")) {
            Element image = row.selectFirst("img[src]");
            Element large = row.selectFirst(".photo-large-url-div");
            String thumbnail = image == null ? null : imagePath(image.attr("src"));
            String full = large == null || large.text().isEmpty() ? thumbnail : imagePath(large.text());
            photos.add(new Photo(thumbnail, full));
        }
        return photos;
    }

    private String imagePath(String source) {
        String allowed = website.photoUrl(source);
        if (allowed == null) return null;
        HttpUrl url = HttpUrl.get(allowed);
        return url.encodedQuery() == null ? url.encodedPath() : url.encodedPath() + "?" + url.encodedQuery();
    }

    private String galleryPath(long seasonId) { return "/images/event/" + seasonId; }
}
