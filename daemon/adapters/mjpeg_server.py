"""MJPEG over HTTP, the fallback video path of section 8 of the contract.

    http://<car>:8081/stream    the picture
    http://<car>:8081/world     where the car thinks it is, for the bench

It is heavier and slower than WebRTC and it is kept anyway: it works in an
hour, it works through anything that lets HTTP through, and on the day of the
demonstration a picture that arrives late beats a picture that never arrives.

The pose is served here rather than added to the telemetry message: a
position is something a simulator knows and a real car does not, so it has no
business in a contract the three projects share.
"""

from __future__ import annotations

import json
import logging
import threading
import time
from collections.abc import Callable
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any

from daemon.ports import VideoSource

logger = logging.getLogger("rc.video")

BOUNDARY = "rcframe"
STREAM_PATH = "/stream"
WORLD_PATH = "/world"
WORLD_PERIOD_S = 0.1

# What the car is: a snapshot the bench can draw without asking anything else.
WorldSnapshot = Callable[[], dict[str, object]]


def make_handler(
    video: VideoSource, fps: int, world: WorldSnapshot | None
) -> type[BaseHTTPRequestHandler]:
    period_s = 1 / fps

    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.0"

        def log_message(self, format: str, *args: Any) -> None:
            pass

        def do_GET(self) -> None:
            if self.path.startswith(WORLD_PATH):
                self._stream_world()
                return
            if not self.path.startswith(STREAM_PATH):
                self.send_response(404)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return

            self.send_response(200)
            self.send_header("Age", "0")
            self.send_header("Cache-Control", "no-cache, private")
            self.send_header("Content-Type", f"multipart/x-mixed-replace; boundary={BOUNDARY}")
            self.end_headers()

            try:
                while True:
                    frame = video.frame()
                    if frame is None:
                        time.sleep(period_s)
                        continue
                    self.wfile.write(f"--{BOUNDARY}\r\n".encode())
                    self.wfile.write(b"Content-Type: image/jpeg\r\n")
                    self.wfile.write(f"Content-Length: {len(frame)}\r\n\r\n".encode())
                    self.wfile.write(frame)
                    self.wfile.write(b"\r\n")
                    time.sleep(period_s)
            except (BrokenPipeError, ConnectionResetError):
                # The driver closed the app. Nothing to say about it.
                pass

        def _stream_world(self) -> None:
            if world is None:
                self.send_response(404)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return

            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Cache-Control", "no-store")
            # The bench console is served from another origin than the car.
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            try:
                while True:
                    payload = json.dumps(world())
                    self.wfile.write(f"data: {payload}\n\n".encode())
                    self.wfile.flush()
                    time.sleep(WORLD_PERIOD_S)
            except (BrokenPipeError, ConnectionResetError):
                pass

    return Handler


class MjpegServer:
    def __init__(
        self,
        host: str,
        port: int,
        video: VideoSource,
        fps: int,
        world: WorldSnapshot | None = None,
    ) -> None:
        self._server = ThreadingHTTPServer((host, port), make_handler(video, fps, world))
        self._server.daemon_threads = True
        self._host = host
        self._port = port

    def start(self) -> None:
        threading.Thread(
            target=self._server.serve_forever, name="rc-video", daemon=True
        ).start()
        logger.info("video on http://%s:%d%s", self._host, self._port, STREAM_PATH)

    def stop(self) -> None:
        self._server.shutdown()
        self._server.server_close()
