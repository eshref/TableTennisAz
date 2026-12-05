package az.tabletennis;

import android.icu.text.Collator;
import az.tabletennis.HeadToHeadSearch.Player;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

final class HeadToHeadPairDirectory {
    private final WebsiteClient client;

    HeadToHeadPairDirectory(WebsiteClient client) {
        this.client = client;
    }

    record Pair(Player first, Player second) {
        String names() { return first.name() + " / " + second.name(); }

        boolean sharesPlayer(Pair other) {
            return includes(other.first.id()) || includes(other.second.id());
        }

        private boolean includes(long id) { return first.id() == id || second.id() == id; }
    }

    List<Pair> load() throws IOException {
        String json = client.get("doubles-index-v1/pairs.json");
        try {
            JSONObject directory = new JSONObject(json);
            if (directory.getInt("schema") != 1) throw new IOException("Unexpected doubles pair directory schema");
            Instant.parse(directory.getString("refreshedAt"));
            var rows = directory.getJSONArray("pairs");
            var pairs = new ArrayList<Pair>(rows.length());
            var identities = new HashSet<List<Long>>();
            for (int i = 0; i < rows.length(); i++) {
                var side = rows.getJSONArray(i);
                if (side.length() != 2) throw new IOException("Unexpected doubles pair size");
                Player first = readPlayer(side.getJSONObject(0));
                Player second = readPlayer(side.getJSONObject(1));
                if (first.id() == second.id() || !identities.add(HeadToHeadSearch.profileIds(Arrays.asList(first, second))))
                    throw new IOException("Invalid doubles pair identity");
                pairs.add(new Pair(first, second));
            }
            Collator alphabetical = Collator.getInstance(Locale.forLanguageTag("az"));
            pairs.sort((first, second) -> alphabetical.compare(first.names(), second.names()));
            return Collections.unmodifiableList(pairs);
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
