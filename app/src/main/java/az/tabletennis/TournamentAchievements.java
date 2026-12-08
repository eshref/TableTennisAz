package az.tabletennis;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;

final class TournamentAchievements implements Serializable {
    private static final long serialVersionUID = 1L;

    record Entry(long eventId, String name, TournamentCatalogue.Medal medal, LocalDate date,
                 List<String> pair) implements Serializable {
        private static final long serialVersionUID = 1L;

        Entry(long eventId, String name, TournamentCatalogue.Medal medal, LocalDate date) {
            this(eventId, name, medal, date, null);
        }
    }

    static TournamentAchievements forPlayingSeasons(TournamentCatalogue catalogue, long playerId) {
        if (catalogue == null) return null;
        var entries = new ArrayList<Entry>();
        for (var format : TournamentCatalogue.Format.values()) {
            for (var tournament : catalogue.entries(format)) {
                if (tournament.end == null) continue;
                for (var placement : tournament.podium().entrySet()) {
                    var medalists = placement.getValue();
                    if (medalists.stream().noneMatch(player -> player.id == playerId)) continue;
                    List<String> pair = null;
                    if (format == TournamentCatalogue.Format.DOUBLES) {
                        pair = new ArrayList<>(2);
                        for (var medalist : medalists) pair.add(medalist.name);
                    }
                    entries.add(new Entry(tournament.id, tournament.name, placement.getKey(), tournament.end, pair));
                }
            }
        }
        entries.sort(Comparator.comparingInt((Entry entry) -> entry.medal().place)
                .thenComparing(Entry::date, Comparator.reverseOrder()).thenComparingLong(Entry::eventId));
        return new TournamentAchievements(entries, false, catalogue.sourceObservedAt);
    }

    TournamentAchievements forSeason(int year) {
        return new TournamentAchievements(entries.stream().filter(entry -> entry.date().getYear() == year)
                .collect(Collectors.toList()), incomplete, sourceObservedAt);
    }

    final List<Entry> entries;
    final boolean incomplete;
    final long sourceObservedAt;

    TournamentAchievements(List<Entry> entries, boolean incomplete) {
        this(entries, incomplete, 0);
    }

    private TournamentAchievements(List<Entry> entries, boolean incomplete, long sourceObservedAt) {
        this.entries = new ArrayList<>(entries);
        this.incomplete = incomplete;
        this.sourceObservedAt = sourceObservedAt;
    }

    static TournamentAchievements forPair(DoublesPair pair, PairMedals published, TournamentCatalogue catalogue) {
        var entries = new ArrayList<Entry>();
        if (published != null && Integer.valueOf(0).equals(published.gold)
                && Integer.valueOf(0).equals(published.silver) && Integer.valueOf(0).equals(published.bronze)) {
            return new TournamentAchievements(entries, false);
        }

        var counts = new EnumMap<TournamentCatalogue.Medal, Integer>(TournamentCatalogue.Medal.class);
        if (catalogue != null) {
            // The catalogue preserves publication order among tournaments with the same end date.
            for (var tournament : catalogue.entries(TournamentCatalogue.Format.DOUBLES)) {
                for (var placement : tournament.podium().entrySet()) {
                    var medalists = placement.getValue();
                    if (!pair.hasSamePlayers(medalists.get(0).id, medalists.get(1).id)) continue;
                    var medal = placement.getKey();
                    entries.add(new Entry(tournament.id, tournament.name, medal, tournament.end));
                    counts.merge(medal, 1, Integer::sum);
                }
            }
        }
        boolean incomplete = published != null && (
                missing(published.gold, counts.getOrDefault(TournamentCatalogue.Medal.GOLD, 0))
                || missing(published.silver, counts.getOrDefault(TournamentCatalogue.Medal.SILVER, 0))
                || missing(published.bronze, counts.getOrDefault(TournamentCatalogue.Medal.BRONZE, 0)));
        return entries.isEmpty() && !incomplete ? null : new TournamentAchievements(entries, incomplete);
    }

    private static boolean missing(Integer published, int verified) {
        return published != null && published > verified;
    }

    TournamentAchievements withSinglesDates(TournamentCatalogue catalogue) {
        if (catalogue == null || entries.isEmpty()) return this;
        var dates = new HashMap<Long, LocalDate>();
        for (var tournament : catalogue.entries(TournamentCatalogue.Format.SINGLES)) {
            dates.put(tournament.id, tournament.end);
        }
        var dated = new ArrayList<Entry>();
        for (Entry entry : entries) {
            dated.add(new Entry(entry.eventId(), entry.name(), entry.medal(), dates.get(entry.eventId())));
        }
        dated.sort(Comparator.comparing(Entry::date, Comparator.nullsLast(Comparator.reverseOrder())));
        return new TournamentAchievements(dated, incomplete);
    }
}
