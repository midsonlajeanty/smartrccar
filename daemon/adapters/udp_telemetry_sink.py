"""Telemetry sent over UDP, port 9001.

The destination is learned from whoever is sending commands, so the car never
needs to be told the driver's address in advance.
"""

from __future__ import annotations

import socket

Address = tuple[str, int]


class UdpTelemetrySink:
    def __init__(
        self,
        port: int,
        mirrors: tuple[Address, ...] = (),
        sending_from: socket.socket | None = None,
    ) -> None:
        # Sending from the socket the commands arrive on lets the answer back
        # through the driver's router, and through Docker's port mapping.
        self._owned = sending_from is None
        self._socket = sending_from or socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._port = port
        self._mirrors = mirrors
        self._driver: tuple[Address, ...] = ()

    def aim_at(self, sender: Address) -> None:
        # A router only lets the answer in on the port the commands left from.
        # The fixed port stays for drivers that listen there.
        host, port = sender[0], sender[1]
        self._driver = tuple(dict.fromkeys(((host, port), (host, self._port))))

    def publish(self, packet: bytes) -> None:
        for destination in dict.fromkeys((*self._driver, *self._mirrors)):
            try:
                self._socket.sendto(packet, destination)
            except OSError:
                # A driver that went away must not take the car down with it.
                if destination in self._driver:
                    self._driver = ()

    def close(self) -> None:
        if self._owned:
            self._socket.close()
