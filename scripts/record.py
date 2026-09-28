"""Records the telemetry reaching this machine into a session file.

    python scripts/record.py session.jsonl

Only the telemetry is visible from here. To capture both directions, run the
bench with `make devstack ARGS="--record session.jsonl"`: it is the one place
that sees the commands going out as well.
"""

from __future__ import annotations

import socket
import sys
from pathlib import Path

from contract.protocol import TELEMETRY_PORT
from simulator.recording import Recorder, Way

RECEIVE_SIZE = 2048


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    path = Path(sys.argv[1])
    # nosemgrep: avoid-bind-to-all-interfaces
    listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    listener.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    listener.bind(("0.0.0.0", TELEMETRY_PORT))
    print(f"recording telemetry into {path}, stop with ctrl-c")
    with Recorder(path) as recorder:
        try:
            while True:
                recorder.write(Way.TELEMETRY, listener.recv(RECEIVE_SIZE))
        except KeyboardInterrupt:
            pass
        finally:
            listener.close()
            print(f"\n{recorder.packets} packets written to {path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
