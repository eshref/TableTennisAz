import json
import os
import subprocess
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from itertools import chain, repeat
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import Thread


class PagesArtifactReadinessTest(unittest.TestCase):
    def run_gate(self, responses):
        requests = []
        remaining = chain(responses, repeat((200, [])))

        class ArtifactApi(BaseHTTPRequestHandler):
            def do_GET(self):
                requests.append(self.path)
                status, artifacts = next(remaining)
                self.send_response(status)
                self.end_headers()
                self.wfile.write(json.dumps({"artifacts": artifacts}).encode())

            def log_message(self, format, *args):
                pass

        with ThreadingHTTPServer(("127.0.0.1", 0), ArtifactApi) as server, TemporaryDirectory() as directory:
            thread = Thread(target=server.serve_forever, daemon=True)
            thread.start()
            try:
                gh = Path(directory) / "gh"
                gh.write_text(
                    '#!/usr/bin/env bash\n'
                    '[[ "$1 $2 $3 $5" == "api --method GET -f" ]] || exit 1\n'
                    'exec curl --fail --silent --show-error --get --data-urlencode "$6" "$ARTIFACT_API/$4"\n'
                )
                gh.chmod(0o755)
                result = subprocess.run(
                    ["bash", str(Path(__file__).with_name("wait-for-pages-artifact"))],
                    env=dict(os.environ, PATH=f"{directory}{os.pathsep}{os.environ['PATH']}",
                             ARTIFACT_API=f"http://127.0.0.1:{server.server_port}",
                             GITHUB_REPOSITORY="example/project", GITHUB_RUN_ID="123",
                             PAGES_ARTIFACT_NAME="github-pages-2", PAGES_ARTIFACT_ID="408"),
                    capture_output=True, text=True, timeout=40,
                )
            finally:
                server.shutdown()
                thread.join()
        return result, requests

    def test_waits_through_an_api_error_and_ignores_other_artifacts(self):
        other_artifacts = [
            {"id": 409, "name": "github-pages-2", "expired": False},
            {"id": 408, "name": "github-pages-1", "expired": False},
            {"id": 408, "name": "github-pages-2", "expired": True},
        ]
        uploaded = {"id": 408, "name": "github-pages-2", "expired": False}

        result, requests = self.run_gate([(503, []), (200, other_artifacts), (200, [uploaded])])

        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(requests, ["/repos/example/project/actions/runs/123/artifacts?name=github-pages-2"] * 3)

    def test_blocks_deployment_when_the_artifact_remains_missing(self):
        result, requests = self.run_gate([])

        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(
            "Could not confirm Pages artifact github-pages-2 (ID 408) through the Actions API within 30 seconds",
            result.stdout,
        )
        self.assertGreater(len(requests), 1)
