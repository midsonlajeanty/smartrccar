"""Where the simulated car is, not just how fast it goes.

A bicycle model: one steered wheel at the front, one driven wheel at the
back. It is the smallest model that turns like a car rather than like a
tank, which is exactly what makes a lap around a virtual track look right.

Nothing here does any input or output, so it is tested on its own.
"""

from __future__ import annotations

import math
from dataclasses import dataclass

WHEELBASE_M = 0.26
FULL_LOCK_RAD = math.radians(30)
TRAIL_POINTS = 600
TRAIL_STEP_M = 0.15

# A corridor of gates, so a driver has something to aim at and a viewer can
# tell a straight line from a drift.
GATES: tuple[tuple[float, float], ...] = tuple(
    (float(x), side * 1.4) for x in range(3, 31, 3) for side in (-1.0, 1.0)
)


@dataclass(frozen=True)
class Pose:
    """Where the car is, in metres and radians, east-north-up."""

    x_m: float
    y_m: float
    heading_rad: float

    @property
    def heading_deg(self) -> float:
        return math.degrees(self.heading_rad) % 360


class SimWorld:
    def __init__(self, wheelbase_m: float = WHEELBASE_M) -> None:
        self._wheelbase_m = wheelbase_m
        self._x_m = 0.0
        self._y_m = 0.0
        self._heading_rad = 0.0
        self._trail: list[tuple[float, float]] = [(0.0, 0.0)]

    @property
    def pose(self) -> Pose:
        return Pose(self._x_m, self._y_m, self._heading_rad)

    @property
    def trail(self) -> tuple[tuple[float, float], ...]:
        return tuple(self._trail)

    def advance(self, steering: int, speed_cms: float, dt_s: float) -> None:
        if dt_s <= 0:
            return
        speed_ms = speed_cms / 100
        angle = FULL_LOCK_RAD * max(-100, min(100, steering)) / 100

        # Standing still, the wheels turn but the car does not: a car has no
        # way to rotate on the spot, and a simulator that lets it looks wrong.
        #
        # Minus: the contract counts steering positive to the right, while a
        # heading measured anticlockwise grows to the left. Getting this wrong
        # is invisible in the numbers and obvious the moment someone drives.
        self._heading_rad -= speed_ms / self._wheelbase_m * math.tan(angle) * dt_s
        self._x_m += speed_ms * math.cos(self._heading_rad) * dt_s
        self._y_m += speed_ms * math.sin(self._heading_rad) * dt_s
        self._remember()

    def _remember(self) -> None:
        last_x, last_y = self._trail[-1]
        if math.hypot(self._x_m - last_x, self._y_m - last_y) < TRAIL_STEP_M:
            return
        self._trail.append((self._x_m, self._y_m))
        if len(self._trail) > TRAIL_POINTS:
            del self._trail[0]
