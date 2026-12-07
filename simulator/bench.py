"""The bench plays the part of the phone: it sends commands and listens.

It holds no server and no subprocess. scripts/devstack.py wires it to the
console and to a car; tests can drive it directly.
"""

from __future__ import annotations

import socket
import threading
import time
from collections import deque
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
from simulator.recording import Recorder, Way

SEND_HZ = 30
STEP = 8
RELEASE = 5
# How long the bench keeps talking after the last key, so a neutral press lands.
LINGER_S = 1.0

DIRECTIONS = frozenset({"up", "down", "left", "right"})


class Bench:
    """Plays the part of the phone: sends commands, listens to telemetry."""

    def __init__(
        self,
        car_host: str,
        recorder: Recorder | None,
        telemetry_port: int = TELEMETRY_PORT,
    ) -> None:
        self._car = (car_host, CONTROL_PORT)
        self._recorder = recorder
        self._control = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        # nosemgrep: avoid-bind-to-all-interfaces
        self._telemetry = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._telemetry.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self._telemetry.bind(("0.0.0.0", telemetry_port))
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
        self._started_at = time.monotonic()
        self._linger_until = 0.0
        self._awake = False
        self.car_host = car_host
        self.running = True

    # -- input from the console -------------------------------------------

    def hold(self, keys: list[str]) -> None:
        with self._lock:
            self._held = {key for key in keys if key in DIRECTIONS}

    def press(self, action: str) -> None:
        with self._lock:
            self._linger_until = time.monotonic() + LINGER_S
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

    def _busy(self) -> bool:
        return bool(
            self._held or self._throttle or self._steering or self._flags & ControlFlags.ESTOP
        )

    def next_packet(self, now: float) -> bytes | None:
        """The next command, or None while nobody is at the keyboard.

        A bench that kept talking would drown the phone sharing its car.
        """
        with self._lock:
            if self._busy():
                self._linger_until = max(self._linger_until, now + LINGER_S)
            if now >= self._linger_until:
                self._awake = False
                return None
            if self._awake:
                self._advance_sticks()
            self._awake = True
            self._seq = (self._seq + 1) % 0x10000
            return encode_control(
                ControlCommand(
                    seq=self._seq,
                    t_ms=round(max(0.0, now - self._started_at) * 1000),
                    steering=self._steering,
                    throttle=self._throttle,
                    flags=int(self._flags),
                )
            )

    def send_loop(self) -> None:
        period = 1 / SEND_HZ
        while self.running:
            packet = self.next_packet(time.monotonic())
            if packet is not None:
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
