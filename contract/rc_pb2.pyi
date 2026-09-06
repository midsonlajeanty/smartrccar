from google.protobuf.internal import enum_type_wrapper as _enum_type_wrapper
from google.protobuf import descriptor as _descriptor
from google.protobuf import message as _message
from typing import ClassVar as _ClassVar, Optional as _Optional, Union as _Union

DESCRIPTOR: _descriptor.FileDescriptor

class ControlFlag(int, metaclass=_enum_type_wrapper.EnumTypeWrapper):
    __slots__ = ()
    CONTROL_FLAG_UNSPECIFIED: _ClassVar[ControlFlag]
    CONTROL_FLAG_HEADLIGHTS: _ClassVar[ControlFlag]
    CONTROL_FLAG_HORN: _ClassVar[ControlFlag]
    CONTROL_FLAG_ESTOP: _ClassVar[ControlFlag]

class CarState(int, metaclass=_enum_type_wrapper.EnumTypeWrapper):
    __slots__ = ()
    CAR_STATE_READY: _ClassVar[CarState]
    CAR_STATE_DRIVING: _ClassVar[CarState]
    CAR_STATE_FAILSAFE: _ClassVar[CarState]
    CAR_STATE_LOW_BATTERY: _ClassVar[CarState]
    CAR_STATE_ERROR: _ClassVar[CarState]
CONTROL_FLAG_UNSPECIFIED: ControlFlag
CONTROL_FLAG_HEADLIGHTS: ControlFlag
CONTROL_FLAG_HORN: ControlFlag
CONTROL_FLAG_ESTOP: ControlFlag
CAR_STATE_READY: CarState
CAR_STATE_DRIVING: CarState
CAR_STATE_FAILSAFE: CarState
CAR_STATE_LOW_BATTERY: CarState
CAR_STATE_ERROR: CarState

class ControlCommand(_message.Message):
    __slots__ = ("seq", "t_ms", "steering", "throttle", "flags")
    SEQ_FIELD_NUMBER: _ClassVar[int]
    T_MS_FIELD_NUMBER: _ClassVar[int]
    STEERING_FIELD_NUMBER: _ClassVar[int]
    THROTTLE_FIELD_NUMBER: _ClassVar[int]
    FLAGS_FIELD_NUMBER: _ClassVar[int]
    seq: int
    t_ms: int
    steering: int
    throttle: int
    flags: int
    def __init__(self, seq: _Optional[int] = ..., t_ms: _Optional[int] = ..., steering: _Optional[int] = ..., throttle: _Optional[int] = ..., flags: _Optional[int] = ...) -> None: ...

class Telemetry(_message.Message):
    __slots__ = ("seq", "t_ms", "speed_cms", "battery_mv", "rssi_dbm", "temp_c", "state", "rejected_packets")
    SEQ_FIELD_NUMBER: _ClassVar[int]
    T_MS_FIELD_NUMBER: _ClassVar[int]
    SPEED_CMS_FIELD_NUMBER: _ClassVar[int]
    BATTERY_MV_FIELD_NUMBER: _ClassVar[int]
    RSSI_DBM_FIELD_NUMBER: _ClassVar[int]
    TEMP_C_FIELD_NUMBER: _ClassVar[int]
    STATE_FIELD_NUMBER: _ClassVar[int]
    REJECTED_PACKETS_FIELD_NUMBER: _ClassVar[int]
    seq: int
    t_ms: int
    speed_cms: int
    battery_mv: int
    rssi_dbm: int
    temp_c: int
    state: CarState
    rejected_packets: int
    def __init__(self, seq: _Optional[int] = ..., t_ms: _Optional[int] = ..., speed_cms: _Optional[int] = ..., battery_mv: _Optional[int] = ..., rssi_dbm: _Optional[int] = ..., temp_c: _Optional[int] = ..., state: _Optional[_Union[CarState, str]] = ..., rejected_packets: _Optional[int] = ...) -> None: ...
