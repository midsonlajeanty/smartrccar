"""Control commands arriving over UDP, port 9000."""

from __future__ import annotations

import socket

from contract.protocol import MAX_PAYLOAD

# Envelope plus payload, with room to spare: anything longer is a wrong packet.
RECEIVE_SIZE = MAX_PAYLOAD + 64


class UdpCommandSource:
    def __init__(self, host: str, port: int) -> None:
        self._socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._socket.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self._socket.bind((host, port))
        self._last_sender: tuple[str, int] | None = None

    @property
    def socket(self) -> socket.socket:
        return self._socket

    @property
    def last_sender(self) -> tuple[str, int] | None:
        """Where to send telemetry back, learned from the incoming commands."""
        return self._last_sender

    def receive(self, timeout_s: float) -> bytes | None:
        self._socket.settimeout(timeout_s)
        try:
            data, sender = self._socket.recvfrom(RECEIVE_SIZE)
        except (TimeoutError, BlockingIOError):
            return None
        self._last_sender = sender
        return data

    def close(self) -> None:
        self._socket.close()
