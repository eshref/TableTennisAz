package az.tabletennis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TournamentGroups {
    record Option(String letter, List<MatchSummary> matches) {}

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
        var namedGroups = new LinkedHashMap<List<String>, Option>();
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

    private static Map<String, List<String>> inferGroups(Iterable<MatchSummary> matches) {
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

        var memberships = new HashMap<String, List<String>>();
        var visited = new HashSet<String>();
        for (String player : opponents.keySet()) {
            if (!visited.add(player)) continue;
            var component = new ArrayList<String>();
            component.add(player);
            for (int i = 0; i < component.size(); i++) {
                var playerOpponents = opponents.get(component.get(i));
                for (String opponent : playerOpponents) {
                    // A shared opponent corroborates the pairing. A lone connection cannot merge two groups.
                    if (!visited.contains(opponent) && !Collections.disjoint(playerOpponents, opponents.get(opponent))) {
                        visited.add(opponent);
                        component.add(opponent);
                    }
                }
            }
            if (component.size() >= 3) {
                for (String entrant : component) memberships.put(entrant, component);
            }
        }
        return memberships;
    }

    private static String letter(int index) {
        StringBuilder label = new StringBuilder();
        for (int number = index + 1; number > 0; number = (number - 1) / 26) {
            label.append((char) ('A' + (number - 1) % 26));
        }
        return label.reverse().toString();
    }
}
