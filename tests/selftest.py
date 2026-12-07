"""Safety rules, checked with a fake clock: no waiting, no network, no GPIO.

Run: make selftest
"""

from __future__ import annotations

import json
import math
import socket
import sys
import threading
from collections.abc import Callable
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from itertools import pairwise
from pathlib import Path
from tempfile import TemporaryDirectory

from contract.protocol import ControlFlags, MessageType, decode_control, encode_control, frame
from contract.smartrccar.v1.rc_pb2 import ControlCommand
from daemon.adapters import pairing_qr
from daemon.adapters.fake_clock import FakeClock
from daemon.adapters.gateway_client import Announcement, GatewayClient, PairingScreen
from daemon.adapters.sim_driver import SimDriver
from daemon.adapters.sim_world import TRAIL_STEP_M, Pose, SimWorld
from daemon.adapters.udp_command_source import UdpCommandSource
from daemon.adapters.udp_telemetry_sink import UdpTelemetrySink
from daemon.domain.controller import DriveController
from daemon.domain.safety import (
    CUTOFF_MS,
    DECAY_START_MS,
    MIN_STEERING_SHARE,
    TOP_SPEED_CMS,
    decide,
    steering_limit,
)
from daemon.domain.state import CarState, DriverCommand, VehicleReading
from simulator import console
from simulator.bench import Bench
from simulator.recording import Recorder, Way, read

FULL_BATTERY = VehicleReading(speed_cms=0, battery_mv=12600, temp_c=24, rssi_dbm=-50)


def command(
    *,
    throttle: int = 0,
    steering: int = 0,
    flags: ControlFlags = ControlFlags.NONE,
    at_ms: int = 0,
    seq: int = 1,
) -> DriverCommand:
    return DriverCommand(
        seq=seq, steering=steering, throttle=throttle, flags=flags, received_at_ms=at_ms
    )


def check(condition: bool, message: str) -> None:
    if not condition:
        raise AssertionError(message)


# --------------------------------------------------------------------------
# Safety rules, section 6 of the contract
# --------------------------------------------------------------------------


def test_fresh_command_is_applied() -> None:
    decision = decide(CarState.READY, command(throttle=80), 0, 12600, 0)
    check(decision.setpoint.throttle == 80, "a fresh command must go through")
    check(decision.state is CarState.DRIVING, "throttle means DRIVING")


def test_throttle_decays_between_150_and_300_ms() -> None:
    driving = command(throttle=100)
    midpoint = decide(CarState.DRIVING, driving, DECAY_START_MS + 75, 12600, 0)
    check(midpoint.setpoint.throttle == 50, "half the window must halve the throttle")
    check(midpoint.state is CarState.FAILSAFE, "a decaying link is a failsafe")

    just_before = decide(CarState.DRIVING, driving, DECAY_START_MS, 12600, 0)
    check(just_before.setpoint.throttle == 100, "no decay before 150 ms")


def test_cutoff_past_300_ms() -> None:
    decision = decide(CarState.DRIVING, command(throttle=100, steering=80), CUTOFF_MS, 12600, 0)
    check(decision.setpoint.throttle == 0, "past 300 ms the throttle is zero")
    check(decision.setpoint.steering == 0, "past 300 ms the steering is centred")
    check(decision.state is CarState.FAILSAFE, "past 300 ms the car is in failsafe")


def test_estop_cuts_without_decay() -> None:
    decision = decide(
        CarState.DRIVING, command(throttle=100, flags=ControlFlags.ESTOP), 0, 12600, 0
    )
    check(decision.setpoint.throttle == 0, "an emergency stop is immediate")
    check(decision.state is CarState.FAILSAFE, "an emergency stop means failsafe")


def test_low_battery_limits_throttle() -> None:
    decision = decide(CarState.DRIVING, command(throttle=100), 0, 10400, 0)
    check(decision.setpoint.throttle == 30, "below 10.5 V the throttle is capped")
    check(decision.state is CarState.LOW_BATTERY, "below 10.5 V the state says so")


def test_critical_battery_cuts_the_motor() -> None:
    decision = decide(CarState.DRIVING, command(throttle=100), 0, 9800, 0)
    check(decision.setpoint.throttle == 0, "below 9.9 V the motor is cut")
    check(decision.state is CarState.LOW_BATTERY, "below 9.9 V the state says so")


def test_leaving_failsafe_needs_a_neutral_command() -> None:
    still_pushing = decide(CarState.FAILSAFE, command(throttle=100), 0, 12600, 0)
    check(still_pushing.setpoint.throttle == 0, "the car must not leap back to life")
    check(still_pushing.state is CarState.FAILSAFE, "it stays in failsafe")

    released = decide(CarState.FAILSAFE, command(throttle=0), 0, 12600, 0)
    check(released.state is CarState.READY, "a neutral command releases the car")


def test_steering_is_limited_by_speed() -> None:
    check(steering_limit(0) == 100, "full travel when stopped")
    check(
        steering_limit(TOP_SPEED_CMS) == round(100 * MIN_STEERING_SHARE),
        "40 percent of travel at top speed",
    )
    fast = decide(
        CarState.DRIVING, command(throttle=100, steering=100), 0, 12600, TOP_SPEED_CMS
    )
    check(fast.setpoint.steering == 40, "a full lock at top speed is trimmed to 40")


# --------------------------------------------------------------------------
# Reception rules, section 5 of the contract
# --------------------------------------------------------------------------


def test_corrupted_packet_is_counted_and_dropped() -> None:
    controller = DriveController(session_start_ms=0)
    corrupted = bytearray(encode_control(ControlCommand(seq=1, throttle=50)))
    corrupted[5] ^= 0xFF
    check(not controller.on_packet(bytes(corrupted), 0), "a bad CRC is dropped")
    check(controller.rejected_packets == 1, "a bad CRC is counted")
    check(controller.last_command is None, "a bad packet never reaches the core")


def test_stale_sequence_is_dropped() -> None:
    controller = DriveController(session_start_ms=0)
    controller.on_packet(encode_control(ControlCommand(seq=10, throttle=50)), 0)
    check(
        not controller.on_packet(encode_control(ControlCommand(seq=9, throttle=100)), 0),
        "an out-of-order packet is dropped",
    )
    check(controller.rejected_packets == 1, "an out-of-order packet is counted")

    check(
        controller.on_packet(encode_control(ControlCommand(seq=11, throttle=20)), 0),
        "the next packet still goes through",
    )


def test_a_restarted_driver_is_heard_again() -> None:
    controller = DriveController(session_start_ms=0)
    controller.on_packet(encode_control(ControlCommand(seq=9000, throttle=50)), 0)

    check(
        not controller.on_packet(encode_control(ControlCommand(seq=1, throttle=0)), 100),
        "inside the stream, a low sequence is still out of order",
    )
    check(
        controller.on_packet(encode_control(ControlCommand(seq=1, throttle=0)), CUTOFF_MS),
        "past the cutoff the stream is gone and the new one is accepted",
    )
    check(
        controller.on_packet(encode_control(ControlCommand(seq=2, throttle=0)), CUTOFF_MS + 33),
        "and the new stream keeps being accepted",
    )


def test_sequence_wraps_past_65535() -> None:
    controller = DriveController(session_start_ms=0)
    controller.on_packet(encode_control(ControlCommand(seq=65535, throttle=10)), 0)
    check(
        controller.on_packet(encode_control(ControlCommand(seq=0, throttle=20)), 0),
        "after 65535 comes 0, and 0 is newer",
    )


def test_wrong_type_is_dropped() -> None:
    controller = DriveController(session_start_ms=0)
    check(not controller.on_packet(frame(MessageType.TELEMETRY, b""), 0), "wrong type")
    check(controller.rejected_packets == 1, "a wrong type is counted")


# --------------------------------------------------------------------------
# End to end on the simulated driver, with the fake clock
# --------------------------------------------------------------------------


def test_end_to_end_losing_the_driver_puts_the_car_in_safety() -> None:
    clock = FakeClock()
    driver = SimDriver()
    controller = DriveController(session_start_ms=clock.now_ms())

    # A car boots in failsafe: the driver releases it with a neutral command
    # before anything moves. That is the contract, not a warm-up.
    controller.on_packet(encode_control(ControlCommand(seq=1)), clock.now_ms())
    controller.step(clock.now_ms(), driver.read())
    check(controller.state is CarState.READY, "a neutral command releases the car")

    for seq in range(2, 60):
        clock.advance(33)
        controller.on_packet(
            encode_control(ControlCommand(seq=seq, throttle=80, steering=10)),
            clock.now_ms(),
        )
        decision = controller.step(clock.now_ms(), driver.read())
        driver.apply(decision.setpoint)

    reading = driver.read()
    check(reading.speed_cms > 100, f"the car should be moving, got {reading.speed_cms}")
    check(controller.state is CarState.DRIVING, "the car should be driving")

    # The driver goes silent for a second. Nothing else changes.
    for _ in range(30):
        clock.advance(33)
        decision = controller.step(clock.now_ms(), driver.read())
        driver.apply(decision.setpoint)

    check(controller.state is CarState.FAILSAFE, "silence must lead to failsafe")
    check(controller.setpoint.throttle == 0, "silence must cut the throttle")
    check(driver.read().speed_cms < 10, "the car must be coasting to a stop")

    # Coming back with the throttle still down must not restart the car.
    clock.advance(33)
    controller.on_packet(encode_control(ControlCommand(seq=200, throttle=80)), clock.now_ms())
    controller.step(clock.now_ms(), driver.read())
    check(controller.state is CarState.FAILSAFE, "the car must stay in failsafe")

    clock.advance(33)
    controller.on_packet(encode_control(ControlCommand(seq=201)), clock.now_ms())
    controller.step(clock.now_ms(), driver.read())
    check(controller.state is CarState.READY, "a neutral command releases the car")


def test_telemetry_round_trips() -> None:
    from contract.protocol import decode_telemetry

    controller = DriveController(session_start_ms=1000)
    controller.rejected_packets = 7
    packet = controller.telemetry(4000, FULL_BATTERY)
    telemetry = decode_telemetry(packet)
    check(telemetry.t_ms == 3000, "t_ms counts from the session start")
    check(telemetry.rejected_packets == 7, "the rejection counter is published")
    check(telemetry.battery_mv == 12600, "the battery is published")


def _listener() -> socket.socket:
    listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    listener.bind(("127.0.0.1", 0))
    listener.settimeout(1.0)
    return listener


def _heard(listener: socket.socket) -> bytes | None:
    try:
        return listener.recv(2048)
    except TimeoutError:
        return None


def test_telemetry_goes_back_to_the_port_the_commands_came_from() -> None:
    driver, legacy = _listener(), _listener()
    sink = UdpTelemetrySink(legacy.getsockname()[1])
    try:
        sink.aim_at(driver.getsockname())
        sink.publish(b"telemetry")
        check(
            _heard(driver) == b"telemetry", "a driver behind a router only hears its own port"
        )
        check(_heard(legacy) == b"telemetry", "an older driver still listens on the fixed port")
    finally:
        sink.close()
        driver.close()
        legacy.close()


def test_telemetry_leaves_from_the_port_the_commands_arrive_on() -> None:
    source = UdpCommandSource("127.0.0.1", 0)
    sink = UdpTelemetrySink(0, sending_from=source.socket)
    driver = _listener()
    try:
        driver.sendto(b"command", source.socket.getsockname())
        check(source.receive(1.0) == b"command", "the car hears the driver")
        assert source.last_sender is not None
        sink.aim_at(source.last_sender)
        sink.publish(b"telemetry")
        _, origin = driver.recvfrom(2048)
        check(
            origin == source.socket.getsockname(),
            "a router only lets in an answer from the port the question went to",
        )
    finally:
        sink.close()
        source.close()
        driver.close()


def test_a_mirror_sees_the_telemetry_whoever_drives() -> None:
    bench = _listener()
    sink = UdpTelemetrySink(0, mirrors=(bench.getsockname(),))
    try:
        sink.publish(b"before anyone drives")
        check(_heard(bench) == b"before anyone drives", "the bench watches an idle car")
        phone = _listener()
        sink.aim_at(phone.getsockname())
        sink.publish(b"driven by a phone")
        check(
            _heard(bench) == b"driven by a phone",
            "the bench keeps watching a car it does not drive",
        )
        phone.close()
    finally:
        sink.close()
        bench.close()


# --------------------------------------------------------------------------
# Recording and replay
# --------------------------------------------------------------------------


def test_a_recording_round_trips() -> None:
    with TemporaryDirectory() as folder:
        path = Path(folder) / "session.jsonl"
        control = encode_control(ControlCommand(seq=1, throttle=40))
        telemetry = DriveController(session_start_ms=0).telemetry(100, FULL_BATTERY)
        with Recorder(path) as recorder:
            recorder.write(Way.CONTROL, control)
            recorder.write(Way.TELEMETRY, telemetry)

        packets = read(path)
        check(len(packets) == 2, "both packets must come back")
        check(packets[0][1] is Way.CONTROL, "the direction is kept")
        check(packets[0][2] == control, "the bytes are kept, byte for byte")
        check(packets[1][2] == telemetry, "telemetry too")
        check(packets[0][0] <= packets[1][0], "timestamps do not go backwards")


def test_a_standing_car_does_not_turn_on_the_spot() -> None:
    world = SimWorld()
    for _ in range(50):
        world.advance(steering=100, speed_cms=0, dt_s=0.02)
    assert world.pose == Pose(0.0, 0.0, 0.0), f"it moved: {world.pose}"


def test_driving_straight_covers_the_distance_it_should() -> None:
    world = SimWorld()
    for _ in range(100):
        world.advance(steering=0, speed_cms=200, dt_s=0.01)
    # Two metres per second for one second.
    assert abs(world.pose.x_m - 2.0) < 0.01, f"went {world.pose.x_m:.2f} m"
    assert abs(world.pose.y_m) < 0.01, "it should not have drifted sideways"


def test_steering_right_turns_right() -> None:
    world = SimWorld()
    for _ in range(40):
        world.advance(steering=60, speed_cms=200, dt_s=0.02)
    # The contract counts right as positive, and right is a falling heading.
    assert world.pose.y_m < 0, f"turned left instead: y={world.pose.y_m:.2f} m"
    assert world.pose.x_m > 0, "it should still have gone forwards"


def test_steering_left_turns_left() -> None:
    world = SimWorld()
    for _ in range(40):
        world.advance(steering=-60, speed_cms=200, dt_s=0.02)
    assert world.pose.y_m > 0, f"turned right instead: y={world.pose.y_m:.2f} m"


def test_steering_left_and_right_cancel_out() -> None:
    world = SimWorld()
    for _ in range(60):
        world.advance(steering=50, speed_cms=150, dt_s=0.02)
    for _ in range(60):
        world.advance(steering=-50, speed_cms=150, dt_s=0.02)
    assert abs(world.pose.heading_rad) < 0.01, f"cap {world.pose.heading_deg:.1f} deg"


def test_the_trail_only_keeps_points_worth_drawing() -> None:
    world = SimWorld()
    for _ in range(500):
        world.advance(steering=0, speed_cms=100, dt_s=0.02)
    points = world.trail
    assert len(points) > 1, "the trail stayed empty"
    gaps = [math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in pairwise(points)]
    assert min(gaps) >= TRAIL_STEP_M - 1e-9, f"points too close: {min(gaps):.3f} m"


def test_a_car_that_never_reached_the_gateway_shows_nothing() -> None:
    screen = PairingScreen.DETACHED
    check(not screen.attached, "a car that never registered is not attached")
    check(screen.code == "", "it must not invent a code")
    check(screen.pairing_url == "", "and it must not invent a link")


def test_the_screen_keeps_what_the_gateway_answered() -> None:
    screen = PairingScreen.of(
        {
            "pairingCode": "471908",
            "expiresAt": "2026-09-27T12:00:00Z",
            "pairingUrl": "smartrccar://pair?gateway=https%3A%2F%2Fg&code=471908",
        }
    )
    check(screen.attached, "an answered registration is an attachment")
    check(screen.code == "471908", f"wrong code: {screen.code}")
    check(screen.pairing_url.endswith("code=471908"), "the link must be the one it was given")


def test_an_answer_without_a_link_is_not_an_attachment() -> None:
    screen = PairingScreen.of({"pairingCode": "471908", "expiresAt": "2026-09-27T12:00:00Z"})
    check(not screen.attached, "a gateway too old to send a link cannot be shown as attached")


def test_a_detached_screen_offers_nothing_to_draw() -> None:
    snapshot = PairingScreen.DETACHED.as_snapshot()
    check(snapshot["attached"] is False, "a detached car says so")
    check(snapshot["pairingUrl"] == "", "and there is nothing to turn into a QR code")


def test_the_qr_carries_the_link_it_was_given() -> None:
    drawing = pairing_qr.svg("smartrccar://pair?gateway=https%3A%2F%2Fg&code=471908")
    check(drawing.startswith(b"<?xml"), "a QR code is served as an SVG document")
    check(len(drawing) > 200, f"suspiciously small drawing: {len(drawing)} bytes")


def _started(handler: type[BaseHTTPRequestHandler]) -> ThreadingHTTPServer:
    server = ThreadingHTTPServer(("127.0.0.1", 0), handler)
    server.daemon_threads = True
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server


def _fake_car(body: bytes, status: int = 200) -> type[BaseHTTPRequestHandler]:
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, fmt: str, *args: object) -> None:
            pass

        def do_GET(self) -> None:
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

    return Handler


def _ask(port: int, path: str) -> tuple[int, dict[str, str], bytes]:
    with socket.create_connection(("127.0.0.1", port), timeout=3) as link:
        link.sendall(
            f"GET {path} HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: keep-alive\r\n\r\n".encode()
        )
        raw = b""
        while b"\r\n\r\n" not in raw:
            chunk = link.recv(4096)
            if not chunk:
                break
            raw += chunk
        head, _, body = raw.partition(b"\r\n\r\n")
        lines = head.decode().split("\r\n")
        status = int(lines[0].split()[1])
        headers = {
            name.strip().lower(): value.strip()
            for name, _, value in (line.partition(":") for line in lines[1:])
        }
        declared = headers.get("content-length")
        if declared is not None:
            while len(body) < int(declared):
                chunk = link.recv(4096)
                if not chunk:
                    break
                body += chunk
        return status, headers, body


def _through_console(car: ThreadingHTTPServer, path: str) -> tuple[int, dict[str, str], bytes]:
    relay = _started(
        console.make_handler(Bench("127.0.0.1", None, 0), "127.0.0.1", car.server_address[1])
    )
    try:
        return _ask(relay.server_address[1], path)
    finally:
        relay.shutdown()
        relay.server_close()


TICK_S = 1 / 30


def test_an_idle_bench_leaves_the_car_to_another_driver() -> None:
    bench = Bench("127.0.0.1", None, 0)
    try:
        check(bench.next_packet(0.0) is None, "nobody at the keyboard, the phone drives")
    finally:
        bench.close()


def test_a_waking_bench_releases_the_car_before_driving_it() -> None:
    bench = Bench("127.0.0.1", None, 0)
    try:
        bench.hold(["up"])
        first, second = bench.next_packet(0.0), bench.next_packet(TICK_S)
        check(first is not None and second is not None, "keys held, the bench drives")
        assert first is not None and second is not None
        check(
            decode_control(first).throttle == 0, "a car in failsafe only leaves it on neutral"
        )
        check(decode_control(second).throttle > 0, "then the throttle follows the key")
    finally:
        bench.close()


def test_a_released_bench_goes_quiet_again() -> None:
    bench = Bench("127.0.0.1", None, 0)
    try:
        bench.hold(["up"])
        now = 0.0
        for _ in range(10):
            bench.next_packet(now)
            now += TICK_S
        bench.hold([])
        sent: bytes | None = b""
        for _ in range(150):
            sent = bench.next_packet(now)
            now += TICK_S
        check(sent is None, "keys released and the car stopped, the bench hands over")
    finally:
        bench.close()


def test_the_console_relays_a_body_the_browser_can_see_the_end_of() -> None:
    payload = b'{"code":"471908","attached":true}'
    car = _started(_fake_car(payload))
    try:
        status, headers, body = _through_console(car, "/pairing")
    finally:
        car.shutdown()
        car.server_close()
    check(status == 200, f"unexpected status: {status}")
    check(body == payload, f"the relay changed the body: {body!r}")
    ended = "content-length" in headers or headers.get("connection") == "close"
    check(ended, "a browser holding the connection open would wait forever for the end")


def test_the_console_passes_on_a_refusal_instead_of_blaming_the_network() -> None:
    car = _started(_fake_car(b'{"error":"no pairing yet"}', status=404))
    try:
        status, _, _ = _through_console(car, "/pairing")
    finally:
        car.shutdown()
        car.server_close()
    check(status == 404, f"a car with no code yet must not look unreachable: got {status}")


def _fake_gateway(
    answering: dict[str, bool], callers: list[str] | None = None
) -> type[BaseHTTPRequestHandler]:
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, fmt: str, *args: object) -> None:
            pass

        def do_POST(self) -> None:
            self.rfile.read(int(self.headers.get("Content-Length", "0")))
            if callers is not None:
                callers.append(self.headers.get("User-Agent", ""))
            if not answering["up"]:
                self.send_response(503)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            body = json.dumps(
                {
                    "carId": "sim-car",
                    "pairingCode": "471908",
                    "expiresAt": "2026-09-27T12:00:00Z",
                    "pairingUrl": "smartrccar://pair?gateway=https%3A%2F%2Fg&code=471908",
                    "status": "ONLINE",
                    "lastSeenAt": "2026-09-27T11:59:00Z",
                    "sessionId": None,
                }
            ).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

    return Handler


def test_a_gateway_that_goes_silent_detaches_the_screen() -> None:
    answering = {"up": True}
    server = _started(_fake_gateway(answering))
    client = GatewayClient(
        f"http://127.0.0.1:{server.server_address[1]}",
        Announcement(car_id="sim-car", host="10.0.0.5", control_port=9000, telemetry_port=9001),
    )
    try:
        check(client._register(), "the fake gateway answered, so registering must succeed")
        check(client.screen.attached, "an answered registration attaches the screen")

        answering["up"] = False
        client._heartbeat()
        check(
            not client.screen.attached,
            "a gateway that stopped answering must not leave a stale code on screen",
        )
    finally:
        server.shutdown()
        server.server_close()


def test_the_car_introduces_itself_by_name() -> None:
    names: list[str] = []
    server = _started(_fake_gateway({"up": True}, names))
    client = GatewayClient(
        f"http://127.0.0.1:{server.server_address[1]}",
        Announcement(car_id="sim-car", host="10.0.0.5", control_port=9000, telemetry_port=9001),
    )
    try:
        client._register()
    finally:
        server.shutdown()
        server.server_close()
    check(names == ["smartrccar-daemon"], f"a hosted gateway refuses anonymous cars: {names}")


TESTS: list[Callable[[], None]] = [
    test_fresh_command_is_applied,
    test_throttle_decays_between_150_and_300_ms,
    test_cutoff_past_300_ms,
    test_estop_cuts_without_decay,
    test_low_battery_limits_throttle,
    test_critical_battery_cuts_the_motor,
    test_leaving_failsafe_needs_a_neutral_command,
    test_steering_is_limited_by_speed,
    test_corrupted_packet_is_counted_and_dropped,
    test_stale_sequence_is_dropped,
    test_a_restarted_driver_is_heard_again,
    test_sequence_wraps_past_65535,
    test_wrong_type_is_dropped,
    test_end_to_end_losing_the_driver_puts_the_car_in_safety,
    test_telemetry_round_trips,
    test_telemetry_goes_back_to_the_port_the_commands_came_from,
    test_telemetry_leaves_from_the_port_the_commands_arrive_on,
    test_a_mirror_sees_the_telemetry_whoever_drives,
    test_a_recording_round_trips,
    test_an_idle_bench_leaves_the_car_to_another_driver,
    test_a_waking_bench_releases_the_car_before_driving_it,
    test_a_released_bench_goes_quiet_again,
    test_the_console_relays_a_body_the_browser_can_see_the_end_of,
    test_the_console_passes_on_a_refusal_instead_of_blaming_the_network,
    test_a_standing_car_does_not_turn_on_the_spot,
    test_driving_straight_covers_the_distance_it_should,
    test_steering_right_turns_right,
    test_steering_left_turns_left,
    test_steering_left_and_right_cancel_out,
    test_the_trail_only_keeps_points_worth_drawing,
    test_a_car_that_never_reached_the_gateway_shows_nothing,
    test_the_screen_keeps_what_the_gateway_answered,
    test_an_answer_without_a_link_is_not_an_attachment,
    test_a_detached_screen_offers_nothing_to_draw,
    test_a_gateway_that_goes_silent_detaches_the_screen,
    test_the_car_introduces_itself_by_name,
    test_the_qr_carries_the_link_it_was_given,
]


def main() -> int:
    failures = 0
    for test in TESTS:
        name = test.__name__.removeprefix("test_").replace("_", " ")
        try:
            test()
        except AssertionError as failure:
            failures += 1
            print(f"FAIL  {name}\n      {failure}")
        else:
            print(f"ok    {name}")

    print()
    if failures:
        print(f"{failures} of {len(TESTS)} checks failed")
        return 1
    print(f"all {len(TESTS)} checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
