package az.tabletennis;

import android.content.Context;
import android.icu.text.Collator;
import az.tabletennis.HeadToHeadSearch.Player;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

final class HeadToHeadPairDirectory {
    private final WebsiteClient client;

    HeadToHeadPairDirectory(WebsiteClient client) {
        this.client = client;
    }

    record Pair(Player first, Player second) {
        String names() { return first.name() + " / " + second.name(); }

        List<Player> players() { return List.of(first, second); }

        List<Long> identity() {
            return HeadToHeadSearch.profileIds(players());
        }

        boolean sharesPlayer(Pair other) {
            return includes(other.first.id()) || includes(other.second.id());
        }

        private boolean includes(long id) { return first.id() == id || second.id() == id; }
    }

    record Snapshot(List<Pair> pairs, Set<String> namesakes) {
        static Snapshot ordered(List<Pair> pairs, int rankedCount) {
            var ordered = new ArrayList<>(pairs);
            Collator alphabetical = Collator.getInstance(Locale.forLanguageTag("az"));
            ordered.subList(rankedCount, ordered.size()).sort((first, second) -> alphabetical.compare(first.names(), second.names()));
            var profilesByName = new HashMap<String, Long>();
            var namesakes = new HashSet<String>();
            for (Pair pair : ordered) {
                recordName(pair.first(), profilesByName, namesakes);
                recordName(pair.second(), profilesByName, namesakes);
            }
            return new Snapshot(Collections.unmodifiableList(ordered), Collections.unmodifiableSet(namesakes));
        }

        String label(Context context, Pair pair) {
            return playerLabel(context, pair.first()) + " / " + playerLabel(context, pair.second());
        }

        private String playerLabel(Context context, Player player) {
            return namesakes.contains(player.name())
                    ? context.getString(R.string.head_to_head_named_profile, player.name(), player.id()) : player.name();
        }

        private static void recordName(Player player, Map<String, Long> profilesByName, Set<String> namesakes) {
            Long prior = profilesByName.putIfAbsent(player.name(), player.id());
            if (prior != null && prior != player.id()) namesakes.add(player.name());
        }
    }

    Snapshot load() throws IOException {
        String json = client.get("doubles-index-v1/pairs.json");
        try {
            JSONObject directory = new JSONObject(json);
            if (directory.getInt("schema") != 1) throw new IOException("Unexpected doubles pair directory schema");
            Instant.parse(directory.getString("refreshedAt"));
            var rows = directory.getJSONArray("pairs");
            var rankedPositions = directory.optJSONArray("rankedPositions");
            int rankedCount = rankedPositions == null ? 0 : rankedPositions.length();
            if (rankedCount > rows.length()) throw new IOException("Unexpected doubles ranking size");
            var pairs = new ArrayList<Pair>(rows.length());
            var identities = new HashSet<List<Long>>();
            for (int i = 0; i < rows.length(); i++) {
                var side = rows.getJSONArray(i);
                if (side.length() != 2) throw new IOException("Unexpected doubles pair size");
                Player first = readPlayer(side.getJSONObject(0));
                Player second = readPlayer(side.getJSONObject(1));
                Pair pair = new Pair(first, second);
                if (first.id() == second.id() || !identities.add(pair.identity()))
                    throw new IOException("Invalid doubles pair identity");
                pairs.add(pair);
            }
            return Snapshot.ordered(pairs, rankedCount);
        } catch (JSONException | DateTimeParseException invalid) {
            throw new IOException("Unusable doubles pair directory", invalid);
        }
    }

    private Player readPlayer(JSONObject row) throws IOException, JSONException {
        long id = row.getLong("id");
        String name = row.getString("name").trim();
        if (id <= 0 || name.isEmpty()) throw new IOException("Unusable doubles pair player");
        return new Player(id, name);
    }
}
