import hashlib
import json
import os
from datetime import datetime, timedelta, timezone
from email.utils import format_datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from shutil import copytree, rmtree
import subprocess
import sys
from tempfile import TemporaryDirectory
from threading import Thread
import time
import unittest
from urllib.parse import urlsplit
from urllib.request import urlopen

from bs4 import BeautifulSoup
from test_catalogue import ROOT, generate, podium_ids


def verified_singles(identity, date="05 Jan. 2026", score="3-1", **fields):
    return {"id": identity, "left": {"id": 255, "name": "Eyni Ad"},
            "right": {"id": 256, "name": "Rəqib"}, "date": date, "score": score,
            "eventId": 7, "event": "Kubok", "duel": False, **fields}


def verified_doubles(identity):
    return verified_singles(identity, left=[{"id": 255, "name": "Eyni Ad"}, {"id": 257, "name": "Komanda yoldaşı"}],
                            right=[{"id": 256, "name": "Rəqib"}, {"id": 258, "name": "Digər rəqib"}])


class BatchAlertPublisher(unittest.TestCase):
    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.directory = Path(directory.name)
        self.fixtures = copytree(ROOT / "fixtures", self.directory / "fixtures")
        self.index = self.fixtures / "matches/results.html"
        self.complete_index = self.index.read_text(encoding="utf-8")
        self.receipts = self.directory / "receipts.json"
        self.catalogue = self.directory / "candidate.json"
        self.live = self.directory / "live.json"
        self.live_indexes = self.directory / "live-indexes"
        self.requests = []
        self.rejected = set()
        self.modified = datetime.now(timezone.utc).replace(microsecond=0)
        fixture = self

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                path = urlsplit(self.path).path.lstrip("/")
                file = fixture.live if path == "tournaments-v1.json" else fixture.live_indexes / path
                if not file.is_file():
                    self.send_error(503)
                    return
                self.send_response(200)
                self.send_header("Last-Modified", format_datetime(fixture.modified, usegmt=True))
                self.end_headers()
                self.wfile.write(file.read_bytes())

            def do_POST(self):
                message = json.loads(self.rfile.read(int(self.headers["Content-Length"])))["message"]
                fixture.requests.append(message)
                self.send_response(503 if message["data"]["eventId"] in fixture.rejected else 200)
                self.end_headers()
                self.wfile.write(b'{"name":"projects/test/messages/1"}')

            def log_message(self, format, *args):
                pass

        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.endpoint = f"http://127.0.0.1:{server.server_port}"
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        self.addCleanup(server.server_close)
        self.addCleanup(thread.join)
        self.addCleanup(server.shutdown)

    def set_index(self, *omitted):
        index = BeautifulSoup(self.complete_index, "html.parser")
        for event_id in omitted:
            index.select_one(f'a[href="/matches/results/event/{event_id}"]').decompose()
        self.index.write_text(str(index), encoding="utf-8")

    def build(self, track_alerts=True, recovery=None):
        options = ["--track-alerts"] if track_alerts else []
        if recovery:
            options += ["--recovery", str(recovery)]
        if self.live.exists():
            options += ["--previous-modified", format_datetime(self.modified, usegmt=True)]
        result = generate(
            self.fixtures, self.catalogue, previous=self.live if self.live.exists() else None, options=options,
        )
        if result.returncode != 0:
            raise RuntimeError(result.stderr)

    def deploy(self, modified):
        self.live.write_bytes(self.catalogue.read_bytes())
        self.modified = modified

    def send(self, check_digest=True, options=()):
        accepted = self.receipts.with_suffix(".pending")
        digest = ["--sha256", hashlib.sha256(self.catalogue.read_bytes()).hexdigest()] if check_digest else []
        result = subprocess.run(
            [sys.executable, str(ROOT / "publish_alerts.py"),
             "--catalogue", f"{self.endpoint}/tournaments-v1.json", *digest,
             "--receipts", str(self.receipts), "--accepted", str(accepted),
             "--project", "test", "--fcm-origin", self.endpoint, "--wait", "0", *options],
            env={**os.environ, "FCM_ACCESS_TOKEN": "test-token"},
            capture_output=True, text=True, timeout=10,
        )
        if accepted.exists():
            accepted.replace(self.receipts)
        return result

    def index_set(self, output, refreshed_at, match_ids, pairs=None):
        for directory, match_id in zip(("singles-index-v1", "doubles-index-v1"), match_ids):
            for bucket in range(256):
                path = output / directory / f"{bucket}.json"
                path.parent.mkdir(parents=True, exist_ok=True)
                payload = {
                    "schema": 1, "bucket": bucket, "refreshedAt": refreshed_at,
                    "matches": ([verified_singles(match_id)] if directory == "singles-index-v1"
                                else [verified_doubles(match_id)]) if bucket == 255 else [],
                }
                if directory == "doubles-index-v1" and bucket == 0 and pairs is not None:
                    body = json.dumps(pairs, ensure_ascii=False).encode()
                    path.with_name("pairs.json").write_bytes(body)
                    payload["pairsSha256"] = hashlib.sha256(body).hexdigest()
                path.write_text(json.dumps(payload), encoding="utf-8")

    def stage(self, scan=None, indexes=None, recovery=None):
        output = self.directory / "pages-source"
        rmtree(output, ignore_errors=True)
        output.mkdir()
        arguments = ["--scan", str(scan), "--track-alerts"] if scan else []
        if indexes:
            arguments += ["--indexes", str(indexes)]
        if recovery:
            arguments += ["--recovery", str(recovery)]
        result = subprocess.run(
            [sys.executable, str(ROOT / "publish_pages.py"), "stage",
             "--pages", self.endpoint, "--output", str(output),
             "--metadata", str(self.directory / "publication.json"),
             "--previous-metadata", str(self.directory / "previous-publication.json"), *arguments],
            capture_output=True, text=True, timeout=30,
        )
        if result.returncode != 0:
            raise RuntimeError(result.stderr)
        return result.stdout

    def scan(self, name, *, previous, recovery=None):
        output = self.directory / name
        options = ["--observations-only"]
        if recovery:
            options += ["--recovery", str(recovery)]
        result = generate(self.fixtures, output, previous=previous, options=options)
        if result.returncode != 0:
            raise RuntimeError(result.stderr)
        return output

    def deploy_staged(self, modified):
        source = self.directory / "pages-source"
        self.catalogue.write_bytes((source / "tournaments-v1.json").read_bytes())
        for directory in ("singles-index-v1", "doubles-index-v1", "singles-season-v1"):
            target = self.live_indexes / directory
            rmtree(target, ignore_errors=True)
            copytree(source / directory, target)
        self.deploy(modified)
        return self.verify_publication("publication.json")

    def verify_publication(self, file):
        return subprocess.run(
            [sys.executable, str(ROOT / "publish_pages.py"), "verify",
             "--pages", self.endpoint, "--metadata", str(self.directory / file),
             "--wait", "0"],
            capture_output=True, text=True, timeout=10,
        )

    def pages_json(self, path):
        with urlopen(f"{self.endpoint}/{path}", timeout=5) as response:
            return json.load(response)

    def test_publishes_player_records_by_played_year_and_verifies_historical_corrections(self):
        # arrange
        self.set_index(944)
        self.build(track_alerts=False)
        self.deploy(self.modified)
        self.index_set(self.live_indexes, "2026-12-31T18:00:00Z", (81, 82))
        candidate = self.directory / "daily"
        refreshed = "2026-12-31T23:20:00Z"  # January 1 in Baku
        self.index_set(candidate, refreshed, (91, 92))
        path = candidate / "singles-index-v1/255.json"
        shard = json.loads(path.read_bytes())
        shard["matches"] = [
            verified_singles(91, "31 Dec. 2026", event="Yeni il kuboku"),
            verified_singles(92, "01 Jan. 2027", "3-1"),
            verified_singles(93, "01 Jan. 2027", "2-3", event="Komanda Liqası"),
            verified_singles(94, "01 Jan. 2027", duel=True),
            verified_singles(95, "01 Jan. 2027", "2-2"),
            verified_singles(96, "01 Jan. 2027", left={"id": 511, "name": "Eyni Ad"},
                             right={"id": 512, "name": "Sara"}),
            verified_singles(97, "30 Dec. 2025", duel=True),
        ]
        path.write_text(json.dumps(shard), encoding="utf-8")
        scan = self.scan("season-catalogue.json", previous=self.live)

        # act
        self.stage(indexes=candidate)
        first = self.deploy_staged(self.modified)

        # assert
        self.assertEqual(first.returncode, 0, first.stderr)
        manifest = "singles-season-v1/index.json"
        profile = "singles-season-v1/255.json"
        previous_year = "singles-season-v1/2026/255.json"
        duel_year = "singles-season-v1/2025/255.json"
        self.assertEqual(self.pages_json(manifest), {
            "schema": 1, "year": 2027, "refreshedAt": refreshed, "players": {"255": 2, "256": 2, "511": 1, "512": 1},
            "doublesPlayers": {}, "duelPlayers": {"255": 1, "256": 1},
            "previousYears": {
                "255": {"2026": {"singles": 1, "doubles": 1, "duels": 0},
                        "2025": {"singles": 0, "doubles": 0, "duels": 1}},
                "256": {"2026": {"singles": 1, "doubles": 1, "duels": 0},
                        "2025": {"singles": 0, "doubles": 0, "duels": 1}},
                "257": {"2026": {"singles": 0, "doubles": 1, "duels": 0}},
                "258": {"2026": {"singles": 0, "doubles": 1, "duels": 0}},
            },
        })
        record = {
            "schema": 1, "year": 2027, "refreshedAt": refreshed, "playerId": 255,
            "matches": [shard["matches"][1], shard["matches"][2]],
            "duelMatches": [shard["matches"][3]],
        }
        self.assertEqual(self.pages_json(profile), record)
        historical = {"schema": 1, "year": 2026, "refreshedAt": refreshed, "playerId": 255,
                      "matches": [shard["matches"][0]], "doublesMatches": [verified_doubles(92)]}
        self.assertEqual(self.pages_json(previous_year), historical)
        self.assertEqual(self.pages_json(duel_year), {
            "schema": 1, "year": 2025, "refreshedAt": refreshed, "playerId": 255,
            "matches": [], "duelMatches": [shard["matches"][-1]],
        })
        self.assertEqual(self.pages_json("singles-index-v1/255.json"), shard)

        # act
        self.stage(scan)
        catalogue_only = self.deploy_staged(self.modified)

        # assert
        self.assertEqual(catalogue_only.returncode, 0, catalogue_only.stderr)
        self.assertEqual(self.pages_json(profile), record)
        self.assertEqual(self.pages_json(previous_year), historical)

        # arrange
        self.index_set(candidate, "2026-12-31T19:00:00Z", (71, 72))

        # act
        self.stage(scan, candidate)
        older = self.deploy_staged(self.modified)

        # assert
        self.assertEqual(older.returncode, 0, older.stderr)
        self.assertEqual(self.pages_json(profile), record)
        self.assertEqual(self.pages_json(previous_year), historical)

        # arrange
        next_refresh = "2027-01-02T00:30:00Z"
        self.index_set(candidate, next_refresh, (91, 92))
        corrected = {**shard["matches"][0], "score": "1-3"}
        late = verified_singles(98, "30 Dec. 2026", "3-1")
        path.write_text(json.dumps({**shard, "refreshedAt": next_refresh,
                                    "matches": [corrected, *shard["matches"][1:], late]}), encoding="utf-8")

        # act
        self.stage(indexes=candidate)
        updated = self.deploy_staged(self.modified)

        # assert
        self.assertEqual(updated.returncode, 0, updated.stderr)
        self.assertEqual(self.pages_json(previous_year), {
            **historical, "refreshedAt": next_refresh, "matches": [corrected, late],
        })
        self.assertEqual(self.pages_json(profile), {**record, "refreshedAt": next_refresh})
        self.assertEqual(self.pages_json(manifest)["previousYears"]["255"], {
            "2026": {"singles": 2, "doubles": 1, "duels": 0}, "2025": {"singles": 0, "doubles": 0, "duels": 1},
        })

    def test_manual_scan_publishes_from_legacy_pages_and_sends_after_live_verification(self):
        # arrange
        self.set_index(944)
        self.build(track_alerts=False)
        self.deploy(self.modified - timedelta(minutes=5))
        baseline = self.pages_json("tournaments-v1.json")
        original_refresh = "2026-01-05T01:02:03Z"
        self.index_set(self.live_indexes, original_refresh, (81, 82))
        self.set_index()
        self.index.write_text(self.index.read_text(encoding="utf-8").replace(
            "BTTC Qoşa Reytinq Turniri #120", "Corrected historical doubles tournament"), encoding="utf-8")

        # act
        manual = self.scan("manual.json", previous=self.live)
        self.stage(manual)
        verified = self.deploy_staged(self.modified)
        sent = self.send()

        # assert
        self.assertEqual(verified.returncode, 0, verified.stderr)
        self.assertEqual(sent.returncode, 0, sent.stderr)
        catalogue = self.pages_json("tournaments-v1.json")
        names = {entry["id"]: entry["name"] for entry in catalogue["tournaments"]}
        self.assertEqual(names[941], "Corrected historical doubles tournament")
        self.assertEqual(names[944], "BTTC Şəxsi Reytinq Turniri")
        self.assertEqual({event: catalogue["firstListed"][event] for event in baseline["firstListed"]},
                         baseline["firstListed"])
        for directory, match_id in (("singles-index-v1", 81), ("doubles-index-v1", 82)):
            bucket = self.pages_json(f"{directory}/255.json")
            self.assertEqual((bucket["refreshedAt"], [row["id"] for row in bucket["matches"]]),
                             (original_refresh, [match_id]))
        self.assertEqual([message["data"] for message in self.requests], [{
            "eventId": "944", "name": "BTTC Şəxsi Reytinq Turniri",
            "publishedAt": str(int(self.modified.timestamp()) * 1000),
        }])

    def test_overlapping_publications_preserve_current_results_indexes_and_alert_receipts(self):
        for scheduled_first in (False, True):
            with self.subTest(scheduled_first=scheduled_first):
                # arrange
                self.live.unlink(missing_ok=True)
                self.set_index(941, 944)
                self.build(track_alerts=False)
                self.deploy(self.modified - timedelta(minutes=10))
                self.index_set(self.live_indexes, "2026-01-05T01:02:03Z", (81, 82))
                self.receipts.unlink(missing_ok=True)
                self.requests.clear()

                self.set_index(944)
                scheduled = self.scan("scheduled.json", previous=self.live)
                self.set_index(941)
                manual = self.scan("manual.json", previous=self.live)
                updated = self.directory / "updated-indexes"
                updated_refresh = "2026-01-06T04:05:06Z"
                pair_directory = {"schema": 1, "refreshedAt": updated_refresh, "pairs": [[
                    {"id": 14, "name": "Erhan Əliyev"}, {"id": 22, "name": "Elçin Mustafayev"},
                ]]}
                self.index_set(updated, updated_refresh, (91, 92), pairs=pair_directory)
                older = self.directory / "older-indexes"
                self.index_set(older, "2026-01-04T01:02:03Z", (71, 72))
                publications = [(scheduled, updated), (manual, None)]
                if not scheduled_first:
                    publications.reverse()

                # act
                results = []
                for scan, indexes in publications:
                    self.stage(scan, indexes)
                    results += [self.deploy_staged(self.modified + timedelta(minutes=1)), self.send()]
                self.stage(scheduled, older)
                results += [self.deploy_staged(self.modified + timedelta(minutes=1)), self.send()]

                # assert
                for result in results:
                    self.assertEqual(result.returncode, 0, result.stderr)
                catalogue = self.pages_json("tournaments-v1.json")
                self.assertEqual({entry["id"] for entry in catalogue["tournaments"]}, {7, 944, 993})
                self.assertLess(catalogue["firstListed"]["941"], catalogue["firstListed"]["944"])
                self.assertIn("944", catalogue["alertPublications"])
                self.assertEqual("941" in catalogue["alertPublications"], scheduled_first)
                self.assertCountEqual([message["data"]["eventId"] for message in self.requests],
                                      ["941", "944"] if scheduled_first else ["944"])
                for directory, match_id in (("singles-index-v1", 91), ("doubles-index-v1", 92)):
                    bucket = self.pages_json(f"{directory}/255.json")
                    self.assertEqual((bucket["refreshedAt"], [row["id"] for row in bucket["matches"]]),
                                     (updated_refresh, [match_id]))
                self.assertEqual(self.pages_json("doubles-index-v1/pairs.json"), pair_directory)

    def test_independent_publications_keep_the_latest_catalogue_and_both_indexes_in_either_order(self):
        for indexes_first in (False, True):
            with self.subTest(indexes_first=indexes_first):
                # arrange
                self.live.unlink(missing_ok=True)
                self.set_index(944)
                self.build(track_alerts=False)
                self.deploy(self.modified)
                baseline = self.pages_json("tournaments-v1.json")
                self.index_set(self.live_indexes, "2026-01-05T01:02:03Z", (81, 82))
                self.set_index()
                scan = self.scan("tournament-scan.json", previous=self.live)
                updated = self.directory / "updated-indexes"
                updated_refresh = "2026-01-06T04:05:06Z"
                self.index_set(updated, updated_refresh, (91, 92))
                older = self.directory / "older-indexes"
                self.index_set(older, "2026-01-04T01:02:03Z", (71, 72))
                updates = [(scan, None), (None, updated)]
                if indexes_first:
                    updates.reverse()

                # act
                verified = []
                deployments = []
                for tournament_scan, indexes in updates:
                    self.stage(tournament_scan, indexes)
                    deployments.append(json.loads((self.directory / "publication.json").read_bytes())["deploy"])
                    verified.append(self.deploy_staged(self.modified + timedelta(minutes=1)))
                self.stage(indexes=older)
                stale = json.loads((self.directory / "publication.json").read_bytes())

                # assert
                self.assertEqual(deployments, [True, True])
                for result in verified:
                    self.assertEqual(result.returncode, 0, result.stderr)
                self.assertFalse(stale["deploy"])
                catalogue = self.pages_json("tournaments-v1.json")
                self.assertEqual({entry["id"] for entry in catalogue["tournaments"]}, {7, 941, 944, 993})
                self.assertEqual({event: catalogue["firstListed"][event] for event in baseline["firstListed"]},
                                 baseline["firstListed"])
                for directory, match_id in (("singles-index-v1", 91), ("doubles-index-v1", 92)):
                    bucket = self.pages_json(f"{directory}/255.json")
                    self.assertEqual((bucket["refreshedAt"], [row["id"] for row in bucket["matches"]]),
                                     (updated_refresh, [match_id]))

    def test_failed_daily_refresh_leaves_both_live_indexes_when_tournaments_change(self):
        # arrange
        self.set_index(944)
        self.build(track_alerts=False)
        self.deploy(self.modified)
        original_refresh = "2026-01-05T01:02:03Z"
        self.index_set(self.live_indexes, original_refresh, (81, 82))
        (self.live_indexes / "players").write_text("<p>Player directory unavailable</p>", encoding="utf-8")
        self.set_index()
        scan = self.scan("tournament-scan.json", previous=self.live)
        failed_indexes = self.directory / "failed-indexes"

        # act
        failed = subprocess.run(
            [sys.executable, str(ROOT.parent / "singles-index/generate.py"), "--source", self.endpoint,
             str(failed_indexes / "singles-index-v1"), "--doubles-output", str(failed_indexes / "doubles-index-v1")],
            capture_output=True, text=True, timeout=10,
        )
        self.stage(scan)
        verified = self.deploy_staged(self.modified + timedelta(minutes=1))

        # assert
        self.assertNotEqual(failed.returncode, 0)
        self.assertIn("missing page content", failed.stderr)
        self.assertFalse(failed_indexes.exists())
        self.assertEqual(verified.returncode, 0, verified.stderr)
        catalogue = self.pages_json("tournaments-v1.json")
        self.assertIn(944, {entry["id"] for entry in catalogue["tournaments"]})
        for directory, match_id in (("singles-index-v1", 81), ("doubles-index-v1", 82)):
            bucket = self.pages_json(f"{directory}/255.json")
            self.assertEqual((bucket["refreshedAt"], [row["id"] for row in bucket["matches"]]),
                             (original_refresh, [match_id]))
        season = self.pages_json("singles-season-v1/255.json")
        self.assertEqual((season["refreshedAt"], season["matches"], season["doublesMatches"]),
                         (original_refresh, [verified_singles(81)], [verified_doubles(82)]))

    def test_index_only_publication_preserves_pending_alert_time_and_expiry(self):
        for age, eligible in ((timedelta(hours=1), True), (timedelta(hours=25), False)):
            with self.subTest(age=age):
                # arrange
                now = datetime.now(timezone.utc).replace(microsecond=0)
                first_publication = now - age
                self.live.unlink(missing_ok=True)
                self.receipts.unlink(missing_ok=True)
                self.requests.clear()
                self.set_index(944)
                self.build(track_alerts=False)
                self.deploy(first_publication - timedelta(minutes=1))
                self.index_set(self.live_indexes, "2026-01-05T01:02:03Z", (81, 82))
                self.set_index()
                scan = self.scan("tournament-scan.json", previous=self.live)
                self.stage(scan)
                # The tournament job stops after deployment and leaves no Firebase receipt.
                tournament = self.deploy_staged(first_publication)
                baseline = self.pages_json("tournaments-v1.json")
                updated = self.directory / "updated-indexes"
                self.index_set(updated, "2026-01-06T04:05:06Z", (91, 92))

                # act
                self.stage(indexes=updated)
                indexes = self.deploy_staged(now)
                requests_before_recovery = self.requests.copy()
                catalogue = self.pages_json("tournaments-v1.json")
                self.stage()
                recovered = self.verify_publication("publication.json")
                sent = self.send()

                # assert
                for result in (tournament, indexes, recovered, sent):
                    self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(requests_before_recovery, [])
                published_at = int(first_publication.timestamp()) * 1000
                self.assertIsNone(baseline["alertPublications"]["944"]["publishedAt"])
                self.assertEqual(catalogue, {
                    **baseline,
                    "alertPublications": {
                        **baseline["alertPublications"],
                        "944": {"name": "BTTC Şəxsi Reytinq Turniri", "publishedAt": published_at},
                    },
                })
                if eligible:
                    self.assertEqual([message["data"] for message in self.requests], [{
                        "eventId": "944", "name": "BTTC Şəxsi Reytinq Turniri", "publishedAt": str(published_at),
                    }])
                    self.assertAlmostEqual(int(self.requests[0]["android"]["ttl"][:-1]), 82800, delta=30)
                else:
                    self.assertEqual(self.requests, [])

    def test_recovery_restores_only_unresolved_medals_after_a_newer_scan_publishes(self):
        # arrange
        self.build(track_alerts=False)
        recovery = self.directory / "recovery.json"
        snapshot = json.loads(self.catalogue.read_bytes())
        snapshot.pop("doublesPodiumState", None)
        recovery.write_text(json.dumps(snapshot), encoding="utf-8")
        self.set_index(944, 993)
        for pair_id in (447, 413, 883):
            (self.fixtures / f"api/getDuoInfo-{pair_id}.json").unlink()
        self.build(track_alerts=False)
        published_at = self.modified - timedelta(minutes=5)
        self.deploy(published_at)
        self.build()
        self.deploy(published_at)
        baseline = json.loads(self.live.read_bytes())
        self.index_set(self.live_indexes, "2026-01-05T01:02:03Z", (81, 82))

        self.set_index(993)
        event = self.fixtures / "events/941.html"
        event.write_text(event.read_text(encoding="utf-8").replace("447", "1234"), encoding="utf-8")
        (self.fixtures / "api/getDuoInfo-1234.json").write_text(json.dumps({
            "player1Id": 40, "player1FullName": "Çingiz Nadirov",
            "player2Id": 1118, "player2FullName": "Əli Şəhgəldiyev",
            "resultsUrl": "/matches/results/duo/1234",
        }), encoding="utf-8")
        (self.fixtures / "api/getDuoInfo-413.json").write_text(json.dumps({
            "player2Id": 20,
            "resultsUrl": "/matches/results/duo/413",
        }), encoding="utf-8")
        (self.fixtures / "api/getDuoInfo-883.json").write_text(json.dumps({
            "player1Id": 144, "player2Id": 457, "resultsUrl": "/matches/results/duo/883",
        }), encoding="utf-8")
        scan = self.scan("recovery-scan.json", previous=self.live, recovery=recovery)
        self.index.write_text(self.index.read_text(encoding="utf-8").replace(
            "BTTC Qoşa Reytinq Turniri #120", "Corrected historical doubles tournament"), encoding="utf-8")
        detail = BeautifulSoup(event.read_text(encoding="utf-8"), "html.parser")
        detail.select_one('.duo-id[value="1234"]').decompose()
        event.write_text(str(detail), encoding="utf-8")
        newer_scan = self.scan("newer-scan.json", previous=self.live)
        self.stage(newer_scan)
        first_publication = published_at + timedelta(minutes=1)
        self.deploy_staged(first_publication)

        # act
        report = self.stage(scan, recovery=recovery)
        verified = self.deploy_staged(first_publication + timedelta(minutes=1))
        result = self.send()

        # assert
        self.assertEqual(verified.returncode, 0, verified.stderr)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(podium_ids(self.live, 941), {"gold": [40, 1118], "bronze": [457, 144]})
        catalogue = json.loads(self.live.read_bytes())
        names = {entry["id"]: entry["name"] for entry in catalogue["tournaments"]}
        self.assertEqual(set(names), {7, 941, 944})
        self.assertEqual(names[941], "Corrected historical doubles tournament")
        self.assertNotIn("993", catalogue["firstListed"])
        self.assertEqual({key: catalogue["firstListed"][key] for key in baseline["firstListed"]},
                         baseline["firstListed"])
        self.assertEqual({key: catalogue["alertPublications"][key] for key in baseline["alertPublications"]},
                         baseline["alertPublications"])
        self.assertEqual([message["data"]["eventId"] for message in self.requests], ["944"])
        self.assertEqual(self.requests[0]["data"]["publishedAt"], str(int(first_publication.timestamp()) * 1000))
        self.assertIn("Withheld after a confirmed pair change — 1", report)
        self.assertIn("Tournament 941 medalist IDs — gold 40/1118, bronze 144/457", report)

    def test_rollout_and_late_verification_survive_deployment_interruption_and_partial_firebase_failure(self):
        # arrange
        rollout = self.modified - timedelta(hours=2)
        first_publication = self.modified - timedelta(hours=1)
        event = self.fixtures / "events/944.html"
        event_page = event.read_text(encoding="utf-8")
        event.unlink()
        self.set_index(941)
        self.build(track_alerts=False)
        self.deploy(rollout)
        self.build()
        self.deploy(rollout)

        # act
        seeded = self.send()

        # assert
        self.assertEqual(seeded.returncode, 0, seeded.stderr)
        self.assertEqual(self.requests, [])

        # arrange
        event.write_text(event_page, encoding="utf-8")
        self.set_index()
        self.build()

        # act
        unpublished = self.send()

        # assert
        self.assertIn("does not match this run's build", unpublished.stderr)
        self.assertEqual(self.requests, [])

        # arrange
        # This deployment succeeds, but its runner stops before calling Firebase.
        self.deploy(first_publication)
        self.set_index(941)
        self.index.write_text(self.index.read_text(encoding="utf-8").replace(
            "BTTC Şəxsi Reytinq Turniri", "Corrected singles name"), encoding="utf-8")
        self.rejected.add("944")
        self.build()
        self.deploy(first_publication + timedelta(minutes=30))

        # act
        failed = self.send()

        # assert
        self.assertNotEqual(failed.returncode, 0)
        by_id = {message["data"]["eventId"]: message for message in self.requests}
        self.assertEqual(len(self.requests), 2)
        self.assertEqual(set(by_id), {"944", "941"})
        published_at = str(int(first_publication.timestamp()) * 1000)
        for event_id, name in [("944", "BTTC Şəxsi Reytinq Turniri"), ("941", "BTTC Qoşa Reytinq Turniri #120")]:
            self.assertEqual(by_id[event_id]["data"], {"eventId": event_id, "name": name, "publishedAt": published_at})
            self.assertEqual(by_id[event_id]["topic"], "tournament-results")
            self.assertEqual(by_id[event_id]["android"]["priority"], "high")
            self.assertAlmostEqual(int(by_id[event_id]["android"]["ttl"][:-1]), 82800, delta=30)

        # arrange
        self.requests.clear()
        self.rejected.clear()
        self.set_index()
        self.build()
        self.deploy(first_publication + timedelta(minutes=45))

        # act
        recovered = self.send()
        repeated = self.send()

        # assert
        self.assertEqual(recovered.returncode, 0, recovered.stderr)
        self.assertEqual(repeated.returncode, 0, repeated.stderr)
        self.assertEqual([message["data"] for message in self.requests], [by_id["944"]["data"]])

    def test_a_failed_deployment_can_retry_earlier_live_publications(self):
        # arrange
        rollout = self.modified - timedelta(hours=2)
        first_publication = self.modified - timedelta(hours=1)
        self.set_index(941, 944)
        self.build(track_alerts=False)
        self.deploy(rollout)
        self.set_index(941)
        self.build()
        self.deploy(first_publication)
        self.index_set(self.live_indexes, "2026-01-05T01:02:03Z", (81, 82))
        self.set_index()
        pending = self.scan("unpublished-scan.json", previous=self.live)
        self.stage(pending)
        prior = json.loads((self.directory / "previous-publication.json").read_bytes())

        # act
        unverified = self.verify_publication("publication.json")
        verified = self.verify_publication("previous-publication.json")
        sent = self.send(check_digest=False, options=("--sha256", prior["catalogueSha256"]))

        # assert
        self.assertIn("does not match this run's build", unverified.stderr)
        self.assertEqual(verified.returncode, 0, verified.stderr)
        self.assertEqual(sent.returncode, 0, sent.stderr)
        self.assertEqual([message["data"]["eventId"] for message in self.requests], ["944"])

    def test_pending_sends_expire_from_first_publication_even_after_a_new_deployment(self):
        # arrange
        first_publication = self.modified - timedelta(hours=24)
        self.set_index(944)
        self.build(track_alerts=False)
        self.deploy(first_publication - timedelta(minutes=1))
        self.set_index()
        self.build()
        self.deploy(first_publication)
        self.build()
        self.deploy(first_publication + timedelta(hours=24))

        # act
        expired = self.send()

        # assert
        self.assertEqual(expired.returncode, 0, expired.stderr)
        self.assertEqual(self.requests, [])

    def test_isolated_publication_uses_the_firebase_test_topic(self):
        # arrange
        first_publication = self.modified - timedelta(minutes=1)
        self.set_index(941, 944)
        self.build(track_alerts=False)
        self.deploy(first_publication - timedelta(minutes=1))
        self.set_index(941)
        self.build()
        self.deploy(first_publication)

        # act
        result = self.send(options=("--test-topic",))

        # assert
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual([(message["topic"], message["data"]) for message in self.requests], [
            ("tournament-results-test", {
                "eventId": "944",
                "name": "BTTC Şəxsi Reytinq Turniri",
                "publishedAt": str(int(first_publication.timestamp()) * 1000),
            }),
        ])

    def test_unavailable_deployment_cannot_send_alerts(self):
        # arrange
        self.set_index(941, 944)
        self.build(track_alerts=False)
        self.deploy(self.modified - timedelta(minutes=1))
        self.set_index(941)
        self.build()
        self.live.unlink()

        # act
        unavailable = self.send()

        # assert
        self.assertNotEqual(unavailable.returncode, 0)
        self.assertIn("does not match this run's build", unavailable.stderr)
        self.assertEqual(self.requests, [])
