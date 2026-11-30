package az.tabletennis;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class MatchSummary implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SOURCE_DAY = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
    final long id;
    final List<String> left;
    final List<String> right;
    final String date;
    final String score;
    final long eventId;
    final String eventName;
    final boolean duel;
    final boolean teamChild;
    final TournamentStage stage;
    private final Set<String> publishedGroupLetters;

    MatchSummary(long id, List<String> left, List<String> right, String date, String score,
                 long eventId, String eventName, boolean duel) {
        this(id, left, right, date, score, eventId, eventName, duel, false, null);
    }

    MatchSummary(long id, List<String> left, List<String> right, String date, String score,
                 long eventId, String eventName, boolean duel, boolean teamChild, TournamentStage stage) {
        this(id, left, right, date, score, eventId, eventName, duel, teamChild, stage, Collections.emptySet());
    }

    MatchSummary(long id, List<String> left, List<String> right, String date, String score,
                 long eventId, String eventName, boolean duel, boolean teamChild, TournamentStage stage,
                 Set<String> publishedGroupLetters) {
        this.id = id;
        this.left = new java.util.ArrayList<>(left);
        this.right = new java.util.ArrayList<>(right);
        this.date = date;
        this.score = score;
        this.eventId = eventId;
        this.eventName = eventName;
        this.duel = duel;
        this.teamChild = teamChild;
        this.stage = stage;
        this.publishedGroupLetters = publishedGroupLetters.isEmpty() ? null
                : Collections.unmodifiableSet(new HashSet<>(publishedGroupLetters));
    }

    Set<String> publishedGroupLetters() {
        return publishedGroupLetters == null ? Collections.emptySet() : publishedGroupLetters;
    }

    static LocalDate sourceDay(String date) { return LocalDate.parse(date.replace(".", ""), SOURCE_DAY); }

    static boolean isDuelEventName(String eventName) { return "Duello".equalsIgnoreCase(eventName); }

    String display() {
        return date + " · " + String.join(" / ", left) + " — " + String.join(" / ", right)
                + " · " + score + " · " + eventName;
    }
}
