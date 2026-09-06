"""Session recording: every packet, both directions, with its timestamp.

The file is JSON Lines, one packet per line:

    {"t_ms": 0, "way": "control", "hex": "0101..."}

`t_ms` counts from the first packet of the session, so a recording replays at
its original pace without needing a wall clock.

The recorder is used by the bench, which sees both directions. Run standalone
through scripts/record.py, it only sees what reaches this machine.
"""

from __future__ import annotations

import json
import time
from enum import StrEnum
from pathlib import Path
from types import TracebackType


class Way(StrEnum):
    CONTROL = "control"
    TELEMETRY = "telemetry"


class Recorder:
    def __init__(self, path: Path) -> None:
        self._handle = path.open("w", encoding="utf-8")
        self._started_at: float | None = None
        self.packets = 0

    def write(self, way: Way, packet: bytes) -> None:
        now = time.monotonic()
        if self._started_at is None:
            self._started_at = now
        line = {
            "t_ms": round((now - self._started_at) * 1000),
            "way": way.value,
            "hex": packet.hex(),
        }
        self._handle.write(json.dumps(line) + "\n")
        self.packets += 1

    def close(self) -> None:
        self._handle.close()

    def __enter__(self) -> Recorder:
        return self

    def __exit__(
        self,
        kind: type[BaseException] | None,
        value: BaseException | None,
        trace: TracebackType | None,
    ) -> None:
        self.close()


def read(path: Path) -> list[tuple[int, Way, bytes]]:
    packets: list[tuple[int, Way, bytes]] = []
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        if not line.strip():
            continue
        try:
            entry = json.loads(line)
            packets.append((int(entry["t_ms"]), Way(entry["way"]), bytes.fromhex(entry["hex"])))
        except (ValueError, KeyError) as exc:
            raise SystemExit(f"{path}:{number} is not a valid recording line: {exc}") from exc
    return packets
