"""The state machine that turns received packets into applied setpoints.

It owns the reception rules of section 5 of the contract and delegates every
safety decision to safety.decide. It performs no I/O: the caller hands it raw
bytes and the current time, and gets back a decision and a telemetry packet.
"""

from __future__ import annotations

from dataclasses import dataclass, field

from contract.protocol import (
    ControlFlags,
    PacketError,
    decode_control,
    encode_telemetry,
    is_newer_seq,
)
from contract.smartrccar.v1.rc_pb2 import Telemetry
from daemon.domain.safety import CUTOFF_MS, Decision, decide
from daemon.domain.state import CarState, DriverCommand, Setpoint, VehicleReading


@dataclass
class DriveController:
    session_start_ms: int
    state: CarState = CarState.FAILSAFE
    setpoint: Setpoint = field(default_factory=Setpoint)
    last_command: DriverCommand | None = None
    rejected_packets: int = 0
    telemetry_seq: int = 0
    reason: str = "waiting for the first command"

    def on_packet(self, raw: bytes, now_ms: int) -> bool:
        """Apply the reception rules. Returns True if the packet was kept.
        A rejected packet is never answered, only counted."""
        try:
            command = decode_control(raw)
        except PacketError:
            self.rejected_packets += 1
            return False

        if (
            self.last_command is not None
            and not is_newer_seq(command.seq, self.last_command.seq)
            # A sequence number only orders packets inside one unbroken stream.
            # Past the cutoff there is no stream left, and a driver whose app
            # restarted counts from zero again: keeping the rule here would
            # leave the car deaf until the new stream caught up.
            and now_ms - self.last_command.received_at_ms < CUTOFF_MS
        ):
            self.rejected_packets += 1
            return False

        self.last_command = DriverCommand(
            seq=command.seq,
            steering=command.steering,
            throttle=command.throttle,
            flags=ControlFlags(command.flags & 0x07),
            received_at_ms=now_ms,
        )
        return True

    def step(self, now_ms: int, reading: VehicleReading) -> Decision:
        decision = decide(
            state=self.state,
            command=self.last_command,
            now_ms=now_ms,
            battery_mv=reading.battery_mv,
            speed_cms=reading.speed_cms,
        )
        self.state = decision.state
        self.setpoint = decision.setpoint
        self.reason = decision.reason
        return decision

    def telemetry(self, now_ms: int, reading: VehicleReading) -> bytes:
        self.telemetry_seq = (self.telemetry_seq + 1) % 0x10000
        message = Telemetry(
            seq=self.telemetry_seq,
            t_ms=now_ms - self.session_start_ms,
            speed_cms=reading.speed_cms,
            battery_mv=reading.battery_mv,
            rssi_dbm=reading.rssi_dbm,
            temp_c=reading.temp_c,
            # By name, so a drift between our mirror and rc.proto fails loudly.
            state=f"CAR_STATE_{self.state.name}",
            rejected_packets=self.rejected_packets,
        )
        return encode_telemetry(message)
