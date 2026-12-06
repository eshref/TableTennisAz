package az.tabletennis;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

final class TournamentAchievements implements Serializable {
    private static final long serialVersionUID = 1L;

    record Entry(long eventId, String name, TournamentCatalogue.Medal medal, LocalDate date) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    final List<Entry> entries;
    final boolean incomplete;

    TournamentAchievements(List<Entry> entries, boolean incomplete) {
        this.entries = new ArrayList<>(entries);
        this.incomplete = incomplete;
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
