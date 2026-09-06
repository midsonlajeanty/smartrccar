"""Replays a recorded session against the car or against a driver console.

make replay ARGS="session.jsonl"
make replay ARGS="session.jsonl --to app --speed 4"
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from simulator.replay import TARGETS, replay


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recording", type=Path)
    parser.add_argument("--to", choices=sorted(TARGETS), default="car")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--speed", type=float, default=1.0)
    parser.add_argument("--quiet", action="store_true")
    arguments = parser.parse_args()
    if arguments.speed <= 0:
        parser.error("--speed must be greater than zero")
    return replay(
        arguments.recording, arguments.to, arguments.host, arguments.speed, arguments.quiet
    )


if __name__ == "__main__":
    sys.exit(main())
