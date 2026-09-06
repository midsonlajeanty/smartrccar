"""Driving state and setpoints. No I/O, no protobuf, no clock."""

from __future__ import annotations

from dataclasses import dataclass
from enum import IntEnum

from contract.protocol import (
    STEERING_MAX,
    STEERING_MIN,
    THROTTLE_MAX,
    THROTTLE_MIN,
    ControlFlags,
    clamp,
)


class CarState(IntEnum):
    """Mirror of CarState in rc.proto, so the core never handles a raw int."""

    UNSPECIFIED = 0
    READY = 1
    DRIVING = 2
    FAILSAFE = 3
    LOW_BATTERY = 4
    ERROR = 5


@dataclass(frozen=True)
class Setpoint:
    """What the hardware must apply. Existing means valid: bounds are checked
    here so no driver ever has to wonder."""

    steering: int = 0
    throttle: int = 0
    headlights: bool = False
    horn: bool = False

    def __post_init__(self) -> None:
        if not STEERING_MIN <= self.steering <= STEERING_MAX:
            raise ValueError(f"steering out of range: {self.steering}")
        if not THROTTLE_MIN <= self.throttle <= THROTTLE_MAX:
            raise ValueError(f"throttle out of range: {self.throttle}")

    def with_limits(self, steering: int, throttle: int) -> Setpoint:
        return Setpoint(
            steering=clamp(steering, STEERING_MIN, STEERING_MAX),
            throttle=clamp(throttle, THROTTLE_MIN, THROTTLE_MAX),
            headlights=self.headlights,
            horn=self.horn,
        )


NEUTRAL = Setpoint()


@dataclass(frozen=True)
class DriverCommand:
    """A control command that passed decoding, with the instant it arrived."""

    seq: int
    steering: int
    throttle: int
    flags: ControlFlags
    received_at_ms: int

    @property
    def estop(self) -> bool:
        return bool(self.flags & ControlFlags.ESTOP)

    @property
    def neutral(self) -> bool:
        return self.throttle == 0 and not self.estop

    def as_setpoint(self) -> Setpoint:
        return Setpoint(
            steering=self.steering,
            throttle=self.throttle,
            headlights=bool(self.flags & ControlFlags.HEADLIGHTS),
            horn=bool(self.flags & ControlFlags.HORN),
        )


@dataclass(frozen=True)
class VehicleReading:
    """What the outside world reports back, hardware and link alike."""

    speed_cms: int
    battery_mv: int
    temp_c: int
    rssi_dbm: int
