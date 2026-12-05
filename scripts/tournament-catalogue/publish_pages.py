"""Stage a Pages publication against the current live site and verify it after deployment."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from hashlib import sha256
import json
from pathlib import Path
import sys

from generate import catalogue_tournaments, publish, reconcile_catalogue
from publish_alerts import PUBLICATIONS, publication_history, read_deployment, read_live_file
from report_recovery import report

CATALOGUE = "tournaments-v1.json"
INDEXES = ("singles-index-v1", "doubles-index-v1")
PAIR_DIRECTORY = "doubles-index-v1/pairs.json"
DOUBLES_RANKING = "doubles-index-v1/ranking.json"
BUCKETS = 256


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


def merge_doubles_ranking(output, candidate, live_file, live_metadata, candidate_digest):
    observation = candidate / DOUBLES_RANKING
    has_observation = observation.exists()
    ranking = (json.loads(observation.read_bytes()) or {}) if has_observation else {}
    live = json.loads(read_pair_directory(live_file, live_metadata)) if "pairsSha256" in live_metadata else {}
    # A delayed match refresh can finish after another run has published a newer ranking.
    observed_at = ranking.get("rankingObservedAt")
    live_observed_at = live.get("rankingObservedAt")
    if not has_observation and not live_observed_at:
        return candidate_digest
    if live_observed_at and (not observed_at or datetime.fromisoformat(live_observed_at) > datetime.fromisoformat(observed_at)):
        ranking = live

    def pair_identity(pair):
        return frozenset(player["id"] for player in pair)

    path = output / PAIR_DIRECTORY
    directory = json.loads(path.read_bytes())
    positions = ranking.get("rankedPositions", [])
    ranked = ranking.get("pairs", [])[:len(positions)]
    ranked_ids = {pair_identity(pair) for pair in ranked}
    directory["rankingObservedAt"] = ranking.get("rankingObservedAt")
    directory["rankedPositions"] = positions
    directory["pairs"] = ranked + [pair for pair in directory["pairs"] if pair_identity(pair) not in ranked_ids]
    publish(path, directory)
    digest = sha256(path.read_bytes()).hexdigest()
    shard_path = output / index_path(INDEXES[1], 0)
    shard = json.loads(shard_path.read_bytes())
    publish(shard_path, {**shard, "pairsSha256": digest})
    return digest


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
    if args.indexes:
        def candidate_file(path):
            return (args.indexes / path).read_bytes()

        candidate = index_metadata(candidate_file)
        if datetime.fromisoformat(candidate["indexesRefreshedAt"]) > datetime.fromisoformat(indexes["indexesRefreshedAt"]):
            if "pairsSha256" in indexes and "pairsSha256" not in candidate:
                raise ValueError("The candidate doubles index would remove the live pair directory")
            indexes = candidate
            source = candidate_file

    if not args.scan and source is live_file:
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
    if source is not live_file and "pairsSha256" in indexes:
        indexes["pairsSha256"] = merge_doubles_ranking(args.output, args.indexes, live_file, live_metadata,
                                                     indexes["pairsSha256"])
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
    for index in INDEXES:
        read_live_file(f"{args.pages}/{index_path(index, 0)}", args.wait,
                       lambda body: index_refresh(body, 0) == refreshed)
    if "pairsSha256" in metadata:
        pairs_digest = metadata["pairsSha256"]
        read_live_file(f"{args.pages}/{PAIR_DIRECTORY}", args.wait,
                       lambda body: sha256(body).hexdigest() == pairs_digest)
        print(f"Verified live doubles pair directory SHA-256 `{pairs_digest}`.")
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
