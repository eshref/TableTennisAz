package az.tabletennis;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.regex.Pattern;
import okhttp3.HttpUrl;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

record LeagueMedia(Kind kind, String target) implements Serializable {
    enum Kind { CHANNEL, VIDEO }

    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern CHANNEL = Pattern.compile("/(?:@[^/]+|(?:channel|c|user)/[^/]+)(?:/.*)?");

    static ArrayList<LeagueMedia> publishedOn(Document page) {
        var media = new LinkedHashSet<LeagueMedia>();
        for (var element : page.select("#center > .youtube-box").select("[data-external-media], iframe[src], a[href]")) {
            String value = switch (element.tagName()) {
                case "iframe" -> element.attr("src");
                case "a" -> element.attr("href");
                default -> element.attr("data-external-media");
            };
            if (value.startsWith("<")) {
                var iframe = Jsoup.parseBodyFragment(value).selectFirst("iframe[src]");
                if (iframe == null) continue;
                value = iframe.attr("src");
            }
            LeagueMedia item = fromUrl(value);
            if (item != null) media.add(item);
        }
        return new ArrayList<>(media);
    }

    private static LeagueMedia fromUrl(String value) {
        HttpUrl url = HttpUrl.parse(value);
        if (url == null || !url.isHttps() || url.port() != 443
                || !url.username().isEmpty() || !url.password().isEmpty()) return null;
        if (url.host().equals("youtu.be")) return video(url.pathSegments().get(0));
        if (!isYouTube(url.host())) return null;
        if (url.encodedPath().equals("/watch")) return video(url.queryParameter("v"));
        var segments = url.pathSegments();
        switch (segments.get(0)) {
            case "embed", "shorts", "live" -> {
                return video(segments.size() > 1 ? segments.get(1) : null);
            }
            default -> {
                return CHANNEL.matcher(url.encodedPath()).matches() ? new LeagueMedia(Kind.CHANNEL, url.toString()) : null;
            }
        }
    }

    private static boolean isYouTube(String host) {
        return switch (host) {
            case "www.youtube.com", "youtube.com", "m.youtube.com", "www.youtube-nocookie.com", "youtube-nocookie.com" -> true;
            default -> false;
        };
    }

    private static LeagueMedia video(String id) {
        return new LeagueMedia(Kind.VIDEO, id != null && VIDEO_ID.matcher(id).matches() ? id : "");
    }

    boolean canPlay() { return VIDEO_ID.matcher(target).matches(); }
}
