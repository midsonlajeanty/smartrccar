"""Keyboard pilot: speaks the same protocol as the phone application.

    make pilot            drives the car on localhost
    RC_CAR_HOST=... make pilot

Keys: arrows or WASD to drive, space for the emergency stop, n for neutral,
h for the headlights, k for the horn, q to quit.
"""

from __future__ import annotations

import os
import selectors
import socket
import sys
import termios
import time
import tty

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

SEND_HZ = 30
STEP = 10
RELEASE = 6


class Pilot:
    def __init__(self, host: str) -> None:
        self._control = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._destination = (host, CONTROL_PORT)
        # nosemgrep: avoid-bind-to-all-interfaces
        self._telemetry = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._telemetry.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self._telemetry.bind(("0.0.0.0", TELEMETRY_PORT))
        self._telemetry.setblocking(False)
        self._steering = 0
        self._throttle = 0
        self._flags = ControlFlags.NONE
        self._seq = 0
        self._started_at = time.monotonic()
        self._status = "no telemetry yet"

    def _apply_key(self, key: str) -> bool:
        if key in ("q", "\x03"):
            return False
        if key in ("w", "A"):
            self._throttle = clamp(self._throttle + STEP, THROTTLE_MIN, THROTTLE_MAX)
        elif key in ("s", "B"):
            self._throttle = clamp(self._throttle - STEP, THROTTLE_MIN, THROTTLE_MAX)
        elif key in ("a", "D"):
            self._steering = clamp(self._steering - STEP, STEERING_MIN, STEERING_MAX)
        elif key in ("d", "C"):
            self._steering = clamp(self._steering + STEP, STEERING_MIN, STEERING_MAX)
        elif key == "n":
            self._throttle = 0
            self._steering = 0
            self._flags &= ~ControlFlags.ESTOP
        elif key == " ":
            self._throttle = 0
            self._flags |= ControlFlags.ESTOP
        elif key == "h":
            self._flags ^= ControlFlags.HEADLIGHTS
        elif key == "k":
            self._flags ^= ControlFlags.HORN
        return True

    def _drain_telemetry(self) -> None:
        while True:
            try:
                packet = self._telemetry.recv(1024)
            except BlockingIOError:
                return
            try:
                telemetry = decode_telemetry(packet)
            except PacketError:
                continue
            self._status = (
                f"{CarState(telemetry.state).name:<11} "
                f"{telemetry.speed_cms:>3} cm/s  "
                f"{telemetry.battery_mv / 1000:.2f} V  "
                f"{telemetry.temp_c:>2} C  "
                f"rejected {telemetry.rejected_packets}"
            )

    def _send(self) -> None:
        self._seq = (self._seq + 1) % 0x10000
        elapsed_ms = round((time.monotonic() - self._started_at) * 1000)
        packet = encode_control(
            ControlCommand(
                seq=self._seq,
                t_ms=elapsed_ms,
                steering=self._steering,
                throttle=self._throttle,
                flags=int(self._flags),
            )
        )
        self._control.sendto(packet, self._destination)

    def _release(self) -> None:
        """Sticks recentre themselves. A keyboard does not, so it is done here."""
        if self._throttle > 0:
            self._throttle = max(0, self._throttle - RELEASE)
        elif self._throttle < 0:
            self._throttle = min(0, self._throttle + RELEASE)
        if self._steering > 0:
            self._steering = max(0, self._steering - RELEASE)
        elif self._steering < 0:
            self._steering = min(0, self._steering + RELEASE)

    def run(self) -> None:
        period = 1 / SEND_HZ
        selector = selectors.DefaultSelector()
        selector.register(sys.stdin, selectors.EVENT_READ)
        running = True
        while running:
            events = selector.select(timeout=period)
            if events:
                for _ in events:
                    running = self._apply_key(sys.stdin.read(1))
            else:
                self._release()
            self._drain_telemetry()
            self._send()
            flags = "".join(
                letter
                for letter, flag in (
                    ("H", ControlFlags.HEADLIGHTS),
                    ("K", ControlFlags.HORN),
                    ("E", ControlFlags.ESTOP),
                )
                if self._flags & flag
            )
            sys.stdout.write(
                f"\rsteering {self._steering:>4}  throttle {self._throttle:>4}  "
                f"{flags:<3} | {self._status}   "
            )
            sys.stdout.flush()

    def close(self) -> None:
        self._control.close()
        self._telemetry.close()


def main() -> int:
    host = os.environ.get("RC_CAR_HOST", "127.0.0.1")
    pilot = Pilot(host)
    print(__doc__)
    print(f"driving {host}:{CONTROL_PORT}\n")
    previous = termios.tcgetattr(sys.stdin)
    try:
        tty.setcbreak(sys.stdin.fileno())
        pilot.run()
    finally:
        termios.tcsetattr(sys.stdin, termios.TCSADRAIN, previous)
        pilot.close()
        print("\nstopped")
    return 0


if __name__ == "__main__":
    sys.exit(main())
