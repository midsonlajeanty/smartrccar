"""Settings, typed, overridable by environment variables."""

from __future__ import annotations

import os
from dataclasses import dataclass
from enum import StrEnum

from contract.protocol import CONTROL_PORT, TELEMETRY_PORT


class DriverKind(StrEnum):
    SIM = "sim"
    PIGPIO = "pigpio"


def _env_int(name: str, default: int) -> int:
    raw = os.environ.get(name)
    if raw is None:
        return default
    try:
        return int(raw)
    except ValueError as exc:
        raise SystemExit(f"{name} must be a whole number, got {raw!r}") from exc


@dataclass(frozen=True)
class Config:
    driver: DriverKind = DriverKind.SIM
    bind_host: str = "0.0.0.0"
    control_port: int = CONTROL_PORT
    telemetry_port: int = TELEMETRY_PORT
    telemetry_hz: int = 10
    loop_hz: int = 50

    @classmethod
    def from_env(cls) -> Config:
        raw_driver = os.environ.get("RC_DRIVER", DriverKind.SIM.value)
        try:
            driver = DriverKind(raw_driver)
        except ValueError as exc:
            choices = ", ".join(kind.value for kind in DriverKind)
            raise SystemExit(f"RC_DRIVER must be one of {choices}, got {raw_driver!r}") from exc
        return cls(
            driver=driver,
            bind_host=os.environ.get("RC_BIND_HOST", "0.0.0.0"),
            control_port=_env_int("RC_CONTROL_PORT", CONTROL_PORT),
            telemetry_port=_env_int("RC_TELEMETRY_PORT", TELEMETRY_PORT),
            telemetry_hz=_env_int("RC_TELEMETRY_HZ", 10),
            loop_hz=_env_int("RC_LOOP_HZ", 50),
        )
