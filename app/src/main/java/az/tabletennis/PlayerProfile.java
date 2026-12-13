package az.tabletennis;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

final class PlayerProfile implements Serializable {
    private static final long serialVersionUID = 2L;
    final long id;
    final String name;
    // Older saved profiles contain an Integer under this field name.
    private final Number points;
    final List<MatchSummary> history;
    final List<String> historyPages;
    final String nextHistoryPage;
    final String photoUrl;
    final Integer amateurPosition;
    final TournamentAchievements achievements;
    final boolean achievementsRetryOnOpen;

    PlayerProfile(long id, String name, Integer points, List<MatchSummary> history, List<String> historyPages, String nextHistoryPage) {
        this(id, name, points, history, historyPages, nextHistoryPage, null, null);
    }

    PlayerProfile(long id, String name, Integer points, List<MatchSummary> history, List<String> historyPages,
                  String nextHistoryPage, String photoUrl, Integer amateurPosition) {
        this(id, name, points, history, historyPages, nextHistoryPage, photoUrl, amateurPosition, null);
    }

    PlayerProfile(long id, String name, Integer points, List<MatchSummary> history, List<String> historyPages,
                  String nextHistoryPage, String photoUrl, Integer amateurPosition, TournamentAchievements achievements) {
        this(id, name, points, history, historyPages, nextHistoryPage, photoUrl, amateurPosition, achievements, false);
    }

    PlayerProfile(long id, String name, Number points, List<MatchSummary> history, List<String> historyPages,
                  String nextHistoryPage, String photoUrl, Integer amateurPosition, TournamentAchievements achievements,
                  boolean achievementsRetryOnOpen) {
        this.id = id;
        this.name = name;
        this.points = points;
        this.history = new java.util.ArrayList<>(history);
        this.historyPages = new java.util.ArrayList<>(historyPages);
        this.nextHistoryPage = nextHistoryPage;
        this.photoUrl = photoUrl;
        this.amateurPosition = amateurPosition;
        this.achievements = achievements;
        this.achievementsRetryOnOpen = achievementsRetryOnOpen;
    }

    BigDecimal rating() {
        if (points instanceof BigDecimal rating) return rating;
        return points == null ? null : BigDecimal.valueOf(points.longValue());
    }
}
