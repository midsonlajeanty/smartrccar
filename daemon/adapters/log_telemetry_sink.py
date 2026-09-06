"""Telemetry written to the log instead of the network, for the test bench."""

from __future__ import annotations

import logging

from contract.protocol import decode_telemetry

logger = logging.getLogger("rc.telemetry")


class LogTelemetrySink:
    def publish(self, packet: bytes) -> None:
        telemetry = decode_telemetry(packet)
        logger.info(
            "seq=%d speed=%dcm/s battery=%dmV state=%d rejected=%d",
            telemetry.seq,
            telemetry.speed_cms,
            telemetry.battery_mv,
            telemetry.state,
            telemetry.rejected_packets,
        )

    def close(self) -> None:
        pass
