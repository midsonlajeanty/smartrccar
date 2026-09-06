"""The safety rules of section 6 of the contract, as one pure function.

Nothing here reads a clock or a socket: the caller passes the current time.
That is what lets tests/selftest.py check a 300 ms timeout in microseconds,
with a fake clock and no hardware.
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Final

from daemon.domain.state import NEUTRAL, CarState, DriverCommand, Setpoint

DECAY_START_MS: Final = 150
CUTOFF_MS: Final = 300
LOW_BATTERY_MV: Final = 10500
CRITICAL_BATTERY_MV: Final = 9900
LOW_BATTERY_THROTTLE: Final = 30

# Steering travel shrinks with speed, down to this share at top speed.
MIN_STEERING_SHARE: Final = 0.40
TOP_SPEED_CMS: Final = 400


@dataclass(frozen=True)
class Decision:
    setpoint: Setpoint
    state: CarState
    reason: str


def steering_limit(speed_cms: int) -> int:
    """Maximum steering travel at this speed, in percent."""
    share = max(0.0, min(1.0, speed_cms / TOP_SPEED_CMS))
    return round(100 * (1.0 - share * (1.0 - MIN_STEERING_SHARE)))


def decay_factor(age_ms: int) -> float:
    """Throttle share still allowed after age_ms without a valid command."""
    if age_ms <= DECAY_START_MS:
        return 1.0
    if age_ms >= CUTOFF_MS:
        return 0.0
    return (CUTOFF_MS - age_ms) / (CUTOFF_MS - DECAY_START_MS)


def _limit_steering(steering: int, speed_cms: int) -> int:
    limit = steering_limit(speed_cms)
    return max(-limit, min(limit, steering))


def decide(
    state: CarState,
    command: DriverCommand | None,
    now_ms: int,
    battery_mv: int,
    speed_cms: int,
) -> Decision:
    """Given where we are, what the driver last asked and when, decide what to
    apply. A missing command means nothing valid has ever been received."""
    if command is None:
        return Decision(NEUTRAL, CarState.FAILSAFE, "no command received yet")

    if command.estop:
        return Decision(NEUTRAL, CarState.FAILSAFE, "emergency stop requested")

    if battery_mv < CRITICAL_BATTERY_MV:
        steering = _limit_steering(command.steering, speed_cms)
        return Decision(
            Setpoint(steering=steering, throttle=0),
            CarState.LOW_BATTERY,
            "battery below the critical threshold, motor cut",
        )

    age_ms = now_ms - command.received_at_ms
    if age_ms >= CUTOFF_MS:
        return Decision(NEUTRAL, CarState.FAILSAFE, "link lost for more than 300 ms")

    # Leaving failsafe is deliberate: the driver must first send a neutral
    # command, otherwise the car leaps forward the moment Wi-Fi comes back.
    if state is CarState.FAILSAFE and not command.neutral:
        steering = _limit_steering(command.steering, speed_cms)
        return Decision(
            Setpoint(steering=steering, throttle=0),
            CarState.FAILSAFE,
            "waiting for a neutral command before leaving failsafe",
        )

    throttle = command.throttle
    reason = "driver command applied"
    next_state = CarState.DRIVING if throttle != 0 else CarState.READY

    if age_ms > DECAY_START_MS:
        throttle = round(throttle * decay_factor(age_ms))
        next_state = CarState.FAILSAFE
        reason = "link degraded, throttle decaying"

    if battery_mv < LOW_BATTERY_MV:
        throttle = max(-LOW_BATTERY_THROTTLE, min(LOW_BATTERY_THROTTLE, throttle))
        if next_state is not CarState.FAILSAFE:
            next_state = CarState.LOW_BATTERY
            reason = "battery low, throttle limited to 30 percent"

    setpoint = command.as_setpoint()
    return Decision(
        setpoint.with_limits(_limit_steering(command.steering, speed_cms), throttle),
        next_state,
        reason,
    )
