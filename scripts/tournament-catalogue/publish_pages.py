"""Stage a Pages publication against the current live site and verify it after deployment."""
import argparse
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from hashlib import sha256
import json
from pathlib import Path
import sys
from unicodedata import normalize
from zoneinfo import ZoneInfo

from generate import catalogue_tournaments, publish, reconcile_catalogue
from publish_alerts import PUBLICATIONS, publication_history, read_deployment, read_live_file
from report_recovery import report

CATALOGUE = "tournaments-v1.json"
INDEXES = ("singles-index-v1", "doubles-index-v1")
PAIR_DIRECTORY = "doubles-index-v1/pairs.json"
DOUBLES_RANKING = "doubles-index-v1/ranking.json"
SINGLES_SEASON = "singles-season-v1"
SEASON_INDEX = f"{SINGLES_SEASON}/index.json"
SEASON_FIELDS = {
    "singles": ("players", "matches"),
    "doubles": ("doublesPlayers", "doublesMatches"),
    "duels": ("duelPlayers", "duelMatches"),
}
BUCKETS = 256
AZERBAIJANI_LETTERS = {letter: position for position, letter in
                      enumerate("abcçdeəfgğhxıijkqlmnoöprsştuüvwyz", 128)}


def index_path(index, bucket):
    return f"{index}/{bucket}.json"


def index_refresh(body, bucket):
    payload = json.loads(body)
    if payload["schema"] != 1 or payload["bucket"] != bucket or not isinstance(payload["matches"], list):
        raise ValueError(f"Invalid head-to-head index bucket {bucket}")
    refreshed = payload["refreshedAt"]
    if datetime.fromisoformat(refreshed).utcoffset() is None:
        raise ValueError(f"Head-to-head bucket {bucket} has no UTC offset")
    return refreshed


def index_metadata(read):
    singles_body, doubles_body = (read(index_path(index, 0)) for index in INDEXES)
    singles, doubles = (index_refresh(body, 0) for body in (singles_body, doubles_body))
    if singles != doubles:
        raise ValueError("The singles and doubles indexes are from different refreshes")
    metadata = {"indexesRefreshedAt": singles}
    pairs_digest = json.loads(doubles_body).get("pairsSha256")
    if pairs_digest is not None:
        metadata["pairsSha256"] = pairs_digest
    season_digest = json.loads(singles_body).get("seasonSha256")
    if season_digest is not None:
        metadata["seasonSha256"] = season_digest
    return metadata


def read_pair_directory(read, metadata):
    body = read(PAIR_DIRECTORY)
    directory = json.loads(body)
    if (sha256(body).hexdigest() != metadata["pairsSha256"] or directory["schema"] != 1
            or directory["refreshedAt"] != metadata["indexesRefreshedAt"] or not isinstance(directory["pairs"], list)):
        raise ValueError("The doubles pair directory does not match the staged index")
    return body


def stage_indexes(output, read, metadata):
    refreshed = metadata["indexesRefreshedAt"]

    def stage_bucket(entry):
        index, bucket = entry
        path = index_path(index, bucket)
        body = read(path)
        if index_refresh(body, bucket) != refreshed:
            raise ValueError(f"Head-to-head bucket {path} is from a different refresh")
        if index == INDEXES[1] and bucket == 0 and json.loads(body).get("pairsSha256") != metadata.get("pairsSha256"):
            raise ValueError("The doubles index pair directory changed during staging")
        (output / path).write_bytes(body)

    for index in INDEXES:
        (output / index).mkdir(exist_ok=True)
    with ThreadPoolExecutor(max_workers=16) as workers:
        list(workers.map(stage_bucket, ((index, bucket) for index in INDEXES for bucket in range(BUCKETS))))
    if "pairsSha256" in metadata:
        (output / PAIR_DIRECTORY).write_bytes(read_pair_directory(read, metadata))


def pair_identity(pair):
    return tuple(sorted(player["id"] for player in pair))


def pair_name_key(pair):
    names = normalize("NFC", " / ".join(player["name"] for player in pair))
    names = names.replace("I", "ı").replace("İ", "i").lower()
    return tuple(AZERBAIJANI_LETTERS.get(letter, ord(letter)) for letter in names), pair_identity(pair)


def historical_pairs(output):
    matches = []
    for bucket in range(BUCKETS):
        payload = json.loads((output / index_path(INDEXES[1], bucket)).read_bytes())
        matches.extend(payload["matches"])
    # Use the latest verified names and teammate order from the selected match indexes.
    return {pair_identity(side): side for match in sorted(matches, key=lambda match: match["id"])
            for side in (match["left"], match["right"])}.values()


def stage_pair_directory(output, indexes, ranking, rebuild_history):
    path = output / PAIR_DIRECTORY
    if rebuild_history:
        pairs = historical_pairs(output)
    else:
        directory = json.loads(path.read_bytes())
        if "rankingObservedAt" not in directory and not ranking.get("rankingObservedAt"):
            return  # Carry older candidate directories through without rewriting them.
        pairs = directory["pairs"]
    positions = ranking.get("rankedPositions", [])
    ranked = ranking.get("pairs", [])[:len(positions)]
    ranked_ids = {pair_identity(pair) for pair in ranked}
    unranked = sorted((pair for pair in pairs if pair_identity(pair) not in ranked_ids), key=pair_name_key)
    directory = {"schema": 1, "refreshedAt": indexes["indexesRefreshedAt"], "pairs": ranked + unranked,
                 "rankingObservedAt": ranking.get("rankingObservedAt"), "rankedPositions": positions}
    publish(path, directory)
    digest = sha256(path.read_bytes()).hexdigest()
    shard_path = output / index_path(INDEXES[1], 0)
    shard = json.loads(shard_path.read_bytes())
    publish(shard_path, {**shard, "pairsSha256": digest})
    indexes["pairsSha256"] = digest


def season_matches(output, current_year):
    seasons = defaultdict(lambda: defaultdict(lambda: defaultdict(dict)))
    for competition, index in zip(("singles", "doubles"), INDEXES):
        for bucket in range(BUCKETS):
            path = output / index_path(index, bucket)
            for match in json.loads(path.read_bytes())["matches"]:
                year = datetime.strptime(match["date"].replace(".", ""), "%d %b %Y").year
                left, right = map(int, match["score"].split("-"))
                if year > current_year or left == right:
                    continue
                kind = "duels" if match["duel"] else competition
                for side in (match["left"], match["right"]):
                    for player in side if isinstance(side, list) else (side,):
                        seasons[year][player["id"]][kind][match["id"]] = match
    return seasons


def stage_season(output, indexes):
    refreshed = indexes["indexesRefreshedAt"]
    current_year = datetime.fromisoformat(refreshed).astimezone(ZoneInfo("Asia/Baku")).year
    seasons = season_matches(output, current_year)
    directory = output / SINGLES_SEASON
    directory.mkdir()
    snapshot = {"schema": 1, "year": current_year, "refreshedAt": refreshed}
    current_coverage = {coverage_key: {} for coverage_key, _ in SEASON_FIELDS.values()}
    previous_years = defaultdict(dict)
    for year, players in sorted(seasons.items()):
        current = year == current_year
        year_directory = directory if current else directory / str(year)
        year_directory.mkdir(exist_ok=True)
        for player, results in sorted(players.items()):
            # Retain the current-year filenames and fields for older Android clients.
            record = {**snapshot, "year": year, "playerId": player}
            counts = {}
            for kind, (coverage_key, matches_key) in SEASON_FIELDS.items():
                matches = results[kind]
                counts[kind] = len(matches)
                if current and matches:
                    current_coverage[coverage_key][player] = len(matches)
                if matches or kind == "singles":
                    record[matches_key] = [matches[identity] for identity in sorted(matches)]
            if not current:
                previous_years[player][year] = counts
            publish(year_directory / f"{player}.json", record)
    coverage = output / SEASON_INDEX
    publish(coverage, {**snapshot, **current_coverage, "previousYears": dict(sorted(previous_years.items()))})
    digest = sha256(coverage.read_bytes()).hexdigest()
    # Keep the season provenance discoverable with the live index, including after failed deploys.
    shard_path = output / index_path(INDEXES[0], 0)
    shard = json.loads(shard_path.read_bytes())
    publish(shard_path, {**shard, "seasonSha256": digest})
    indexes["seasonSha256"] = digest


def stage(args):
    def live_file(path):
        return read_live_file(f"{args.pages}/{path}", args.wait)[0]

    live_body, modified = read_live_file(f"{args.pages}/{CATALOGUE}", args.wait)
    previous = json.loads(live_body)
    catalogue_tournaments(previous)
    indexes = index_metadata(live_file)
    live_metadata = {
        "deploy": False,
        "catalogueSha256": sha256(live_body).hexdigest(),
        **indexes,
    }
    if args.previous_metadata:
        publish(args.previous_metadata, live_metadata)
    source = live_file
    ranking = {}
    ranking_updated = False
    if args.indexes:
        def candidate_file(path):
            return (args.indexes / path).read_bytes()

        candidate = index_metadata(candidate_file)
        live = json.loads(read_pair_directory(live_file, live_metadata)) if "pairsSha256" in indexes else {}
        observation = args.indexes / DOUBLES_RANKING
        observed = json.loads(observation.read_bytes()) if observation.is_file() else {}
        observed_at = observed.get("rankingObservedAt")
        live_observed_at = live.get("rankingObservedAt")
        ranking_updated = observed_at is not None and (
            live_observed_at is None or datetime.fromisoformat(observed_at) > datetime.fromisoformat(live_observed_at))
        ranking = observed if ranking_updated else live
        if datetime.fromisoformat(candidate["indexesRefreshedAt"]) > datetime.fromisoformat(indexes["indexesRefreshedAt"]):
            if "pairsSha256" in indexes and "pairsSha256" not in candidate:
                raise ValueError("The candidate doubles index would remove the live pair directory")
            indexes = candidate
            source = candidate_file

    if not args.scan and source is live_file and not ranking_updated:
        publish(args.metadata, live_metadata)
        return

    catalogue = previous
    if args.scan:
        recovery = json.loads(args.recovery.read_bytes()) if args.recovery else None
        catalogue = reconcile_catalogue(
            json.loads(args.scan.read_bytes()), previous, recovery, modified, args.track_alerts,
        )
        if recovery is not None:
            report(previous, recovery, catalogue)
    elif PUBLICATIONS in previous:
        # Preserve first publication before Pages changes the catalogue's Last-Modified.
        catalogue = {**previous, PUBLICATIONS: publication_history(previous, modified)}

    stage_indexes(args.output, source, indexes)
    stage_season(args.output, indexes)
    if ranking_updated or (source is not live_file and "pairsSha256" in indexes):
        rebuild_history = source is live_file or "pairsSha256" not in indexes
        stage_pair_directory(args.output, indexes, ranking, rebuild_history)
    output = args.output / CATALOGUE
    if catalogue == previous:
        output.write_bytes(live_body)
    else:
        publish(output, catalogue)

    publish(args.metadata, {
        "deploy": True,
        "catalogueSha256": sha256(output.read_bytes()).hexdigest(),
        **indexes,
    })


def verify(args):
    metadata = json.loads(args.metadata.read_bytes())
    digest = metadata["catalogueSha256"]
    refreshed = metadata["indexesRefreshedAt"]
    read_deployment(f"{args.pages}/{CATALOGUE}", digest, args.wait)
    for index, digest_key in zip(INDEXES, ("seasonSha256", "pairsSha256")):
        read_live_file(f"{args.pages}/{index_path(index, 0)}", args.wait,
                       lambda body: index_refresh(body, 0) == refreshed
                       and json.loads(body).get(digest_key) == metadata.get(digest_key))
    if "pairsSha256" in metadata:
        pairs_digest = metadata["pairsSha256"]
        read_live_file(f"{args.pages}/{PAIR_DIRECTORY}", args.wait,
                       lambda body: sha256(body).hexdigest() == pairs_digest)
        print(f"Verified live doubles pair directory SHA-256 `{pairs_digest}`.")
    if "seasonSha256" in metadata:
        season_digest = metadata["seasonSha256"]
        read_deployment(f"{args.pages}/{SEASON_INDEX}", season_digest, args.wait)
        print(f"Verified live season coverage SHA-256 `{season_digest}` from `{refreshed}`.")
    print(f"Verified live catalogue SHA-256 `{digest}` and both Üz-üzə indexes from `{refreshed}`.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(required=True)
    stage_parser = commands.add_parser("stage")
    stage_parser.add_argument("--output", type=Path, required=True)
    stage_parser.add_argument("--scan", type=Path)
    stage_parser.add_argument("--indexes", type=Path)
    stage_parser.add_argument("--recovery", type=Path)
    stage_parser.add_argument("--previous-metadata", type=Path, help="save the prior live state for alert retries")
    stage_parser.add_argument("--track-alerts", action="store_true")
    stage_parser.set_defaults(operation=stage)
    commands.add_parser("verify").set_defaults(operation=verify)
    for command in commands.choices.values():
        command.add_argument("--pages", required=True, type=lambda url: url.rstrip("/"))
        command.add_argument("--metadata", type=Path, required=True)
        command.add_argument("--wait", type=int, default=120)
    args = parser.parse_args()
    try:
        args.operation(args)
    except (OSError, ValueError, KeyError, TypeError) as error:
        sys.exit(f"Pages publication failed: {error}")


if __name__ == "__main__":
    main()
