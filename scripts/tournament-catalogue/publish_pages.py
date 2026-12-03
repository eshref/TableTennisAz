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


def index_set_refresh(read):
    singles, doubles = (index_refresh(read(index_path(index, 0)), 0) for index in INDEXES)
    if singles != doubles:
        raise ValueError("The live singles and doubles indexes are from different refreshes")
    return singles


def stage_indexes(output, read, refreshed):
    def stage_bucket(entry):
        index, bucket = entry
        path = index_path(index, bucket)
        body = read(path)
        if index_refresh(body, bucket) != refreshed:
            raise ValueError(f"Head-to-head bucket {path} is from a different refresh")
        (output / path).write_bytes(body)

    for index in INDEXES:
        (output / index).mkdir(exist_ok=True)
    with ThreadPoolExecutor(max_workers=16) as workers:
        list(workers.map(stage_bucket, ((index, bucket) for index in INDEXES for bucket in range(BUCKETS))))


def stage(args):
    def live_file(path):
        return read_live_file(f"{args.pages}/{path}", args.wait)[0]

    live_body, modified = read_live_file(f"{args.pages}/{CATALOGUE}", args.wait)
    previous = json.loads(live_body)
    catalogue_tournaments(previous)
    refreshed = index_set_refresh(live_file)
    live_metadata = {
        "deploy": False,
        "catalogueSha256": sha256(live_body).hexdigest(),
        "indexesRefreshedAt": refreshed,
    }
    if args.previous_metadata:
        publish(args.previous_metadata, live_metadata)
    source = live_file
    if args.indexes:
        def candidate_file(path):
            return (args.indexes / path).read_bytes()

        candidate_refresh = index_set_refresh(candidate_file)
        if datetime.fromisoformat(candidate_refresh) > datetime.fromisoformat(refreshed):
            refreshed = candidate_refresh
            source = candidate_file

    if not args.scan and refreshed == live_metadata["indexesRefreshedAt"]:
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

    stage_indexes(args.output, source, refreshed)
    output = args.output / CATALOGUE
    if catalogue == previous:
        output.write_bytes(live_body)
    else:
        publish(output, catalogue)

    publish(args.metadata, {
        "deploy": True,
        "catalogueSha256": sha256(output.read_bytes()).hexdigest(),
        "indexesRefreshedAt": refreshed,
    })


def verify(args):
    metadata = json.loads(args.metadata.read_bytes())
    digest = metadata["catalogueSha256"]
    refreshed = metadata["indexesRefreshedAt"]
    read_deployment(f"{args.pages}/{CATALOGUE}", digest, args.wait)
    for index in INDEXES:
        read_live_file(f"{args.pages}/{index_path(index, 0)}", args.wait,
                       lambda body: index_refresh(body, 0) == refreshed)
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
