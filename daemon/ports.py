"""The five interfaces through which the core talks to the world.

DT-002 closes this list. Adding one is a team decision, written down there.

CommandSource and TelemetrySink carry raw datagrams rather than decoded
messages: the reception rules of the contract, including the rejection
counter, belong to the core and must not drift into an adapter.
"""

from __future__ import annotations

from typing import Protocol

from daemon.domain.state import Setpoint, VehicleReading


class HardwareDriver(Protocol):
    def apply(self, setpoint: Setpoint) -> None: ...

    def read(self) -> VehicleReading: ...

    def close(self) -> None: ...


class CommandSource(Protocol):
    def receive(self, timeout_s: float) -> bytes | None:
        """Next datagram, or None if none arrived before the timeout."""
        ...

    def close(self) -> None: ...


class TelemetrySink(Protocol):
    def publish(self, packet: bytes) -> None: ...

    def close(self) -> None: ...


class VideoSource(Protocol):
    def frame(self) -> bytes | None:
        """Next JPEG frame, or None when the source has nothing to offer."""
        ...

    def close(self) -> None: ...


class Clock(Protocol):
    def now_ms(self) -> int: ...

    def sleep(self, seconds: float) -> None: ...
