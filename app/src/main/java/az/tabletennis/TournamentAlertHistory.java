package az.tabletennis;

import android.content.SharedPreferences;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Keeps delivery and the outstanding catalogue check durable in the same preference transaction. */
final class TournamentAlertHistory {
    record Delivery(long tournamentId, long completedCatalogueChecks) { }

    static final String PREFERENCES = "tournament-alerts";
    private static final String DELIVERED = "delivered-";
    private static final String OUTSTANDING = "outstanding-catalogue-ids";

    private final SharedPreferences preferences;
    private long completedCatalogueChecks;

    TournamentAlertHistory(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    boolean wasDelivered(String id) { return preferences.contains(DELIVERED + id); }

    synchronized Delivery recordDelivery(long tournamentId) {
        String id = Long.toString(tournamentId);
        Set<String> outstanding = new HashSet<>(preferences.getStringSet(OUTSTANDING, Collections.emptySet()));
        outstanding.add(id);
        boolean saved = preferences.edit().putBoolean(DELIVERED + id, true).putStringSet(OUTSTANDING, outstanding).commit();
        return saved ? new Delivery(tournamentId, completedCatalogueChecks) : null;
    }

    synchronized boolean checkCompletedSince(Delivery delivery) {
        return completedCatalogueChecks != delivery.completedCatalogueChecks();
    }

    synchronized void catalogueCheckCompleted(TournamentCatalogue catalogue) {
        reconcileCatalogue(catalogue);
        completedCatalogueChecks++;
    }

    /** Clears announcements found in the saved catalogue and reports whether any are still missing. */
    synchronized boolean reconcileCatalogue(TournamentCatalogue catalogue) {
        Set<String> stored = preferences.getStringSet(OUTSTANDING, Collections.emptySet());
        if (catalogue == null || stored.isEmpty()) return !stored.isEmpty();

        Set<String> outstanding = new HashSet<>(stored);
        if (outstanding.removeIf(id -> catalogue.contains(Long.parseLong(id))))
            preferences.edit().putStringSet(OUTSTANDING, outstanding).apply();
        return !outstanding.isEmpty();
    }
}
