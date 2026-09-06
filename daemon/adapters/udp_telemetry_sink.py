"""Telemetry sent over UDP, port 9001.

The destination is learned from whoever is sending commands, so the car never
needs to be told the driver's address in advance.
"""

from __future__ import annotations

import socket


class UdpTelemetrySink:
    def __init__(self, port: int) -> None:
        self._socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._port = port
        self._destination: tuple[str, int] | None = None

    def aim_at(self, host: str) -> None:
        self._destination = (host, self._port)

    def publish(self, packet: bytes) -> None:
        if self._destination is None:
            return
        try:
            self._socket.sendto(packet, self._destination)
        except OSError:
            # A driver that went away must not take the car down with it.
            self._destination = None

    def close(self) -> None:
        self._socket.close()
