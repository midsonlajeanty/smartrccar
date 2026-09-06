"""The test bench: one command for the whole chain, plus a console to watch it.

    make devstack                       car, server and console
    make devstack ARGS="--no-gateway"   without the pairing server
    make devstack ARGS="--record s.jsonl"

The console on http://localhost:8000 does everything the phone does: it shows
the full telemetry, the state machine, the packet rates both ways, the
rejection counter and the command-to-echo latency, and it drives the car from
the keyboard. During development the phone becomes optional, and a fault is
seen on screen instead of guessed.

Telemetry reaches the page over Server-Sent Events rather than a WebSocket:
the traffic only flows one way, and SSE needs no handshake and no framing, so
the bench stays dependency-free. Key presses go back up as plain POSTs.
"""

from __future__ import annotations

import argparse
import json
import os
import signal
import socket
import subprocess
import sys
import threading
import time
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any

from contract.protocol import (
    CONTROL_PORT,
    STEERING_MAX,
    STEERING_MIN,
    TELEMETRY_PORT,
    THROTTLE_MAX,
    THROTTLE_MIN,
    ControlFlags,
    PacketError,
    clamp,
    decode_telemetry,
    encode_control,
)
from contract.smartrccar.v1.rc_pb2 import ControlCommand
from daemon.domain.state import CarState
from tools.record import Recorder, Way

ROOT = Path(__file__).resolve().parent.parent
CONSOLE = Path(__file__).with_name("console.html")
SEND_HZ = 30
STEP = 8
RELEASE = 5
CONSOLE_PORT = 8000


class Bench:
    """Plays the part of the phone: sends commands, listens to telemetry."""

    def __init__(self, car_host: str, recorder: Recorder | None) -> None:
        self._car = (car_host, CONTROL_PORT)
        self._recorder = recorder
        self._control = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._telemetry = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._telemetry.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self._telemetry.bind(("0.0.0.0", TELEMETRY_PORT))
        self._telemetry.settimeout(0.2)

        self._lock = threading.Lock()
        self._held: set[str] = set()
        self._steering = 0
        self._throttle = 0
        self._flags = ControlFlags.NONE
        self._seq = 0
        self._sent_at = deque[float](maxlen=200)
        self._received_at = deque[float](maxlen=200)
        self._last_telemetry: dict[str, Any] | None = None
        self._last_telemetry_at: float | None = None
        self._latency_ms: int | None = None
        self._awaiting: tuple[CarState, float] | None = None
        self.car_host = car_host
        self.running = True

    # -- input from the console -------------------------------------------

    def hold(self, keys: list[str]) -> None:
        with self._lock:
            self._held = {key for key in keys if key in {"up", "down", "left", "right"}}

    def press(self, action: str) -> None:
        with self._lock:
            if action == "estop":
                self._flags |= ControlFlags.ESTOP
                self._throttle = 0
                self._expect(CarState.FAILSAFE)
            elif action == "neutral":
                self._flags &= ~ControlFlags.ESTOP
                self._throttle = 0
                self._steering = 0
                self._expect(CarState.READY)
            elif action == "headlights":
                self._flags ^= ControlFlags.HEADLIGHTS
            elif action == "horn":
                self._flags ^= ControlFlags.HORN

    def _expect(self, state: CarState) -> None:
        """Start the stopwatch: this command must show up in the telemetry."""
        self._awaiting = (state, time.monotonic())

    # -- the 30 Hz command loop -------------------------------------------

    def _advance_sticks(self) -> None:
        if "up" in self._held:
            self._throttle += STEP
        elif "down" in self._held:
            self._throttle -= STEP
        elif self._throttle > 0:
            self._throttle = max(0, self._throttle - RELEASE)
        else:
            self._throttle = min(0, self._throttle + RELEASE)

        if "left" in self._held:
            self._steering -= STEP
        elif "right" in self._held:
            self._steering += STEP
        elif self._steering > 0:
            self._steering = max(0, self._steering - RELEASE)
        else:
            self._steering = min(0, self._steering + RELEASE)

        self._throttle = clamp(self._throttle, THROTTLE_MIN, THROTTLE_MAX)
        self._steering = clamp(self._steering, STEERING_MIN, STEERING_MAX)
        if self._flags & ControlFlags.ESTOP:
            self._throttle = 0

    def send_loop(self) -> None:
        period = 1 / SEND_HZ
        started_at = time.monotonic()
        while self.running:
            with self._lock:
                self._advance_sticks()
                self._seq = (self._seq + 1) % 0x10000
                packet = encode_control(
                    ControlCommand(
                        seq=self._seq,
                        t_ms=round((time.monotonic() - started_at) * 1000),
                        steering=self._steering,
                        throttle=self._throttle,
                        flags=int(self._flags),
                    )
                )
            self._control.sendto(packet, self._car)
            self._sent_at.append(time.monotonic())
            if self._recorder is not None:
                self._recorder.write(Way.CONTROL, packet)
            time.sleep(period)

    def receive_loop(self) -> None:
        while self.running:
            try:
                packet = self._telemetry.recv(2048)
            except (TimeoutError, OSError):
                continue
            try:
                telemetry = decode_telemetry(packet)
            except PacketError:
                continue
            if self._recorder is not None:
                self._recorder.write(Way.TELEMETRY, packet)

            now = time.monotonic()
            state = CarState(telemetry.state)
            with self._lock:
                self._received_at.append(now)
                self._last_telemetry_at = now
                self._last_telemetry = {
                    "seq": telemetry.seq,
                    "t_ms": telemetry.t_ms,
                    "speed_cms": telemetry.speed_cms,
                    "battery_mv": telemetry.battery_mv,
                    "rssi_dbm": telemetry.rssi_dbm,
                    "temp_c": telemetry.temp_c,
                    "state": state.name,
                    "rejected_packets": telemetry.rejected_packets,
                }
                if self._awaiting is not None and self._awaiting[0] is state:
                    self._latency_ms = round((now - self._awaiting[1]) * 1000)
                    self._awaiting = None

    # -- what the console displays ----------------------------------------

    @staticmethod
    def _rate(stamps: deque[float]) -> int:
        now = time.monotonic()
        return sum(1 for stamp in stamps if now - stamp <= 1.0)

    def snapshot(self) -> dict[str, Any]:
        with self._lock:
            age_ms = (
                None
                if self._last_telemetry_at is None
                else round((time.monotonic() - self._last_telemetry_at) * 1000)
            )
            return {
                "car": self.car_host,
                "telemetry": self._last_telemetry,
                "telemetry_age_ms": age_ms,
                "control_pps": self._rate(self._sent_at),
                "telemetry_pps": self._rate(self._received_at),
                "latency_ms": self._latency_ms,
                "steering": self._steering,
                "throttle": self._throttle,
                "flags": {
                    "headlights": bool(self._flags & ControlFlags.HEADLIGHTS),
                    "horn": bool(self._flags & ControlFlags.HORN),
                    "estop": bool(self._flags & ControlFlags.ESTOP),
                },
            }

    def close(self) -> None:
        self.running = False
        self._control.close()
        self._telemetry.close()


def make_handler(bench: Bench) -> type[BaseHTTPRequestHandler]:
    page = CONSOLE.read_bytes()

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

        def do_GET(self) -> None:
            if self.path == "/":
                self._headers(200, "text/html; charset=utf-8", len(page))
                self.wfile.write(page)
            elif self.path == "/events":
                self._headers(200, "text/event-stream")
                try:
                    while bench.running:
                        payload = json.dumps(bench.snapshot())
                        self.wfile.write(f"data: {payload}\n\n".encode())
                        self.wfile.flush()
                        time.sleep(0.1)
                except (BrokenPipeError, ConnectionResetError):
                    pass
            else:
                self._headers(404, "text/plain", 0)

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


def start_car() -> subprocess.Popen[bytes]:
    environment = dict(os.environ, RC_DRIVER="sim")
    return subprocess.Popen([sys.executable, "-u", "-m", "daemon"], env=environment, cwd=ROOT)


def start_gateway() -> subprocess.Popen[bytes]:
    return subprocess.Popen(
        ["./gradlew", "--quiet", "bootRun"], cwd=ROOT / "gateway", start_new_session=True
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", default="127.0.0.1", help="where the car listens")
    parser.add_argument("--no-car", action="store_true", help="use a car already running")
    parser.add_argument("--no-gateway", action="store_true", help="skip the pairing server")
    parser.add_argument("--record", type=Path, help="write the whole session to this file")
    parser.add_argument("--port", type=int, default=CONSOLE_PORT)
    arguments = parser.parse_args()

    children: list[subprocess.Popen[bytes]] = []
    recorder = Recorder(arguments.record) if arguments.record else None
    bench = Bench(arguments.host, recorder)
    server = ThreadingHTTPServer(("127.0.0.1", arguments.port), make_handler(bench))
    server.daemon_threads = True

    if not arguments.no_car:
        children.append(start_car())
    if not arguments.no_gateway:
        children.append(start_gateway())

    threading.Thread(target=bench.send_loop, daemon=True).start()
    threading.Thread(target=bench.receive_loop, daemon=True).start()
    threading.Thread(target=server.serve_forever, daemon=True).start()

    print(f"\n  console  http://localhost:{arguments.port}")
    print(f"  car      {arguments.host}:{CONTROL_PORT}, telemetry on {TELEMETRY_PORT}")
    if recorder is not None:
        print(f"  recording {arguments.record}")
    print("\n  ctrl-c to stop everything\n")

    stop = threading.Event()
    signal.signal(signal.SIGINT, lambda *_: stop.set())
    signal.signal(signal.SIGTERM, lambda *_: stop.set())
    stop.wait()

    print("stopping")
    bench.close()
    server.shutdown()
    for child in children:
        child.terminate()
    for child in children:
        try:
            child.wait(timeout=10)
        except subprocess.TimeoutExpired:
            child.kill()
    if recorder is not None:
        recorder.close()
        print(f"{recorder.packets} packets written to {arguments.record}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
