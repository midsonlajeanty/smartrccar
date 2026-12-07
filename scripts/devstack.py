"""The test bench: one command for the whole chain, plus a console to watch it.

    make devstack                       car, server and console
    make devstack ARGS="--no-gateway"   without the pairing server
    make devstack ARGS="--record s.jsonl"

The console on http://localhost:8000 does everything the phone does: it shows
the full telemetry, the state machine, the packet rates both ways, the
rejection counter and the command-to-echo latency, and it drives the car from
the keyboard. During development the phone becomes optional, and a fault is
seen on screen instead of guessed.
"""

from __future__ import annotations

import argparse
import os
import signal
import subprocess
import sys
import threading
from pathlib import Path

from contract.protocol import CONTROL_PORT, TELEMETRY_PORT
from simulator.bench import Bench
from simulator.console import serve
from simulator.recording import Recorder

ROOT = Path(__file__).resolve().parent.parent
CONSOLE_PORT = 8000
SHUTDOWN_GRACE_S = 10


def start_car() -> subprocess.Popen[bytes]:
    environment = dict(os.environ, RC_DRIVER="sim")
    environment.setdefault("RC_TELEMETRY_MIRROR", f"127.0.0.1:{TELEMETRY_PORT}")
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
    parser.add_argument(
        "--bind", default="127.0.0.1", help="where the console listens (0.0.0.0 in a container)"
    )
    arguments = parser.parse_args()

    recorder = Recorder(arguments.record) if arguments.record else None
    bench = Bench(arguments.host, recorder)
    server = serve(bench, arguments.port, arguments.host, arguments.bind)

    children: list[subprocess.Popen[bytes]] = []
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
            child.wait(timeout=SHUTDOWN_GRACE_S)
        except subprocess.TimeoutExpired:
            child.kill()
    if recorder is not None:
        recorder.close()
        print(f"{recorder.packets} packets written to {arguments.record}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
