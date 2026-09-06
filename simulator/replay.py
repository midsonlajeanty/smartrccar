"""Replaying a recorded session, at its original pace or faster.

Replaying the control packets against the car turns a fault that only showed
up on the track into something reproducible at a desk. Replaying the
telemetry against the console gives the driver side its second implementation
without a car.
"""

from __future__ import annotations

import socket
import time
from pathlib import Path

from contract.protocol import CONTROL_PORT, TELEMETRY_PORT
from simulator.recording import Way, read

TARGETS = {
    "car": (Way.CONTROL, CONTROL_PORT),
    "app": (Way.TELEMETRY, TELEMETRY_PORT),
}


def replay(path: Path, target: str, host: str, speed: float, quiet: bool) -> int:
    way, port = TARGETS[target]
    packets = [entry for entry in read(path) if entry[1] is way]
    if not packets:
        print(f"{path} holds no {way.value} packet to send to the {target}")
        return 1

    sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    destination = (host, port)
    span_ms = packets[-1][0] - packets[0][0]
    print(
        f"replaying {len(packets)} {way.value} packets over "
        f"{span_ms / 1000 / speed:.1f} s to {host}:{port}"
    )

    started_at = time.monotonic()
    origin_ms = packets[0][0]
    sent = 0
    try:
        for t_ms, _, packet in packets:
            due = (t_ms - origin_ms) / 1000 / speed
            late = due - (time.monotonic() - started_at)
            if late > 0:
                time.sleep(late)
            sender.sendto(packet, destination)
            sent += 1
            if not quiet and sent % 30 == 0:
                print(f"\r{sent}/{len(packets)}", end="", flush=True)
    except KeyboardInterrupt:
        print("\ninterrupted")
    finally:
        sender.close()
    print(f"\r{sent} packets replayed")
    return 0
