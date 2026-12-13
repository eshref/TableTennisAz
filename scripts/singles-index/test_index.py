import json
import subprocess
import sys
import tempfile
import unittest
from contextlib import contextmanager
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from shutil import copytree, rmtree
from threading import Thread
from urllib.parse import urlsplit
from urllib.request import urlopen
from zoneinfo import ZoneInfo


GENERATOR = Path(__file__).with_name("generate.py")
PAGES = GENERATOR.parent.parent / "tournament-catalogue/publish_pages.py"
DAY = f"12 Nov. {datetime.now(ZoneInfo('Asia/Baku')).year}"


def results(*rows, pages=""):
    return f'<main id="center"><div class="matches-box">{"".join(rows)}</div>{pages}</main>'


def row(match, team=False, doubles=False):
    kind, side = ("team-matches-match", "col-5") if team else ("match-box", "col-3")
    partner = "<div>Teammate</div>" if doubles else ""
    return (f'<a href="/matches/{match}"><div class="{kind}">'
            f'<div class="{side}"><div>Əşrəf Səfərov</div>{partner}</div>'
            f'<div class="{side}"><div>Etibar Yunusov</div>{partner}</div></div></a>')


def details(left=15, right=20, score=(3, 1), event="Liqa"):
    return f"""<main id="center"><div class="match-players-box">
      <div class="match-player-box"><a href="/players/{left}">
        <span class="match-player-name">Əşrəf Səfərov</span></a></div>
      <div class="match-date">{DAY}</div><div class="match-tournament">{event}</div>
      <div class="match-player-score">{score[0]}</div><div class="match-player-score">{score[1]}</div>
      <div class="match-player-box"><a href="/players/{right}">
        <span class="match-player-name">Etibar Yunusov</span></a></div>
    </div></main>"""


def doubles(left, right, event_name="Liqa"):
    def side(players):
        return '<div class="match-player-box">' + "".join(
            f'<a href="/players/{identity}"><span class="match-player-name">{name}</span></a>'
            for identity, name in players) + '</div>'

    return (f'<main id="center"><div class="match-players-box">{side(left)}'
            f'<div class="match-date">{DAY}</div><div class="match-tournament">{event_name}</div>'
            '<div class="match-player-score">3</div><div class="match-player-score">1</div>'
            f'{side(right)}</div></main>')


def ranking(*rows):
    return '<main id="center"><div class="ranking-page-list">' + "".join(
        f'<div><div class="rank-duo-box-main"><div class="rank-position">#{position}</div>'
        f'<div class="duo-id">{identity}</div></div></div>' for position, identity in rows) + '</div></main>'


def ranked_pair(identity, first, second):
    payload = {"resultsUrl": f"/matches/results/duo/{identity}"}
    for number, (profile, name) in enumerate((first, second), 1):
        payload[f"player{number}Id"] = profile
        payload[f"player{number}FullName"] = name
    return json.dumps(payload)


def pagination(path, *numbers):
    return '<ul class="pagination">' + "".join(
        f'<li><a href="{path}?page={n}">{n}</a></li>' for n in numbers) + '</ul>'


@contextmanager
def website(pages):
    class Handler(BaseHTTPRequestHandler):
        def do_GET(self):
            path = urlsplit(self.path)
            page = pages.get(path.path if path.query.startswith("check=") else self.path)
            self.send_response(200 if page is not None else 404)
            self.end_headers()
            if page is not None:
                self.wfile.write(page.encode())

        def log_message(self, *args):
            pass

    with ThreadingHTTPServer(("127.0.0.1", 0), Handler) as server:
        thread = Thread(target=server.serve_forever)
        thread.start()
        try:
            yield f"http://127.0.0.1:{server.server_port}"
        finally:
            server.shutdown()
            thread.join()


class DailySinglesIndexTest(unittest.TestCase):
    def test_publishes_verified_singles_and_retains_publication_after_failed_refresh(self):
        # arrange
        duels = "/matches/duellos"
        event = "/matches/results/event/7"
        history = "/matches/results/player/15"
        directory = ('<main id="center"><div class="ranking-page-list">'
                     '<a href="/players/15">Əşrəf Səfərov</a></div></main>')
        legacy_not_found = '<div class="not-found-page"><div class="page-not-found-div">Səhifə mövcud deyil</div></div>'
        not_found = ('<main class="wrap"><div class="not-found panel">'
                     '<h1>Xəta baş verdi</h1><p>Ünvanı yoxlayın və ya baş səhifəyə qayıdın.</p>'
                     '</div></main>')
        pages = {
            "/players?level=amateur": directory,
            "/players?level=pro": directory,
            "/matches/results": f'<main id="center"><div class="tournament-list">'
                                f'<a href="{event}"><span class="tournament-title">Liqa</span></a></div></main>',
            duels: results(row(11), pages=pagination(duels, 2, 3)),
            duels + "?page=2": results(row(12)),
            duels + "?page=3": results(row(13)),
            event: results(row(14), pages=pagination(event, 2, 3)),
            event + "?page=2": results('<div class="team-match-box"><div class="child-matches-group">'
                                      + row(15, team=True) + row(16, team=True) + '</div></div>'),
            event + "?page=3": results('<div class="team-match-box"><div class="child-matches-group"></div></div>'),
            history: results(row(11), row(14), row(15), pages=pagination(history, 2)),
            history + "?page=2": results(row(17)),
            "/matches/results/player/20": results(row(19)),
            "/matches/results/player/115": not_found,
            "/players/115": not_found,
            "/matches/11": details(event="Duello"),
            "/matches/12": details(event="Duello"),
            "/matches/13": details(event="Duello"),
            "/matches/14": details(),
            "/matches/15": details(),
            "/matches/16": details(left=115),
            "/matches/17": details(),
            "/matches/19": details(),
        }

        with tempfile.TemporaryDirectory() as temporary, website(pages) as source:
            output = Path(temporary) / "singles-index-v1"
            shard = output / "15.json"

            def refresh():
                return subprocess.run([sys.executable, str(GENERATOR), "--source", source, str(output)],
                                      capture_output=True, text=True)

            # act
            first = refresh()

            # assert
            self.assertEqual(first.returncode, 0, first.stderr)
            published = json.loads(shard.read_text())
            self.assertEqual(set(row["id"] for row in published["matches"]), {11, 12, 13, 14, 15, 17, 19})
            self.assertEqual(len(published["matches"]), 7)
            team_game = next(row for row in published["matches"] if row["id"] == 15)
            self.assertEqual((team_game["date"], team_game["eventId"], team_game["event"]), (DAY, 7, "Liqa"))
            self.assertTrue(all(row["left"]["id"] == 15 and row["right"]["id"] == 20
                                for row in published["matches"]))
            self.assertEqual([(row["id"], row["event"]) for row in published["matches"] if row["duel"]],
                             [(11, "Duello"), (12, "Duello"), (13, "Duello")])
            namesake = json.loads((output / "20.json").read_text())["matches"]
            self.assertEqual([(row["id"], row["left"]["id"]) for row in namesake], [(16, 115)])
            self.assertEqual(json.loads((output / "0.json").read_text())["matches"], [])

            # arrange
            pages["/matches/15"] = details(score=(2, 3))
            pages[history + "?page=2"] = results(row(17), row(18))
            pages["/matches/18"] = details()

            # act
            corrected = refresh()

            # assert
            self.assertEqual(corrected.returncode, 0, corrected.stderr)
            updated = json.loads(shard.read_text())
            self.assertGreater(updated["refreshedAt"], published["refreshedAt"])
            self.assertEqual({row["id"]: row["score"] for row in updated["matches"]},
                             {11: "3-1", 12: "3-1", 13: "3-1", 14: "3-1", 15: "2-3", 17: "3-1", 18: "3-1", 19: "3-1"})
            snapshot = {path.name: path.read_bytes() for path in output.iterdir()}
            self.assertEqual(len(snapshot), 256)
            self.assertEqual({json.loads(shard)["refreshedAt"] for shard in snapshot.values()},
                             {updated["refreshedAt"]})

            # arrange
            del pages[event + "?page=2"]

            # act
            failed = refresh()

            # assert
            self.assertNotEqual(failed.returncode, 0)
            self.assertIn(event + "?page=2", failed.stderr)
            self.assertEqual({path.name: path.read_bytes() for path in output.iterdir()}, snapshot)

            # arrange
            pages[event + "?page=2"] = results(row(15, team=True), row(16, team=True))
            pages[history] = results("<div>The player history is unavailable</div>")

            # act
            malformed = refresh()

            # assert
            self.assertNotEqual(malformed.returncode, 0)
            self.assertIn(history + ": unrecognized result list", malformed.stderr)
            self.assertEqual({path.name: path.read_bytes() for path in output.iterdir()}, snapshot)

            # arrange
            pages[history] = results(row(11))
            pages["/players/20"] = '<main id="center">Etibar Yunusov</main>'

            for markup, missing_page in (("legacy", legacy_not_found), ("current", not_found)):
                with self.subTest(markup=markup):
                    # arrange
                    pages["/matches/results/player/20"] = missing_page

                    # act
                    missing_history = refresh()

                    # assert
                    self.assertNotEqual(missing_history.returncode, 0)
                    self.assertIn("/matches/results/player/20: source page not found", missing_history.stderr)
                    self.assertEqual({path.name: path.read_bytes() for path in output.iterdir()}, snapshot)

    def test_publishes_doubles_from_later_duel_tournament_and_historical_player_pages(self):
        # arrange
        duels = "/matches/duellos"
        event = "/matches/results/event/7"
        history = "/matches/results/player/15"
        older_player = "/matches/results/player/30"
        directory = ('<main id="center"><div class="ranking-page-list">'
                     '<a href="/players/15">Əşrəf Səfərov</a></div></main>')

        left = [(15, "Əşrəf Səfərov"), (30, "Tarixi tərəfdaş")]
        right = [(20, "Etibar Yunusov"), (21, "Digər tərəfdaş")]
        pages = {
            "/players?level=amateur": directory,
            "/players?level=pro": directory,
            "/matches/results": f'<main id="center"><div class="tournament-list">'
                                f'<a href="{event}"><span class="tournament-title">Liqa</span></a></div></main>',
            duels: results(row(11), row(12), row(13), pages=pagination(duels, 2)),
            duels + "?page=2": results(row(31, doubles=True)),
            event: results(row(14), row(32, doubles=True), pages=pagination(event, 2)),
            event + "?page=2": results('<div class="team-match-box"><div class="child-matches-group">'
                                        + row(33, team=True, doubles=True) + row(34, team=True, doubles=True)
                                        + '</div></div>'),
            history: results(row(31, doubles=True), row(33, doubles=True)),
            older_player: results(row(31, doubles=True), pages=pagination(older_player, 2)),
            older_player + "?page=2": results(row(35, doubles=True)),
            "/matches/results/player/20": results(),
            "/matches/results/player/21": results(),
            "/matches/results/player/130": results(),
            "/matches/11": details(score=(1, 4), event="Duello"),
            "/matches/12": details(event="Duello").replace(DAY, f"31 Dec. {int(DAY[-4:]) - 1}"),
            "/matches/13": details(left=115, right=121, score=(4, 2), event="Duello"),
            "/matches/14": details(),
            "/matches/results/player/115": results(),
            "/matches/results/player/121": results(),
            "/matches/31": doubles(left, right, "Duello"),
            "/matches/32": doubles(right, left[::-1]),
            "/matches/33": doubles(left, right),
            "/matches/34": doubles([(15, "Əşrəf Səfərov"), (130, "Tarixi tərəfdaş")], right),
            "/matches/35": doubles(left, right),
            "/players/duos": ranking((2, 101)),
            "/api/getDuoInfo?id=101": ranked_pair(101, *reversed(left)),
        }

        with tempfile.TemporaryDirectory() as temporary, website(pages) as source:
            singles = Path(temporary) / "singles-index-v1"
            output = Path(temporary) / "doubles-index-v1"

            # act
            refresh = subprocess.run([sys.executable, str(GENERATOR), "--source", source, str(singles),
                                      "--doubles-output", str(output)], capture_output=True, text=True)

            # assert
            self.assertEqual(refresh.returncode, 0, refresh.stderr)
            published = json.loads((output / "15.json").read_text())
            self.assertEqual([match["id"] for match in published["matches"]], [31, 32, 33, 34, 35])
            duel, archive, team, namesake, older = published["matches"]
            self.assertTrue(duel["duel"])
            self.assertEqual([player["id"] for player in archive["left"]], [20, 21])
            self.assertEqual([player["id"] for player in archive["right"]], [30, 15])
            self.assertEqual((team["eventId"], team["event"], team["date"], team["score"]), (7, "Liqa", DAY, "3-1"))
            self.assertEqual(namesake["left"][1], {"id": 130, "name": "Tarixi tərəfdaş"})
            self.assertEqual(older["left"][1], {"id": 30, "name": "Tarixi tərəfdaş"})
            self.assertEqual(json.loads((output / "0.json").read_text())["matches"], [])
            self.assertEqual(len(list(output.glob('[0-9]*.json'))), 256)
            singles_shard = json.loads((singles / "15.json").read_text())
            self.assertEqual([match["id"] for match in singles_shard["matches"]], [11, 12, 14])
            self.assertEqual(singles_shard["refreshedAt"], published["refreshedAt"])
            directory = json.loads((output / "pairs.json").read_text())
            self.assertEqual((directory["schema"], directory["refreshedAt"]), (1, published["refreshedAt"]))
            self.assertCountEqual(directory["pairs"], [
                [{"id": 15, "name": "Əşrəf Səfərov"}, {"id": 30, "name": "Tarixi tərəfdaş"}],
                [{"id": 15, "name": "Əşrəf Səfərov"}, {"id": 130, "name": "Tarixi tərəfdaş"}],
                [{"id": 20, "name": "Etibar Yunusov"}, {"id": 21, "name": "Digər tərəfdaş"}],
            ])

            # arrange
            staged = Path(temporary) / "site"
            staged.mkdir()
            metadata = staged / "publication.json"
            subprocess.run([sys.executable, str(GENERATOR), "--source", source, "--ranking-only",
                            str(output / "ranking.json")], capture_output=True, text=True, check=True)
            live = {"/tournaments-v1.json": json.dumps({"version": 1, "tournaments": []})}
            for index in (singles, output):
                for bucket in range(256):
                    live[f"/{index.name}/{bucket}.json"] = json.dumps({
                        "schema": 1, "bucket": bucket, "refreshedAt": "2000-01-01T00:00:00Z", "matches": [],
                    })

            # act
            with website(live) as pages:
                deployment = subprocess.run([sys.executable, str(PAGES), "stage", "--pages", pages,
                                             "--output", str(staged), "--metadata", str(metadata), "--wait", "0",
                                             "--indexes", temporary], capture_output=True, text=True)

            # assert
            self.assertEqual(deployment.returncode, 0, deployment.stderr)
            season = staged / "singles-season-v1"
            coverage = json.loads((season / "index.json").read_text())
            self.assertEqual(coverage["players"], {"15": 1, "20": 1})
            self.assertEqual(coverage["doublesPlayers"], {"15": 4, "20": 4, "21": 4, "30": 3, "130": 1})
            self.assertEqual(coverage["duelPlayers"], {"15": 2, "20": 2, "21": 1, "30": 1, "115": 1, "121": 1})
            etibar = json.loads((season / "20.json").read_text())
            self.assertEqual([match["id"] for match in etibar["matches"]], [14])
            self.assertEqual([match["id"] for match in etibar["doublesMatches"]], [32, 33, 34, 35])
            self.assertEqual([(match["id"], match["duel"], match["right"], match["score"])
                              for match in etibar["duelMatches"]],
                             [(11, True, {"id": 20, "name": "Etibar Yunusov"}, "1-4"),
                              (31, True, [{"id": 20, "name": "Etibar Yunusov"},
                                          {"id": 21, "name": "Digər tərəfdaş"}], "3-1")])
            duel_only = json.loads((season / "115.json").read_text())
            self.assertEqual(duel_only["matches"], [])
            self.assertEqual([match["id"] for match in duel_only["duelMatches"]], [13])
            player = json.loads((season / "15.json").read_text())
            self.assertEqual((player["playerId"], player["refreshedAt"], [match["id"] for match in player["matches"]]),
                             (15, published["refreshedAt"], [14]))
            self.assertEqual([(match["id"], [p["id"] for p in match["left"]],
                               [p["id"] for p in match["right"]], match["score"])
                              for match in player["doublesMatches"]],
                             [(32, [20, 21], [30, 15], "3-1"), (33, [15, 30], [20, 21], "3-1"),
                              (34, [15, 130], [20, 21], "3-1"), (35, [15, 30], [20, 21], "3-1")])
            self.assertEqual([match["id"] for match in json.loads((season / "30.json").read_text())["doublesMatches"]],
                             [32, 33, 35])
            self.assertEqual([match["id"] for match in json.loads((season / "130.json").read_text())["doublesMatches"]],
                             [34])
            self.assertEqual(json.loads((staged / "doubles-index-v1/pairs.json").read_text())["rankedPositions"], [2])

    def test_pages_keeps_publishing_matches_during_doubles_ranking_outages_and_recovers(self):
        # arrange
        event = "/matches/results/event/7"
        ranking_path = "/players/duos"
        ranked_only_detail = "/api/getDuoInfo?id=102"
        ranked_in_history = [(15, "Zaur Əliyev"), (16, "Nihad Quliyev")]
        ranked_only = [(80, "Şahin Hüseynov"), (81, "Emin İsmayılov")]
        historical = [(20, "Əli Məmmədov"), (21, "Cavid Qasımov")]
        newly_discovered = [(28, "Elçin Mustafayev"), (29, "Erhan Əliyev")]
        players = '<main id="center"><div class="ranking-page-list"><a href="/players/15">Zaur</a></div></main>'
        source_pages = {
            "/players?level=amateur": players,
            "/players?level=pro": players,
            "/matches/results": f'<main id="center"><div class="tournament-list">'
                                f'<a href="{event}"><span class="tournament-title">Liqa</span></a></div></main>',
            "/matches/duellos": results(row(10)),
            "/matches/10": details(event="Duello"),
            event: results(row(31, doubles=True)),
            "/matches/31": doubles(ranked_in_history, historical),
        }
        for profile in (15, 16, 20, 21, 28, 29):
            source_pages[f"/matches/results/player/{profile}"] = results()
        live_pages = {"/tournaments-v1.json": json.dumps({"version": 1, "tournaments": []})}
        for index in ("singles-index-v1", "doubles-index-v1"):
            for bucket in range(256):
                live_pages[f"/{index}/{bucket}.json"] = json.dumps({
                    "schema": 1, "bucket": bucket, "refreshedAt": "2026-01-05T01:02:03Z", "matches": [],
                })

        with (tempfile.TemporaryDirectory() as temporary, website(source_pages) as source,
              website(live_pages) as pages):
            output = Path(temporary)
            indexes = output / "indexes"
            older_indexes = output / "older-indexes"
            staged = output / "staged"
            metadata = output / "publication.json"
            pair_path = "/doubles-index-v1/pairs.json"

            def run(*arguments):
                result = subprocess.run([sys.executable, *map(str, arguments)], capture_output=True, text=True,
                                        timeout=40)
                if result.returncode:
                    raise RuntimeError(result.stderr)

            def deploy(*arguments):
                rmtree(staged, ignore_errors=True)
                staged.mkdir()
                run(PAGES, "stage", "--pages", pages, "--output", staged, "--metadata", metadata, "--wait", 0,
                    *arguments)
                live_pages.clear()
                live_pages.update({f"/{path.relative_to(staged)}": path.read_text(encoding="utf-8")
                                   for path in staged.rglob("*.json")})
                run(PAGES, "verify", "--pages", pages, "--metadata", metadata, "--wait", 0)

            def generate_indexes():
                run(GENERATOR, "--source", source, indexes / "singles-index-v1",
                    "--doubles-output", indexes / "doubles-index-v1")

            def observe_ranking(artifact):
                return subprocess.run([sys.executable, str(GENERATOR), "--source", source, "--ranking-only",
                                       str(artifact / "doubles-index-v1/ranking.json")],
                                      capture_output=True, text=True, timeout=10)

            def refresh():
                generate_indexes()
                observation = observe_ranking(indexes)
                deploy("--indexes", indexes)
                return observation

            def read(path):
                with urlopen(pages + path, timeout=5) as response:
                    return json.load(response)

            def pairs(directory):
                return [[player["id"] for player in pair] for pair in directory["pairs"]]

            # act
            unavailable = refresh()
            first = read(pair_path)

            # assert
            self.assertNotEqual(unavailable.returncode, 0)
            self.assertIsNone(first["rankingObservedAt"])
            self.assertEqual(first["rankedPositions"], [])
            self.assertEqual(pairs(first), [[20, 21], [15, 16]])
            self.assertEqual([match["id"] for match in read("/doubles-index-v1/15.json")["matches"]], [31])

            # arrange
            source_pages[ranking_path] = ranking((2, 102), (8, 101), (12, 103))
            source_pages[ranked_only_detail] = ranked_pair(102, *ranked_only)
            source_pages["/api/getDuoInfo?id=101"] = ranked_pair(101, *reversed(ranked_in_history))
            source_pages["/api/getDuoInfo?id=103"] = ranked_pair(103, *reversed(historical))

            # act
            observed = refresh()
            ranked = read(pair_path)

            # assert
            self.assertEqual(observed.returncode, 0, observed.stderr)
            self.assertIsNotNone(ranked["rankingObservedAt"])
            self.assertEqual(ranked["rankedPositions"], [2, 8, 12])
            self.assertEqual(pairs(ranked), [[80, 81], [16, 15], [21, 20]])

            # arrange
            del source_pages[ranked_only_detail]
            source_pages[event] = results(row(31, doubles=True), row(32, doubles=True))
            source_pages["/matches/32"] = doubles(newly_discovered, historical)
            copytree(indexes, older_indexes)
            stale_ranking = (older_indexes / "doubles-index-v1/ranking.json").read_bytes()
            scan = output / "scan.json"
            scan.write_text(json.dumps({"observedAt": 123, "eventIds": [7], "verified": []}))

            # act
            failed = refresh()
            outage = read(pair_path)
            deploy("--scan", scan)

            # assert
            self.assertNotEqual(failed.returncode, 0)
            self.assertGreater(outage["refreshedAt"], ranked["refreshedAt"])
            self.assertEqual(outage["rankingObservedAt"], ranked["rankingObservedAt"])
            self.assertEqual(outage["rankedPositions"], [2, 8, 12])
            self.assertEqual(pairs(outage), [[80, 81], [16, 15], [21, 20], [28, 29]])
            self.assertEqual(read(pair_path), outage)
            self.assertEqual(read("/tournaments-v1.json")["sourceObservedAt"], 123)
            self.assertEqual([match["id"] for match in read("/doubles-index-v1/20.json")["matches"]], [32])
            self.assertEqual(read("/singles-index-v1/15.json")["refreshedAt"], outage["refreshedAt"])

            # arrange
            source_pages[ranking_path] = ranking((1, 101), (6, 102))
            source_pages[ranked_only_detail] = ranked_pair(102, *ranked_only)

            # act
            observation = observe_ranking(older_indexes)
            deploy("--indexes", older_indexes)
            recovered = read(pair_path)

            # assert
            self.assertEqual(observation.returncode, 0, observation.stderr)
            self.assertGreater(recovered["rankingObservedAt"], outage["rankingObservedAt"])
            self.assertEqual(recovered["refreshedAt"], outage["refreshedAt"])
            self.assertEqual(recovered["rankedPositions"], [1, 6])
            self.assertEqual(pairs(recovered), [[16, 15], [80, 81], [28, 29], [20, 21]])
            self.assertEqual([match["id"] for match in read("/doubles-index-v1/20.json")["matches"]], [32])

            # arrange
            generate_indexes()
            (indexes / "doubles-index-v1/ranking.json").write_bytes(stale_ranking)

            # act
            deploy("--indexes", indexes)
            refreshed = read(pair_path)

            # assert
            self.assertGreater(refreshed["refreshedAt"], recovered["refreshedAt"])
            self.assertEqual(refreshed["rankingObservedAt"], recovered["rankingObservedAt"])
            self.assertEqual(refreshed["rankedPositions"], [1, 6])
            self.assertEqual(pairs(refreshed), pairs(recovered))
