package az.tabletennis;

import java.io.IOException;
import java.io.Serializable;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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

    record Recap(Instant refreshedAt, int wins, ArrayList<MatchSummary> matches,
                 ArrayList<DoublesResult> doubles, ArrayList<MatchSummary> duels, int duelWins,
                 MatchSummary recentWin) implements Serializable {
        private static final long serialVersionUID = 1L;

        int losses() { return matches.size() - wins; }

        int doublesWins() { return countWins(doubles); }

        boolean hasMatches() {
            return !matches.isEmpty() || (doubles != null && !doubles.isEmpty()) || (duels != null && !duels.isEmpty());
        }

        Map<Long, Partnership> partnerships() {
            var byPartner = doubles.stream().collect(Collectors.groupingBy(DoublesResult::partnerId,
                    LinkedHashMap::new, Collectors.toList()));
            var partnerships = new LinkedHashMap<Long, Partnership>();
            byPartner.forEach((id, results) -> partnerships.put(id, new Partnership(id, results.get(0).partnerName(), results)));
            return partnerships;
        }
    }

    record DoublesResult(long partnerId, String partnerName, boolean won, MatchSummary match) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    record Partnership(long partnerId, String partnerName, List<DoublesResult> results) {
        int wins() { return countWins(results); }
    }

    private static int countWins(List<DoublesResult> results) {
        return (int) results.stream().filter(DoublesResult::won).count();
    }

    private record Result(MatchSummary match, boolean won, HeadToHeadSearch.Player partner) {}
    private enum ResultKind { SINGLES, DOUBLES, DUEL }

    record PublishedYears(Instant refreshedAt, boolean includesHistory, ArrayList<Integer> activeYears)
            implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    private record Counts(int singles, Integer doubles, Integer duels) {
        int doublesCount() { return doubles == null ? 0 : doubles; }
        int duelCount() { return duels == null ? 0 : duels; }
        boolean hasMatches() { return singles > 0 || doublesCount() > 0 || duelCount() > 0; }
    }

    record Coverage(Instant refreshedAt, int currentYear, Counts current, Map<Integer, Counts> previous) {
        PublishedYears years() {
            var years = previous == null ? new ArrayList<Integer>() : new ArrayList<>(previous.keySet());
            if (current.hasMatches()) years.add(currentYear);
            return new PublishedYears(refreshedAt, previous != null, years);
        }

        private Counts forYear(int year) throws IOException {
            if (year == currentYear) return current;
            if (year < currentYear && previous != null) return previous.getOrDefault(year, new Counts(0, 0, 0));
            throw new IOException("The season has not been verified for this year");
        }
    }

    Coverage coverage(long playerId) throws IOException {
        try {
            JSONObject index = new JSONObject(client.get(DIRECTORY + "index.json"));
            int year = index.getInt("year");
            Instant refreshedAt = refreshDate(index, year);
            if (refreshedAt.atZone(BAKU).getYear() != year)
                throw new IOException("Invalid season publication year");
            var current = new Counts(count(index.getJSONObject("players"), playerId),
                    optionalCount(index, "doublesPlayers", playerId), optionalCount(index, "duelPlayers", playerId));
            Map<Integer, Counts> previous = null;
            if (index.has("previousYears")) {
                var history = index.getJSONObject("previousYears");
                String key = Long.toString(playerId);
                previous = history.has(key) ? previousYears(history.getJSONObject(key), year) : Map.of();
            }
            return new Coverage(refreshedAt, year, current, previous);
        } catch (JSONException | DateTimeParseException invalid) {
            throw new IOException("Unusable season coverage", invalid);
        }
    }

    Recap load(long playerId, int year, Coverage coverage) throws IOException {
        try {
            Instant refreshedAt = coverage.refreshedAt();
            Counts counts = coverage.forYear(year);
            ArrayList<MatchSummary> matches = new ArrayList<>();
            // Null coverage distinguishes older publications and saved recaps from verified zero results.
            ArrayList<DoublesResult> doubles = counts.doubles() == null ? null : new ArrayList<>();
            ArrayList<MatchSummary> duels = counts.duels() == null ? null : new ArrayList<>();
            if (!counts.hasMatches())
                return new Recap(refreshedAt, 0, matches, doubles, duels, 0, null);

            String path = year == coverage.currentYear() ? DIRECTORY : DIRECTORY + year + "/";
            JSONObject document = new JSONObject(client.get(path + playerId + ".json"));
            JSONArray rows = document.getJSONArray("matches");
            JSONArray doublesRows = optionalRows(document, "doublesMatches");
            JSONArray duelRows = optionalRows(document, "duelMatches");
            if (!refreshedAt.equals(refreshDate(document, year)) || document.getLong("playerId") != playerId
                    || rows.length() != counts.singles() || doublesRows.length() != counts.doublesCount()
                    || duelRows.length() != counts.duelCount())
                throw new IOException("Unexpected season record");
            Set<Long> ids = new HashSet<>();
            int wins = 0;
            MatchSummary recentWin = null;
            for (int i = 0; i < rows.length(); i++) {
                Result result = readResult(rows.getJSONObject(i), playerId, year, ResultKind.SINGLES, ids);
                if (result.won()) wins++;
                recentWin = newerWin(recentWin, result);
                matches.add(result.match());
            }
            matches.sort(NEWEST_FIRST);
            if (doubles != null) {
                for (int i = 0; i < doublesRows.length(); i++) {
                    Result result = readResult(doublesRows.getJSONObject(i), playerId, year, ResultKind.DOUBLES, ids);
                    recentWin = newerWin(recentWin, result);
                    doubles.add(new DoublesResult(result.partner().id(), result.partner().name(),
                            result.won(), result.match()));
                }
                doubles.sort(Comparator.comparing(DoublesResult::match, NEWEST_FIRST));
            }
            int duelWins = 0;
            if (duels != null) {
                for (int i = 0; i < duelRows.length(); i++) {
                    Result result = readResult(duelRows.getJSONObject(i), playerId, year, ResultKind.DUEL, ids);
                    if (result.won()) duelWins++;
                    duels.add(result.match());
                }
                duels.sort(NEWEST_FIRST);
            }
            return new Recap(refreshedAt, wins, matches, doubles, duels, duelWins, recentWin);
        } catch (JSONException | DateTimeParseException invalid) {
            throw new IOException("Unusable season publication", invalid);
        }
    }

    private MatchSummary newerWin(MatchSummary current, Result candidate) {
        if (candidate.won() && (current == null || NEWEST_FIRST.compare(candidate.match(), current) < 0))
            return candidate.match();
        return current;
    }

    private JSONArray optionalRows(JSONObject document, String key) throws JSONException {
        return document.has(key) ? document.getJSONArray(key) : new JSONArray();
    }

    private Integer optionalCount(JSONObject index, String key, long playerId) throws JSONException, IOException {
        return index.has(key) ? count(index.getJSONObject(key), playerId) : null;
    }

    private Map<Integer, Counts> previousYears(JSONObject player, int currentYear) throws JSONException, IOException {
        var years = new HashMap<Integer, Counts>();
        for (var keys = player.keys(); keys.hasNext();) {
            String key = keys.next();
            if (!key.matches("[1-9][0-9]{0,3}")) throw new IOException("Invalid playing season");
            int year = Integer.parseInt(key);
            if (year >= currentYear) throw new IOException("Invalid previous season coverage");
            JSONObject counts = player.getJSONObject(key);
            var coverage = new Counts(matchCount(counts, "singles"), matchCount(counts, "doubles"), matchCount(counts, "duels"));
            if (!coverage.hasMatches()) throw new IOException("Empty previous season coverage");
            years.put(year, coverage);
        }
        return years;
    }

    private int matchCount(JSONObject counts, String key) throws JSONException, IOException {
        if (counts.get(key) instanceof Integer count && count >= 0) return count;
        throw new IOException("Invalid previous season match count");
    }

    private int count(JSONObject coverage, long playerId) throws JSONException, IOException {
        for (var keys = coverage.keys(); keys.hasNext();) {
            String key = keys.next();
            if (!key.matches("[1-9][0-9]*") || !(coverage.get(key) instanceof Integer count) || count <= 0)
                throw new IOException("Invalid season coverage");
        }
        return coverage.optInt(Long.toString(playerId));
    }

    private Result readResult(JSONObject row, long playerId, int year, ResultKind kind, Set<Long> ids)
            throws JSONException, IOException {
        boolean duel = kind == ResultKind.DUEL;
        boolean doubles = kind == ResultKind.DOUBLES || (duel && row.optJSONArray("left") != null);
        long id = row.getLong("id");
        Set<Long> participants = new HashSet<>();
        List<HeadToHeadSearch.Player> left = readSide(row, "left", doubles, participants);
        List<HeadToHeadSearch.Player> right = readSide(row, "right", doubles, participants);
        boolean onLeft = left.stream().anyMatch(player -> player.id() == playerId);
        String date = row.getString("date"), score = row.getString("score"), event = row.getString("event");
        long eventId = row.getLong("eventId");
        if (id <= 0 || !ids.add(id) || !participants.contains(playerId)
                || row.getBoolean("duel") != duel || eventId < 0 || event.trim().isEmpty()
                || (!duel && MatchSummary.isDuelEventName(event)) || MatchSummary.sourceDay(date).getYear() != year
                || !score.matches("[0-9]+-[0-9]+"))
            throw new IOException("Invalid season match");
        HeadToHeadSearch.Winner winner = HeadToHeadSearch.winner(score, onLeft);
        if (winner == HeadToHeadSearch.Winner.NONE) throw new IOException("Undecided season match");
        List<HeadToHeadSearch.Player> ownSide = onLeft ? left : right;
        HeadToHeadSearch.Player partner = doubles ? ownSide.get(ownSide.get(0).id() == playerId ? 1 : 0) : null;
        var match = new MatchSummary(id, left.stream().map(HeadToHeadSearch.Player::name).collect(Collectors.toList()),
                right.stream().map(HeadToHeadSearch.Player::name).collect(Collectors.toList()), date, score, eventId, event,
                duel, false, TournamentStage.fromSource(row.optString("stage")));
        return new Result(match, winner == HeadToHeadSearch.Winner.FIRST, partner);
    }

    private List<HeadToHeadSearch.Player> readSide(JSONObject row, String side, boolean doubles, Set<Long> participants)
            throws JSONException, IOException {
        if (!doubles) return List.of(readPlayer(row.getJSONObject(side), participants));
        JSONArray pair = row.getJSONArray(side);
        if (pair.length() != 2) throw new IOException("Invalid season match side");
        return List.of(readPlayer(pair.getJSONObject(0), participants), readPlayer(pair.getJSONObject(1), participants));
    }

    private HeadToHeadSearch.Player readPlayer(JSONObject player, Set<Long> participants) throws JSONException, IOException {
        long id = player.getLong("id");
        String name = player.getString("name");
        if (id <= 0 || !participants.add(id) || name.trim().isEmpty())
            throw new IOException("Invalid season participant");
        return new HeadToHeadSearch.Player(id, name);
    }

    private Instant refreshDate(JSONObject document, int year) throws JSONException, IOException {
        Instant refreshedAt = Instant.parse(document.getString("refreshedAt"));
        if (document.getInt("schema") != 1 || document.getInt("year") != year)
            throw new IOException("The season has not been verified for this year");
        return refreshedAt;
    }
}
