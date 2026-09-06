"""Simulated vehicle. The default driver, so the project runs on a laptop.

Speed follows the throttle with inertia, and the battery drains faster the
harder you push, which is what makes the low-battery rules observable without
waiting for a real pack to empty.
"""

from __future__ import annotations

import random

from daemon.domain.safety import TOP_SPEED_CMS
from daemon.domain.state import Setpoint, VehicleReading

FULL_BATTERY_MV = 12600
IDLE_DRAIN_MV_PER_STEP = 0.4
THROTTLE_DRAIN_MV_PER_STEP = 4.0
INERTIA = 0.15


class SimDriver:
    def __init__(self, battery_mv: int = FULL_BATTERY_MV, seed: int = 1) -> None:
        self._battery_mv = float(battery_mv)
        self._speed_cms = 0.0
        self._temp_c = 24.0
        self._random = random.Random(seed)

    def apply(self, setpoint: Setpoint) -> None:
        target = TOP_SPEED_CMS * setpoint.throttle / 100
        self._speed_cms += (target - self._speed_cms) * INERTIA
        effort = abs(setpoint.throttle) / 100
        self._battery_mv -= IDLE_DRAIN_MV_PER_STEP + THROTTLE_DRAIN_MV_PER_STEP * effort
        self._battery_mv = max(0.0, self._battery_mv)
        self._temp_c += (24.0 + 30.0 * effort - self._temp_c) * 0.02

    def read(self) -> VehicleReading:
        return VehicleReading(
            speed_cms=max(0, round(abs(self._speed_cms))),
            battery_mv=round(self._battery_mv),
            temp_c=round(self._temp_c),
            rssi_dbm=-50 - self._random.randint(0, 25),
        )

    def close(self) -> None:
        self._speed_cms = 0.0
