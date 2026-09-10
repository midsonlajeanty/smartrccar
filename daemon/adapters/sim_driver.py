"""Simulated vehicle. The default driver, so the project runs on a laptop.

Speed follows the throttle with inertia. The battery stays full: a pack that
empties in two minutes is not a battery, it is a distraction. Set
RC_SIM_DRAIN=1 to make it drain and watch the low-battery rules fire.
"""

from __future__ import annotations

import os
import random
import time
from collections.abc import Callable

from daemon.adapters.sim_world import Pose, SimWorld
from daemon.domain.safety import TOP_SPEED_CMS
from daemon.domain.state import Setpoint, VehicleReading

FULL_BATTERY_MV = 12600
IDLE_DRAIN_MV_PER_STEP = 0.4
THROTTLE_DRAIN_MV_PER_STEP = 4.0
INERTIA = 0.15


def drain_requested() -> bool:
    return os.environ.get("RC_SIM_DRAIN", "") not in ("", "0")


class SimDriver:
    def __init__(
        self,
        battery_mv: int = FULL_BATTERY_MV,
        seed: int = 1,
        drains: bool | None = None,
        now_s: Callable[[], float] = time.monotonic,
    ) -> None:
        self._now_s = now_s
        self._drains = drain_requested() if drains is None else drains
        self._battery_mv = float(battery_mv)
        self._speed_cms = 0.0
        self._temp_c = 24.0
        self._random = random.Random(seed)
        self._world = SimWorld()
        self._last_step_s = now_s()

    @property
    def pose(self) -> Pose:
        return self._world.pose

    @property
    def trail(self) -> tuple[tuple[float, float], ...]:
        return self._world.trail

    def apply(self, setpoint: Setpoint) -> None:
        target = TOP_SPEED_CMS * setpoint.throttle / 100
        self._speed_cms += (target - self._speed_cms) * INERTIA
        effort = abs(setpoint.throttle) / 100
        if self._drains:
            self._battery_mv -= IDLE_DRAIN_MV_PER_STEP + THROTTLE_DRAIN_MV_PER_STEP * effort
            self._battery_mv = max(0.0, self._battery_mv)
        self._temp_c += (24.0 + 30.0 * effort - self._temp_c) * 0.02

        # Real elapsed time, not a step count: the loop rate is a setting and
        # the car must not drive further just because the laptop is faster.
        now_s = self._now_s()
        self._world.advance(setpoint.steering, self._speed_cms, now_s - self._last_step_s)
        self._last_step_s = now_s

    def read(self) -> VehicleReading:
        return VehicleReading(
            speed_cms=max(0, round(abs(self._speed_cms))),
            battery_mv=round(self._battery_mv),
            temp_c=round(self._temp_c),
            rssi_dbm=-50 - self._random.randint(0, 25),
        )

    def close(self) -> None:
        self._speed_cms = 0.0
