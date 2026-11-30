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

    static List<Option> singles(ResultsFeed feed) {
        var groupMatches = new LinkedHashMap<Long, MatchSummary>();
        for (MatchSummary match : feed.matches) {
            if (match.stage != TournamentStage.GROUP) continue;
            if (match.left.size() != 1 || match.right.size() != 1 || match.teamChild) return List.of();
            groupMatches.put(match.id, match);
        }
        if (groupMatches.isEmpty()) return List.of();

        var unassigned = new Option(null, new ArrayList<>());
        if (feed.hasMore()) {
            unassigned.matches().addAll(groupMatches.values());
            return List.of(unassigned);
        }

        // Results publish the players' names and the Play-in stage. Build the group evidence across all pages.
        var opponents = new HashMap<String, Set<String>>();
        for (MatchSummary match : groupMatches.values()) {
            String left = match.left.get(0);
            String right = match.right.get(0);
            if (left.equals(right)) continue;
            opponents.computeIfAbsent(left, player -> new HashSet<>()).add(right);
            opponents.computeIfAbsent(right, player -> new HashSet<>()).add(left);
        }

        var options = new ArrayList<Option>();
        var membership = new HashMap<String, Option>();
        var visited = new HashSet<String>();
        var sourceOrder = feed.groupMatchSourceOrder == null ? groupMatches.keySet() : feed.groupMatchSourceOrder;
        for (long id : sourceOrder) {
            MatchSummary match = groupMatches.get(id);
            String player = match.left.get(0);
            if (player.equals(match.right.get(0)) || !visited.add(player)) continue;
            var component = new ArrayList<String>();
            component.add(player);
            for (int i = 0; i < component.size(); i++) {
                for (String opponent : opponents.get(component.get(i))) {
                    if (visited.add(opponent)) component.add(opponent);
                }
            }

            // Isolated pairings and weak links between groups do not establish a round-robin group.
            int requiredOpponents = Math.max(2, component.size() - 2);
            if (component.stream().allMatch(entrant -> opponents.get(entrant).size() >= requiredOpponents)) {
                var option = new Option(letter(options.size()), new ArrayList<>());
                options.add(option);
                for (String entrant : component) membership.put(entrant, option);
            }
        }

        // The saved feed already has the stable newest-first display order.
        for (MatchSummary match : groupMatches.values()) {
            String player = match.left.get(0);
            Option option = player.equals(match.right.get(0)) ? unassigned : membership.getOrDefault(player, unassigned);
            option.matches().add(match);
        }
        if (!unassigned.matches().isEmpty()) options.add(unassigned);
        return options;
    }

    private static String letter(int index) {
        StringBuilder label = new StringBuilder();
        for (int number = index + 1; number > 0; number = (number - 1) / 26) {
            label.append((char) ('A' + (number - 1) % 26));
        }
        return label.reverse().toString();
    }
}
