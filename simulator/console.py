"""The console: a plain HTTP server, and telemetry pushed over SSE.

Telemetry only ever flows one way, so Server-Sent Events are enough and need
no handshake and no framing. Key presses come back up as ordinary POSTs. The
page itself is a Vite project under web/, built into web/dist.

The car's own two feeds, the picture and the pose, are relayed here as well.
That is what lets the whole bench live behind a single port: hosted, there is
one address to publish and no second origin for a browser to be refused by.
"""

from __future__ import annotations

import contextlib
import json
import mimetypes
import shutil
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any

from contract.protocol import VIDEO_PORT
from simulator.bench import Bench

WEB_ROOT = Path(__file__).with_name("web") / "dist"
SNAPSHOT_PERIOD_S = 0.1
RELAYED = frozenset({"/world", "/stream", "/pairing", "/pairing.svg"})


class ConsoleNotBuilt(SystemExit):
    def __init__(self) -> None:
        super().__init__(
            f"the console has not been built yet: {WEB_ROOT} is missing.\n"
            "Run `make console` once (it needs bun), or use `make pilot` instead."
        )


def _served_file(path: str) -> Path:
    """Resolve a request path inside web/dist, refusing anything above it."""
    root = WEB_ROOT.resolve()
    # Containment is checked before the path is touched: asking whether a file
    # outside the root is a directory already answers a question we owe nobody.
    candidate = (root / path.lstrip("/")).resolve()
    if not candidate.is_relative_to(root):
        raise FileNotFoundError(path)
    if candidate.is_dir():
        candidate = candidate / "index.html"
    return candidate


def make_handler(
    bench: Bench, car_host: str, car_port: int = VIDEO_PORT
) -> type[BaseHTTPRequestHandler]:
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, format: str, *args: Any) -> None:
            pass

        def _headers(self, status: int, content_type: str, length: int | None = None) -> None:
            self.send_response(status)
            self.send_header("Content-Type", content_type)
            if length is None:
                self.send_header("Cache-Control", "no-store")
            else:
                self.send_header("Content-Length", str(length))
            self.end_headers()

        def _stream_events(self) -> None:
            self._headers(200, "text/event-stream")
            try:
                while bench.running:
                    payload = json.dumps(bench.snapshot())
                    self.wfile.write(f"data: {payload}\n\n".encode())
                    self.wfile.flush()
                    time.sleep(SNAPSHOT_PERIOD_S)
            except (BrokenPipeError, ConnectionResetError):
                pass

        def _serve_file(self) -> None:
            try:
                target = _served_file(self.path.split("?")[0])
                body = target.read_bytes()
            except (FileNotFoundError, OSError):
                self._headers(404, "text/plain", 0)
                return
            kind, _ = mimetypes.guess_type(target.name)
            self._headers(200, kind or "application/octet-stream", len(body))
            self.wfile.write(body)

        def _relay(self, car_url: str) -> None:
            try:
                # nosemgrep: dynamic-urllib-use-detected
                upstream = urllib.request.urlopen(car_url, timeout=5)
            except urllib.error.HTTPError as refusal:
                self._headers(refusal.code, "text/plain", 0)
                return
            except (urllib.error.URLError, OSError):
                self._headers(502, "text/plain", 0)
                return
            with upstream:
                declared = upstream.headers.get("Content-Length")
                self.send_response(200)
                self.send_header(
                    "Content-Type", upstream.headers.get("Content-Type", "text/plain")
                )
                self.send_header("Cache-Control", "no-store")
                if declared is None:
                    self.close_connection = True
                else:
                    self.send_header("Content-Length", declared)
                self.end_headers()
                with contextlib.suppress(BrokenPipeError, ConnectionResetError, OSError):
                    shutil.copyfileobj(upstream, self.wfile, 4096)

        def do_GET(self) -> None:
            if self.path.startswith("/events"):
                self._stream_events()
            elif (route := self.path.split("?")[0]) in RELAYED:
                self._relay(f"http://{car_host}:{car_port}{route}")
            else:
                self._serve_file()

        def do_POST(self) -> None:
            if self.path != "/input":
                self._headers(404, "text/plain", 0)
                return
            length = int(self.headers.get("Content-Length", "0"))
            try:
                body = json.loads(self.rfile.read(length) or b"{}")
            except ValueError:
                self._headers(400, "text/plain", 0)
                return
            if isinstance(body.get("held"), list):
                bench.hold([str(key) for key in body["held"]])
            if isinstance(body.get("press"), str):
                bench.press(body["press"])
            self._headers(204, "text/plain", 0)

    return Handler


def serve(
    bench: Bench,
    port: int,
    car_host: str = "127.0.0.1",
    bind_host: str = "127.0.0.1",
    car_port: int = VIDEO_PORT,
) -> ThreadingHTTPServer:
    if not (WEB_ROOT / "index.html").exists():
        raise ConsoleNotBuilt
    server = ThreadingHTTPServer((bind_host, port), make_handler(bench, car_host, car_port))
    server.daemon_threads = True
    return server
