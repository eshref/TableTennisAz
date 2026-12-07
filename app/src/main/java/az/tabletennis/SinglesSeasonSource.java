package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class SinglesSeasonSource {
    static final ZoneId BAKU = ZoneId.of("Asia/Baku");
    private static final String DIRECTORY = "singles-season-v1/";
    private static final Comparator<MatchSummary> NEWEST_FIRST = Comparator
            .comparing((MatchSummary match) -> MatchSummary.sourceDay(match.date)).reversed()
            .thenComparingLong(match -> match.id);
    private final WebsiteClient client;

    SinglesSeasonSource(WebsiteClient client) {
        this.client = client;
    }

    record Recap(Instant refreshedAt, int wins, ArrayList<MatchSummary> matches) implements Serializable {
        private static final long serialVersionUID = 1L;

        int losses() { return matches.size() - wins; }
    }

    Recap load(long playerId, int year) throws IOException {
        try {
            JSONObject index = new JSONObject(client.get(DIRECTORY + "index.json"));
            Instant refreshedAt = refreshDate(index, year);
            JSONObject players = index.getJSONObject("players");
            for (var keys = players.keys(); keys.hasNext();) {
                String key = keys.next();
                if (!key.matches("[1-9][0-9]*") || !(players.get(key) instanceof Integer count) || count <= 0)
                    throw new IOException("Invalid singles season coverage");
            }
            String player = Long.toString(playerId);
            if (!players.has(player)) return new Recap(refreshedAt, 0, new ArrayList<>());

            JSONObject document = new JSONObject(client.get(DIRECTORY + player + ".json"));
            JSONArray rows = document.getJSONArray("matches");
            if (!refreshedAt.equals(refreshDate(document, year)) || document.getLong("playerId") != playerId
                    || rows.length() != players.getInt(player))
                throw new IOException("Unexpected singles season record");
            ArrayList<MatchSummary> matches = new ArrayList<>();
            var ids = new HashSet<Long>();
            int wins = 0;
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                long id = row.getLong("id");
                JSONObject left = row.getJSONObject("left");
                JSONObject right = row.getJSONObject("right");
                long leftId = left.getLong("id"), rightId = right.getLong("id");
                String leftName = left.getString("name"), rightName = right.getString("name");
                boolean onLeft = leftId == playerId;
                String date = row.getString("date"), score = row.getString("score"), event = row.getString("event");
                long eventId = row.getLong("eventId");
                if (id <= 0 || !ids.add(id) || leftId <= 0 || rightId <= 0 || leftId == rightId
                        || (!onLeft && rightId != playerId) || leftName.trim().isEmpty() || rightName.trim().isEmpty()
                        || row.getBoolean("duel") || eventId < 0 || event.trim().isEmpty()
                        || MatchSummary.isDuelEventName(event) || MatchSummary.sourceDay(date).getYear() != year
                        || !score.matches("[0-9]+-[0-9]+"))
                    throw new IOException("Invalid singles season match");
                HeadToHeadSearch.Winner winner = HeadToHeadSearch.winner(score, onLeft);
                if (winner == HeadToHeadSearch.Winner.NONE) throw new IOException("Undecided singles season match");
                if (winner == HeadToHeadSearch.Winner.FIRST) wins++;
                matches.add(new MatchSummary(id, List.of(leftName), List.of(rightName), date, score,
                        eventId, event, false, false, TournamentStage.fromSource(row.optString("stage"))));
            }
            matches.sort(NEWEST_FIRST);
            return new Recap(refreshedAt, wins, matches);
        } catch (JSONException | DateTimeParseException invalid) {
            throw new IOException("Unusable singles season publication", invalid);
        }
    }

    private Instant refreshDate(JSONObject document, int year) throws JSONException, IOException {
        Instant refreshedAt = Instant.parse(document.getString("refreshedAt"));
        if (document.getInt("schema") != 1 || document.getInt("year") != year
                || refreshedAt.atZone(BAKU).getYear() != year)
            throw new IOException("The singles season has not been verified for this year");
        return refreshedAt;
    }
}
