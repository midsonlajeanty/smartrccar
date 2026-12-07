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


def _env_address(name: str) -> tuple[tuple[str, int], ...]:
    raw = os.environ.get(name, "")
    if not raw:
        return ()
    host, _, port = raw.rpartition(":")
    if not host or not port.isdigit():
        raise SystemExit(f"{name} must look like host:port, got {raw!r}")
    return ((host, int(port)),)


@dataclass(frozen=True)
class Config:
    driver: DriverKind = DriverKind.SIM
    bind_host: str = "0.0.0.0"
    control_port: int = CONTROL_PORT
    telemetry_port: int = TELEMETRY_PORT
    telemetry_hz: int = 10
    # Who watches the car without driving it, such as the bench next to it.
    telemetry_mirrors: tuple[tuple[str, int], ...] = ()
    loop_hz: int = 50

    # Empty means the car never announces itself, which is what the tests and
    # the replay tools want.
    gateway_url: str = "http://127.0.0.1:8080/api/v1"
    car_id: str = "sim-car"
    advertised_host: str = ""
    register_period_s: int = 60
    heartbeat_period_s: int = 5

    # Section 8 of the contract fixes the video port. Zero switches it off.
    video_port: int = 8081
    video_fps: int = 15

    # Empty switches WebRTC off and leaves only the MJPEG fallback.
    signaling_url: str = "ws://127.0.0.1:8080/ws/signaling"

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
            telemetry_mirrors=_env_address("RC_TELEMETRY_MIRROR"),
            loop_hz=_env_int("RC_LOOP_HZ", 50),
            gateway_url=os.environ.get("RC_GATEWAY_URL", "http://127.0.0.1:8080/api/v1"),
            car_id=os.environ.get("RC_CAR_ID", "sim-car"),
            advertised_host=os.environ.get("RC_ADVERTISED_HOST", ""),
            register_period_s=_env_int("RC_REGISTER_PERIOD_S", 60),
            heartbeat_period_s=_env_int("RC_HEARTBEAT_PERIOD_S", 5),
            video_port=_env_int("RC_VIDEO_PORT", 8081),
            video_fps=_env_int("RC_VIDEO_FPS", 15),
            signaling_url=os.environ.get(
                "RC_SIGNALING_URL", "ws://127.0.0.1:8080/ws/signaling"
            ),
        )
