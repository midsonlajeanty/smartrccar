"""The wiring, in one place, in plain sight. No factory, no plugin registry."""

from __future__ import annotations

import logging
import os
import signal
from collections.abc import Callable
from types import FrameType

from daemon.adapters.gateway_client import (
    Announcement,
    GatewayClient,
    PairingScreen,
    local_address,
)
from daemon.adapters.mjpeg_server import MjpegServer
from daemon.adapters.sim_driver import SimDriver
from daemon.adapters.sim_world import GATES
from daemon.adapters.system_clock import SystemClock
from daemon.adapters.test_pattern_video import TestPatternVideo
from daemon.adapters.udp_command_source import UdpCommandSource
from daemon.adapters.udp_telemetry_sink import UdpTelemetrySink
from daemon.adapters.webrtc_video import WebRtcPublisher
from daemon.config import Config, DriverKind
from daemon.domain.controller import DriveController
from daemon.ports import Clock, HardwareDriver, VideoSource

logger = logging.getLogger("rc.daemon")


def build_driver(kind: DriverKind) -> HardwareDriver:
    if kind is DriverKind.SIM:
        return SimDriver()
    from daemon.adapters.pigpio_driver import PigpioDriver

    return PigpioDriver()


def build_video(kind: DriverKind, driver: HardwareDriver) -> VideoSource:
    if kind is not DriverKind.SIM:
        from daemon.adapters.camera_video import CameraVideo

        return CameraVideo()
    # The simulated car films the world it is driving through. The test
    # pattern is still there for when the picture itself is under suspicion.
    if isinstance(driver, SimDriver) and not os.environ.get("RC_TEST_PATTERN"):
        from daemon.adapters.world_video import WorldVideo

        return WorldVideo(driver)
    return TestPatternVideo()


def build_world_snapshot(driver: HardwareDriver) -> Callable[[], dict[str, object]] | None:
    """What the bench draws: where the car is, and where it has been."""
    if not isinstance(driver, SimDriver):
        return None

    def snapshot() -> dict[str, object]:
        pose = driver.pose
        reading = driver.read()
        return {
            "x": round(pose.x_m, 3),
            "y": round(pose.y_m, 3),
            "heading": round(pose.heading_deg, 1),
            "speedCms": reading.speed_cms,
            "batteryMv": reading.battery_mv,
            "trail": [[round(x, 2), round(y, 2)] for x, y in driver.trail],
            "gates": [[x, y] for x, y in GATES],
        }

    return snapshot


def build_gateway_client(
    config: Config, on_session: Callable[[str], None] | None
) -> GatewayClient | None:
    if not config.gateway_url:
        return None
    return GatewayClient(
        on_session=on_session,
        base_url=config.gateway_url,
        announcement=Announcement(
            car_id=config.car_id,
            host=config.advertised_host or local_address(),
            control_port=config.control_port,
            telemetry_port=config.telemetry_port,
        ),
    )


def run(config: Config, clock: Clock, driver: HardwareDriver) -> None:
    source = UdpCommandSource(config.bind_host, config.control_port)
    sink = UdpTelemetrySink(config.telemetry_port, config.telemetry_mirrors, source.socket)
    controller = DriveController(session_start_ms=clock.now_ms())

    video = build_video(config.driver, driver) if config.video_port else None
    stream = None
    publisher = None
    gateway: GatewayClient | None = None
    if video is not None:
        stream = MjpegServer(
            config.bind_host,
            config.video_port,
            video,
            config.video_fps,
            build_world_snapshot(driver),
            lambda: (
                gateway.screen if gateway is not None else PairingScreen.DETACHED
            ).as_snapshot(),
        )
        stream.start()
        if config.signaling_url:
            publisher = WebRtcPublisher(config.signaling_url, video, config.video_fps)

    gateway = build_gateway_client(config, publisher.join if publisher else None)
    if gateway is not None:
        gateway.start(config.register_period_s, config.heartbeat_period_s)

    loop_period_s = 1 / config.loop_hz
    telemetry_period_ms = 1000 // config.telemetry_hz
    next_telemetry_ms = clock.now_ms()
    running = True

    def stop(signum: int, frame: FrameType | None) -> None:
        nonlocal running
        running = False

    signal.signal(signal.SIGINT, stop)
    signal.signal(signal.SIGTERM, stop)

    logger.info(
        "listening for commands on %s:%d, telemetry to port %d, driver=%s",
        config.bind_host,
        config.control_port,
        config.telemetry_port,
        config.driver.value,
    )

    previous_state = controller.state
    try:
        while running:
            packet = source.receive(loop_period_s)
            now_ms = clock.now_ms()
            if packet is not None:
                controller.on_packet(packet, now_ms)
                if source.last_sender is not None:
                    sink.aim_at(source.last_sender)

            reading = driver.read()
            decision = controller.step(now_ms, reading)
            driver.apply(decision.setpoint)
            if isinstance(video, TestPatternVideo):
                video.observe(decision.setpoint)

            if decision.state is not previous_state:
                logger.info("state %s: %s", decision.state.name, decision.reason)
                previous_state = decision.state

            if now_ms >= next_telemetry_ms:
                sink.publish(controller.telemetry(now_ms, reading))
                next_telemetry_ms = now_ms + telemetry_period_ms
    finally:
        if gateway is not None:
            gateway.stop()
        if publisher is not None:
            publisher.stop()
        if stream is not None:
            stream.stop()
        if video is not None:
            video.close()
        driver.close()
        source.close()
        sink.close()
        logger.info("stopped, %d packets rejected", controller.rejected_packets)


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(name)s %(message)s")
    config = Config.from_env()
    run(config, SystemClock(), build_driver(config.driver))
