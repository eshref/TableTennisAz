package az.tabletennis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TournamentGroups {
    record Option(String letter, List<MatchSummary> matches) {}

    private record Pairing(String first, String second) {
        static Pairing between(String first, String second) {
            return first.compareTo(second) < 0 ? new Pairing(first, second) : new Pairing(second, first);
        }
    }

    static List<Option> singles(ResultsFeed feed) {
        var groupMatches = new LinkedHashMap<Long, MatchSummary>();
        for (MatchSummary match : feed.matches) {
            if (match.stage != TournamentStage.GROUP) continue;
            if (match.left.size() != 1 || match.right.size() != 1 || match.teamChild) return List.of();
            groupMatches.put(match.id, match);
        }
        if (groupMatches.isEmpty()) return List.of();

        var unassigned = new Option(null, new ArrayList<>());
        if (feed.hasMore() || feed.groupMatchSourceOrder == null) {
            unassigned.matches().addAll(groupMatches.values());
            return List.of(unassigned);
        }

        var memberships = inferGroups(groupMatches.values());
        var namedGroups = new LinkedHashMap<Set<String>, Option>();
        var assigned = new HashMap<Long, Option>();
        for (long id : feed.groupMatchSourceOrder) {
            MatchSummary match = groupMatches.get(id);
            var group = memberships.get(match.left.get(0));
            if (group != null && group == memberships.get(match.right.get(0))) {
                var option = namedGroups.computeIfAbsent(group,
                        players -> new Option(letter(namedGroups.size()), new ArrayList<>()));
                assigned.put(id, option);
            }
        }

        // The saved feed already has the stable newest-first display order.
        for (MatchSummary match : groupMatches.values()) assigned.getOrDefault(match.id, unassigned).matches().add(match);
        var options = new ArrayList<>(namedGroups.values());
        if (!unassigned.matches().isEmpty()) options.add(unassigned);
        return options;
    }

    private static Map<String, Set<String>> inferGroups(Iterable<MatchSummary> matches) {
        // The source prints names without profile IDs. Opponents with identical names establish an identity conflict.
        var ambiguousNames = new HashSet<String>();
        for (MatchSummary match : matches) {
            if (match.left.get(0).equals(match.right.get(0))) ambiguousNames.add(match.left.get(0));
        }
        var opponents = new HashMap<String, Set<String>>();
        for (MatchSummary match : matches) {
            String left = match.left.get(0);
            String right = match.right.get(0);
            if (ambiguousNames.contains(left) || ambiguousNames.contains(right)) continue;
            opponents.computeIfAbsent(left, player -> new HashSet<>()).add(right);
            opponents.computeIfAbsent(right, player -> new HashSet<>()).add(left);
        }

        while (true) {
            var memberships = new HashMap<String, Set<String>>();
            var sharedNames = new HashSet<String>();
            for (Set<String> group : corroboratedGroups(opponents)) {
                for (String player : group) {
                    if (memberships.put(player, group) != null) sharedNames.add(player);
                }
            }
            if (sharedNames.isEmpty()) return memberships;

            // A name shared by otherwise independent groups could belong to two different players.
            // Remove it from the evidence and keep any groups that the remaining pairings establish.
            opponents.keySet().removeAll(sharedNames);
            for (Set<String> remaining : opponents.values()) remaining.removeAll(sharedNames);
        }
    }

    private static List<Set<String>> corroboratedGroups(Map<String, Set<String>> opponents) {
        var groups = new ArrayList<Set<String>>();
        var visited = new HashSet<Pairing>();
        for (var entrant : opponents.entrySet()) {
            for (String opponent : entrant.getValue()) {
                Pairing first = Pairing.between(entrant.getKey(), opponent);
                if (!visited.add(first)) continue;

                // Follow three-player round robins that share a pairing, so one name or stray match cannot join groups.
                var pairings = new ArrayList<>(List.of(first));
                var players = new HashSet<>(List.of(first.first(), first.second()));
                for (int i = 0; i < pairings.size(); i++) {
                    Pairing pairing = pairings.get(i);
                    for (String common : opponents.get(pairing.first())) {
                        if (!opponents.get(pairing.second()).contains(common)) continue;
                        players.add(common);
                        Pairing left = Pairing.between(pairing.first(), common);
                        Pairing right = Pairing.between(pairing.second(), common);
                        if (visited.add(left)) pairings.add(left);
                        if (visited.add(right)) pairings.add(right);
                    }
                }
                if (players.size() >= 3) groups.add(players);
            }
        }
        return groups;
    }

    private static String letter(int index) {
        StringBuilder label = new StringBuilder();
        for (int number = index + 1; number > 0; number = (number - 1) / 26) {
            label.append((char) ('A' + (number - 1) % 26));
        }
        return label.reverse().toString();
    }
}
