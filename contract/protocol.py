"""
Smart RC Car wire protocol - reference implementation.

Message shapes come from rc.proto and are never hand-written. This module
owns the framing envelope around them, and the validation rules protobuf
cannot express.

    [version:1][type:1][length:2][protobuf payload][crc16:2]

Regenerate the Python classes after any change to rc.proto:
    make proto

Run:   make contract      -> rewrites vectors.json
Check: make typecheck
"""

from __future__ import annotations

import json
import struct
from enum import IntEnum, IntFlag
from pathlib import Path
from typing import Any, Final

from google.protobuf.message import DecodeError

from contract.smartrccar.v1.rc_pb2 import CarState, ControlCommand, Telemetry

VERSION: Final = 1
HEADER_SIZE: Final = 4
CRC_SIZE: Final = 2
MAX_PAYLOAD: Final = 512

STEERING_MIN: Final = -100
STEERING_MAX: Final = 100
THROTTLE_MIN: Final = -100
THROTTLE_MAX: Final = 100
SEQ_MODULO: Final = 0x10000

# Ports
CONTROL_PORT: Final = 9000
TELEMETRY_PORT: Final = 9001
# Section 8 of the contract fixes the video port.
VIDEO_PORT: Final = 8081


class MessageType(IntEnum):
    CONTROL = 0x01
    TELEMETRY = 0x02


class ControlFlags(IntFlag):
    """Mirror of ControlFlag in rc.proto, usable as a bitmask."""

    NONE = 0x00
    HEADLIGHTS = 0x01
    HORN = 0x02
    ESTOP = 0x04


class PacketError(Exception):
    """Raised on any malformed packet. Callers drop the packet, never reply."""


def crc16(data: bytes) -> int:
    """CRC-16/CCITT-FALSE: poly 0x1021, init 0xFFFF, no reflection, no final xor."""
    crc = 0xFFFF
    for byte in data:
        crc ^= byte << 8
        for _ in range(8):
            crc = ((crc << 1) ^ 0x1021) & 0xFFFF if crc & 0x8000 else (crc << 1) & 0xFFFF
    return crc


def _require(condition: bool, message: str) -> None:
    if not condition:
        raise PacketError(message)


def clamp(value: int, low: int, high: int) -> int:
    """Bring a value back inside its bounds. Used on receive, never on send."""
    return max(low, min(high, value))


# --------------------------------------------------------------------------
# Envelope
# --------------------------------------------------------------------------


def frame(msg_type: MessageType, payload: bytes) -> bytes:
    """Wrap a serialized protobuf message in the transport envelope."""
    _require(len(payload) <= MAX_PAYLOAD, f"payload too large: {len(payload)}")
    header = struct.pack(">BBH", VERSION, msg_type, len(payload))
    body = header + payload
    return body + struct.pack(">H", crc16(body))


def unframe(packet: bytes) -> tuple[MessageType, bytes]:
    """Check the envelope and return the payload. Raises on anything odd."""
    _require(len(packet) >= HEADER_SIZE + CRC_SIZE, f"packet too short: {len(packet)}")
    version, raw_type, length = struct.unpack(">BBH", packet[:HEADER_SIZE])
    _require(version == VERSION, f"unsupported version {version}")
    _require(length <= MAX_PAYLOAD, f"declared length too large: {length}")
    _require(
        len(packet) == HEADER_SIZE + length + CRC_SIZE,
        f"length mismatch: declared {length}, packet is {len(packet)} bytes",
    )
    _require(
        crc16(packet[:-CRC_SIZE]) == struct.unpack(">H", packet[-CRC_SIZE:])[0],
        "bad CRC",
    )
    try:
        msg_type = MessageType(raw_type)
    except ValueError as exc:
        raise PacketError(f"unknown message type {raw_type}") from exc
    return msg_type, packet[HEADER_SIZE : HEADER_SIZE + length]


# --------------------------------------------------------------------------
# Control
# --------------------------------------------------------------------------


def validate_control(command: ControlCommand) -> None:
    """Rules protobuf cannot express. Applied before sending."""
    _require(0 <= command.seq <= 0xFFFF, f"seq out of range: {command.seq}")
    _require(0 <= command.t_ms <= 0xFFFFFFFF, f"t_ms out of range: {command.t_ms}")
    _require(
        STEERING_MIN <= command.steering <= STEERING_MAX,
        f"steering out of range: {command.steering}",
    )
    _require(
        THROTTLE_MIN <= command.throttle <= THROTTLE_MAX,
        f"throttle out of range: {command.throttle}",
    )


def encode_control(command: ControlCommand) -> bytes:
    validate_control(command)
    return frame(MessageType.CONTROL, command.SerializeToString())


def decode_control(packet: bytes) -> ControlCommand:
    """Out-of-range values are clamped, not rejected: a late correction is
    better than no command at all on a vehicle already moving."""
    msg_type, payload = unframe(packet)
    _require(msg_type is MessageType.CONTROL, f"expected control, got {msg_type.name}")
    command = ControlCommand()
    try:
        command.ParseFromString(payload)
    except DecodeError as exc:
        raise PacketError(f"malformed control payload: {exc}") from exc
    command.steering = clamp(command.steering, STEERING_MIN, STEERING_MAX)
    command.throttle = clamp(command.throttle, THROTTLE_MIN, THROTTLE_MAX)
    return command


def is_estop(command: ControlCommand) -> bool:
    return bool(command.flags & ControlFlags.ESTOP)


def is_neutral(command: ControlCommand) -> bool:
    """What a driver must send to leave failsafe."""
    return command.throttle == 0 and not is_estop(command)


# --------------------------------------------------------------------------
# Telemetry
# --------------------------------------------------------------------------


def encode_telemetry(telemetry: Telemetry) -> bytes:
    _require(0 <= telemetry.seq <= 0xFFFF, f"seq out of range: {telemetry.seq}")
    _require(-128 <= telemetry.rssi_dbm <= 127, f"rssi out of range: {telemetry.rssi_dbm}")
    return frame(MessageType.TELEMETRY, telemetry.SerializeToString())


def decode_telemetry(packet: bytes) -> Telemetry:
    msg_type, payload = unframe(packet)
    _require(msg_type is MessageType.TELEMETRY, f"expected telemetry, got {msg_type.name}")
    telemetry = Telemetry()
    try:
        telemetry.ParseFromString(payload)
    except DecodeError as exc:
        raise PacketError(f"malformed telemetry payload: {exc}") from exc
    return telemetry


def is_newer_seq(incoming: int, last_seen: int) -> bool:
    """Compare 16-bit sequence numbers, handling wraparound past 65535."""
    return ((incoming - last_seen) % SEQ_MODULO) < SEQ_MODULO // 2 and incoming != last_seen


# --------------------------------------------------------------------------
# Test vectors
# --------------------------------------------------------------------------

CONTROL_CASES: Final[list[tuple[str, ControlCommand]]] = [
    ("neutral", ControlCommand()),
    ("full_throttle_right", ControlCommand(seq=1, t_ms=1000, steering=100, throttle=100)),
    ("reverse_left", ControlCommand(seq=2, t_ms=2500, steering=-100, throttle=-100)),
    (
        "headlights_and_horn",
        ControlCommand(
            seq=300,
            t_ms=60000,
            steering=25,
            throttle=40,
            flags=int(ControlFlags.HEADLIGHTS | ControlFlags.HORN),
        ),
    ),
    (
        "emergency_stop",
        ControlCommand(seq=65535, t_ms=4294967295, flags=int(ControlFlags.ESTOP)),
    ),
]

TELEMETRY_CASES: Final[list[tuple[str, Telemetry]]] = [
    (
        "stopped",
        Telemetry(battery_mv=12600, rssi_dbm=-45, temp_c=24, state=CarState.CAR_STATE_READY),
    ),
    (
        "driving",
        Telemetry(
            seq=120,
            t_ms=12000,
            speed_cms=350,
            battery_mv=11800,
            rssi_dbm=-67,
            temp_c=38,
            state=CarState.CAR_STATE_DRIVING,
        ),
    ),
    (
        "failsafe",
        Telemetry(
            seq=999,
            t_ms=99999,
            battery_mv=11200,
            rssi_dbm=-90,
            temp_c=41,
            state=CarState.CAR_STATE_FAILSAFE,
            rejected_packets=17,
        ),
    ),
    (
        "low_battery",
        Telemetry(
            seq=65535,
            t_ms=4294967295,
            speed_cms=15,
            battery_mv=10500,
            rssi_dbm=-80,
            temp_c=55,
            state=CarState.CAR_STATE_LOW_BATTERY,
        ),
    ),
]


def generate_vectors() -> dict[str, Any]:
    control: list[dict[str, Any]] = []
    telemetry: list[dict[str, Any]] = []

    for name, command in CONTROL_CASES:
        raw = encode_control(command)
        assert decode_control(raw) == command, name
        control.append(
            {
                "name": name,
                "fields": {
                    "seq": command.seq,
                    "t_ms": command.t_ms,
                    "steering": command.steering,
                    "throttle": command.throttle,
                    "flags": command.flags,
                },
                "hex": raw.hex(),
                "payload_size": len(raw) - HEADER_SIZE - CRC_SIZE,
            }
        )

    for name, telem in TELEMETRY_CASES:
        raw = encode_telemetry(telem)
        assert decode_telemetry(raw) == telem, name
        telemetry.append(
            {
                "name": name,
                "fields": {
                    "seq": telem.seq,
                    "t_ms": telem.t_ms,
                    "speed_cms": telem.speed_cms,
                    "battery_mv": telem.battery_mv,
                    "rssi_dbm": telem.rssi_dbm,
                    "temp_c": telem.temp_c,
                    "state": int(telem.state),
                    "rejected_packets": telem.rejected_packets,
                },
                "hex": raw.hex(),
                "payload_size": len(raw) - HEADER_SIZE - CRC_SIZE,
            }
        )

    return {
        "protocol_version": VERSION,
        "schema": "rc.proto",
        "envelope": "[version:1][type:1][length:2][protobuf payload][crc16:2]",
        "crc": "CRC-16/CCITT-FALSE (poly 0x1021, init 0xFFFF)",
        "how_to_use": (
            "Decode every hex and compare to fields: that check is binding. "
            "Then re-encode and check the round trip. Byte equality with hex "
            "is expected but NOT binding: protobuf does not guarantee that two "
            "implementations emit identical bytes for the same message."
        ),
        "control": control,
        "telemetry": telemetry,
    }


def _self_check() -> None:
    assert crc16(b"123456789") == 0x29B1, "CRC implementation is wrong"
    assert is_newer_seq(0, 65535) and not is_newer_seq(65535, 0)

    # A neutral command carries an empty payload, and that is the safe default.
    neutral = encode_control(ControlCommand())
    assert len(neutral) == HEADER_SIZE + CRC_SIZE
    assert is_neutral(decode_control(neutral))

    corrupted = bytearray(encode_control(CONTROL_CASES[1][1]))
    corrupted[5] ^= 0xFF
    try:
        decode_control(bytes(corrupted))
        raise SystemExit("FAIL: a corrupted packet was accepted")
    except PacketError:
        pass

    truncated = encode_control(CONTROL_CASES[1][1])[:-1]
    try:
        decode_control(truncated)
        raise SystemExit("FAIL: a truncated packet was accepted")
    except PacketError:
        pass

    try:
        encode_control(ControlCommand(steering=250))
        raise SystemExit("FAIL: an out-of-range value was sent")
    except PacketError:
        pass

    wrong_type = frame(MessageType.TELEMETRY, b"")
    try:
        decode_control(wrong_type)
        raise SystemExit("FAIL: a telemetry packet was read as a command")
    except PacketError:
        pass


if __name__ == "__main__":
    vectors = generate_vectors()
    vectors_path = Path(__file__).with_name("vectors.json")
    with vectors_path.open("w", encoding="utf-8") as handle:
        json.dump(vectors, handle, indent=2)
    _self_check()
    sizes = [v["payload_size"] for v in vectors["control"]]
    print(
        f"OK - {len(vectors['control'])} control vectors, "
        f"{len(vectors['telemetry'])} telemetry vectors"
    )
    print(
        f"control payload: {min(sizes)} to {max(sizes)} bytes, "
        f"envelope adds {HEADER_SIZE + CRC_SIZE}"
    )
