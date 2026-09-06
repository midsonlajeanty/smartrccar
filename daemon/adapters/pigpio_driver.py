"""The real vehicle, driven over GPIO. Skeleton until lot 5.

Importing pigpio is deliberately deferred to construction: the whole project
must keep running on a laptop where that module does not exist.
"""

from __future__ import annotations

from typing import Any

from daemon.domain.state import Setpoint, VehicleReading

STEERING_GPIO = 18
THROTTLE_GPIO = 19
SERVO_CENTRE_US = 1500
SERVO_TRAVEL_US = 500


class PigpioDriver:
    def __init__(self) -> None:
        try:
            import pigpio
        except ModuleNotFoundError as exc:
            raise SystemExit(
                "RC_DRIVER=pigpio needs the pigpio module and a running pigpiod. "
                "On a laptop, use RC_DRIVER=sim instead."
            ) from exc

        self._pi: Any = pigpio.pi()
        if not self._pi.connected:
            raise SystemExit("pigpiod is not running: start it with `sudo pigpiod`")

    def apply(self, setpoint: Setpoint) -> None:
        self._pi.set_servo_pulsewidth(
            STEERING_GPIO, SERVO_CENTRE_US + SERVO_TRAVEL_US * setpoint.steering / 100
        )
        self._pi.set_servo_pulsewidth(
            THROTTLE_GPIO, SERVO_CENTRE_US + SERVO_TRAVEL_US * setpoint.throttle / 100
        )

    def read(self) -> VehicleReading:
        raise NotImplementedError("wheel encoder and battery ADC land in lot 5")

    def close(self) -> None:
        self._pi.set_servo_pulsewidth(STEERING_GPIO, 0)
        self._pi.set_servo_pulsewidth(THROTTLE_GPIO, 0)
        self._pi.stop()
