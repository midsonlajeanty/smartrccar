"""Announces the car to the pairing server, and keeps saying it is alive.

This is not a port: it has one implementation and no second one in sight, so
DT-002 says to write it straight rather than invent an interface for it. It
lives in adapters because it does I/O, and app.py is the only caller.

The car keeps driving when the server is unreachable. Pairing is how a phone
finds the car in the first place; once found, nothing between them needs the
server, and a car that stopped answering its driver because a web server died
would be a bad car.
"""

from __future__ import annotations

import json
import logging
import socket
import threading
import urllib.error
import urllib.request
from collections.abc import Callable
from dataclasses import dataclass
from typing import ClassVar

logger = logging.getLogger("rc.gateway")

TIMEOUT_S = 4.0

# Cloudflare answers 403 to the default Python-urllib name.
USER_AGENT = "smartrccar-daemon"


@dataclass(frozen=True)
class Announcement:
    car_id: str
    host: str
    control_port: int
    telemetry_port: int


def local_address() -> str:
    """The address a phone on the same network would use to reach us.

    Asking the routing table beats reading the hostname: a Raspberry Pi with
    several interfaces resolves its own name to 127.0.1.1, which no phone can
    reach.
    """
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("8.8.8.8", 53))
        return str(probe.getsockname()[0])
    except OSError:
        return "127.0.0.1"
    finally:
        probe.close()


@dataclass(frozen=True)
class PairingScreen:
    code: str = ""
    expires_at: str = ""
    pairing_url: str = ""
    attached: bool = False

    def as_snapshot(self) -> dict[str, object]:
        return {
            "code": self.code,
            "expiresAt": self.expires_at,
            "pairingUrl": self.pairing_url,
            "attached": self.attached,
        }

    @staticmethod
    def of(answer: dict[str, object]) -> PairingScreen:
        code = answer.get("pairingCode")
        url = answer.get("pairingUrl")
        expires = answer.get("expiresAt")
        if not isinstance(code, str) or not isinstance(url, str) or not url:
            return PairingScreen.DETACHED
        return PairingScreen(
            code=code,
            expires_at=expires if isinstance(expires, str) else "",
            pairing_url=url,
            attached=True,
        )

    DETACHED: ClassVar[PairingScreen]


PairingScreen.DETACHED = PairingScreen()


class GatewayClient:
    def __init__(
        self,
        base_url: str,
        announcement: Announcement,
        on_session: Callable[[str], None] | None = None,
    ) -> None:
        self._base = base_url.rstrip("/")
        self._car = announcement
        self._on_session = on_session
        self._stop = threading.Event()
        self._thread: threading.Thread | None = None
        self._complained = False
        self._screen = PairingScreen.DETACHED

    @property
    def screen(self) -> PairingScreen:
        return self._screen

    def start(self, register_period_s: float, heartbeat_period_s: float) -> None:
        self._thread = threading.Thread(
            target=self._loop,
            args=(register_period_s, heartbeat_period_s),
            name="rc-gateway",
            daemon=True,
        )
        self._thread.start()

    def stop(self) -> None:
        self._stop.set()

    def _loop(self, register_period_s: float, heartbeat_period_s: float) -> None:
        since_register = register_period_s
        while not self._stop.is_set():
            if since_register >= register_period_s:
                # A fresh code every minute, as the driver's screen promises.
                if self._register():
                    since_register = 0.0
            elif not self._heartbeat():
                since_register = register_period_s
            self._stop.wait(heartbeat_period_s)
            since_register += heartbeat_period_s

    def _register(self) -> bool:
        answer = self._post(
            "/cars/register",
            {
                "carId": self._car.car_id,
                "host": self._car.host,
                "controlPort": self._car.control_port,
                "telemetryPort": self._car.telemetry_port,
            },
        )
        if answer is None:
            self._screen = PairingScreen.DETACHED
            return False
        self._screen = PairingScreen.of(answer)
        logger.info("=" * 34)
        logger.info("  pairing code   %s", self._screen.code or "??????")
        logger.info("  reachable at   %s", self._car.host)
        logger.info("=" * 34)
        return True

    def _heartbeat(self) -> bool:
        answer = self._post("/cars/heartbeat", {"carId": self._car.car_id})
        if answer is None:
            self._screen = PairingScreen.DETACHED
            return False
        self._complained = False

        # The heartbeat is how the car learns a driver took it, and therefore
        # which signalling room to join for the video.
        session = answer.get("sessionId")
        if isinstance(session, str) and session and self._on_session is not None:
            # This thread is the car's only voice. A video that fails to start
            # must cost the picture, never the announcement.
            try:
                self._on_session(session)
            except Exception:
                logger.exception("could not join the video session %s", session)
        return True

    def _post(self, path: str, body: dict[str, object]) -> dict[str, object] | None:
        request = urllib.request.Request(
            url=f"{self._base}{path}",
            data=json.dumps(body).encode(),
            headers={"Content-Type": "application/json", "User-Agent": USER_AGENT},
            method="POST",
        )
        try:
            # nosemgrep: dynamic-urllib-use-detected
            with urllib.request.urlopen(request, timeout=TIMEOUT_S) as answer:
                payload = json.loads(answer.read() or b"{}")
                return payload if isinstance(payload, dict) else {}
        except (urllib.error.URLError, TimeoutError, OSError, ValueError) as failure:
            if not self._complained:
                # Said once, not thirty times a minute: the car drives anyway.
                logger.warning(
                    "no pairing server at %s (%s), driving without it",
                    self._base,
                    failure,
                )
                self._complained = True
            return None
