package az.tabletennis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class TournamentGroups {
    record Option(String letter, List<MatchSummary> matches) {}

    private record Entrant(String first, String partner) {
        static Entrant from(List<String> names) {
            String first = names.get(0);
            if (names.size() == 1) return new Entrant(first, null);
            String second = names.get(1);
            return first.compareTo(second) <= 0 ? new Entrant(first, second) : new Entrant(second, first);
        }
    }

    private record Pairing(Entrant left, Entrant right) {
        private static final Comparator<Entrant> ENTRANT_ORDER = Comparator.comparing(Entrant::first)
                .thenComparing(Entrant::partner, Comparator.nullsFirst(Comparator.naturalOrder()));

        static Pairing between(Entrant left, Entrant right) {
            return ENTRANT_ORDER.compare(left, right) <= 0 ? new Pairing(left, right) : new Pairing(right, left);
        }
    }

    static List<Option> from(ResultsFeed feed) {
        var groupMatches = new LinkedHashMap<Long, MatchSummary>();
        int playersPerSide = 0;
        for (MatchSummary match : feed.matches) {
            if (match.stage != TournamentStage.GROUP) continue;
            if (playersPerSide == 0) playersPerSide = match.left.size();
            if (match.teamChild || playersPerSide < 1 || playersPerSide > 2
                    || match.left.size() != playersPerSide || match.right.size() != playersPerSide) return Collections.emptyList();
            groupMatches.put(match.id, match);
        }
        if (groupMatches.isEmpty()) return Collections.emptyList();

        var letters = new HashMap<Long, String>();
        for (MatchSummary match : groupMatches.values()) {
            var published = match.publishedGroupLetters();
            if (published.size() == 1) letters.put(match.id, published.iterator().next());
        }
        if (!feed.hasMore() && feed.groupMatchSourceOrder != null) {
            inferLetters(groupMatches, feed.groupMatchSourceOrder, letters);
        }

        var unassigned = new Option(null, new ArrayList<>());
        var namedGroups = new TreeMap<String, Option>(
                Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        // The saved feed already has the stable newest-first display order.
        for (MatchSummary match : groupMatches.values()) {
            String label = letters.get(match.id);
            var option = label == null ? unassigned
                    : namedGroups.computeIfAbsent(label, key -> new Option(key, new ArrayList<>()));
            option.matches().add(match);
        }
        var options = new ArrayList<>(namedGroups.values());
        if (!unassigned.matches().isEmpty()) options.add(unassigned);
        return options;
    }

    private static void inferLetters(Map<Long, MatchSummary> groupMatches, List<Long> sourceOrder, Map<Long, String> letters) {
        var pairings = new HashMap<Long, Pairing>();
        var publishedMemberships = new HashMap<Entrant, Set<String>>();
        // The source prints names without profile IDs. Opponents with identical names establish an identity conflict.
        var ambiguousEntrants = new HashSet<Entrant>();
        for (MatchSummary match : groupMatches.values()) {
            var pairing = new Pairing(Entrant.from(match.left), Entrant.from(match.right));
            if (pairing.left().equals(pairing.right())) ambiguousEntrants.add(pairing.left());
            // Some results repeat across pages with conflicting labels.
            if (match.publishedGroupLetters().size() > 1) continue;
            pairings.put(match.id, pairing);
            String publishedLetter = letters.get(match.id);
            if (publishedLetter == null) continue;
            publishedMemberships.computeIfAbsent(pairing.left(), entrant -> new HashSet<>()).add(publishedLetter);
            publishedMemberships.computeIfAbsent(pairing.right(), entrant -> new HashSet<>()).add(publishedLetter);
        }
        publishedMemberships.keySet().removeAll(ambiguousEntrants);

        var memberships = inferGroups(pairings.values(), publishedMemberships, ambiguousEntrants);
        var groupEvidence = new HashMap<Set<Entrant>, Set<String>>();
        var inferredLetters = new HashMap<Set<Entrant>, String>();
        var reservedLetters = new HashSet<>(letters.values());
        int nextLetter = 0;
        for (long id : sourceOrder) {
            Pairing pairing = pairings.get(id);
            if (pairing == null || letters.containsKey(id)) continue;
            var leftLetters = publishedMemberships.getOrDefault(pairing.left(), Collections.emptySet());
            var rightLetters = publishedMemberships.getOrDefault(pairing.right(), Collections.emptySet());
            if (leftLetters.size() == 1 && leftLetters.equals(rightLetters)) {
                letters.put(id, leftLetters.iterator().next());
                continue;
            }
            var group = memberships.get(pairing.left());
            if (group == null || group != memberships.get(pairing.right())) continue;
            var evidence = groupEvidence.computeIfAbsent(group, members -> {
                var labels = new HashSet<String>();
                for (Entrant member : members) labels.addAll(publishedMemberships.getOrDefault(member, Collections.emptySet()));
                return labels;
            });
            if (evidence.size() > 1) continue;
            if (evidence.size() == 1) {
                letters.put(id, evidence.iterator().next());
                continue;
            }
            String label = inferredLetters.get(group);
            if (label == null) {
                do {
                    label = letter(nextLetter++);
                } while (reservedLetters.contains(label));
                inferredLetters.put(group, label);
            }
            letters.put(id, label);
        }
    }

    private static Map<Entrant, Set<Entrant>> inferGroups(Iterable<Pairing> pairings,
                                                         Map<Entrant, Set<String>> publishedMemberships,
                                                         Set<Entrant> ambiguousEntrants) {
        var opponents = new HashMap<Entrant, Set<Entrant>>();
        for (Pairing pairing : pairings) {
            Entrant left = pairing.left();
            Entrant right = pairing.right();
            if (ambiguousEntrants.contains(left) || ambiguousEntrants.contains(right)) continue;
            // A match between entrants published in different groups provides no grouping evidence.
            var leftLetters = publishedMemberships.get(left);
            var rightLetters = publishedMemberships.get(right);
            if (leftLetters != null && rightLetters != null && Collections.disjoint(leftLetters, rightLetters)) continue;
            opponents.computeIfAbsent(left, entrant -> new HashSet<>()).add(right);
            opponents.computeIfAbsent(right, entrant -> new HashSet<>()).add(left);
        }

        while (true) {
            var memberships = new HashMap<Entrant, Set<Entrant>>();
            var sharedEntrants = new HashSet<Entrant>();
            for (Set<Entrant> group : corroboratedGroups(opponents)) {
                for (Entrant entrant : group) {
                    if (memberships.put(entrant, group) != null) sharedEntrants.add(entrant);
                }
            }
            if (sharedEntrants.isEmpty()) return memberships;

            // An entrant shared by otherwise independent groups has unclear membership.
            // Remove it from the evidence and keep any groups that the remaining pairings establish.
            opponents.keySet().removeAll(sharedEntrants);
            for (Set<Entrant> remaining : opponents.values()) remaining.removeAll(sharedEntrants);
        }
    }

    private static List<Set<Entrant>> corroboratedGroups(Map<Entrant, Set<Entrant>> opponents) {
        var groups = new ArrayList<Set<Entrant>>();
        var visited = new HashSet<Pairing>();
        for (var entrant : opponents.entrySet()) {
            for (Entrant opponent : entrant.getValue()) {
                Pairing first = Pairing.between(entrant.getKey(), opponent);
                if (!visited.add(first)) continue;

                // Follow three-entrant round robins that share a pairing.
                var pairings = new ArrayList<>(Collections.singletonList(first));
                var members = new HashSet<Entrant>();
                members.add(first.left());
                members.add(first.right());
                for (int i = 0; i < pairings.size(); i++) {
                    Pairing pairing = pairings.get(i);
                    for (Entrant common : opponents.get(pairing.left())) {
                        if (!opponents.get(pairing.right()).contains(common)) continue;
                        members.add(common);
                        Pairing left = Pairing.between(pairing.left(), common);
                        Pairing right = Pairing.between(pairing.right(), common);
                        if (visited.add(left)) pairings.add(left);
                        if (visited.add(right)) pairings.add(right);
                    }
                }
                if (members.size() >= 3) groups.add(members);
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
