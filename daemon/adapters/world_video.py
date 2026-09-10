"""What the car's camera would see, if the car existed.

The video path is real: this only replaces the lens. A pinhole projection of
a flat world with a grid, a few gates and a start line is enough to prove the
whole chain, because the picture answers a question a test pattern cannot:
did my steering actually reach the car?
"""

from __future__ import annotations

import io
import math

from PIL import Image, ImageDraw

from daemon.adapters.sim_driver import SimDriver
from daemon.adapters.sim_world import Pose

WIDTH = 640
HEIGHT = 360
QUALITY = 70
HORIZON_Y = HEIGHT * 0.42
FOCAL = WIDTH * 0.5
# Higher than a real 1:10 car would carry it: at 12 cm the ground folds
# into a band a few pixels tall and the driver sees nothing to steer by.
CAMERA_HEIGHT_M = 0.45
NEAR_M = 0.25

SKY = (26, 28, 34)
GROUND = (17, 17, 20)
GRID = (62, 66, 78)
GATE = (255, 176, 0)
START = (0, 227, 106)
HORIZON = (70, 74, 86)

GRID_HALF_M = 24
GRID_STEP_M = 2
SEGMENT_M = 1.0

# A corridor of gates, so a driver has something to aim at and a viewer can
# tell a straight line from a drift.
GATES: tuple[tuple[float, float], ...] = tuple(
    (x, side * 1.6) for x in (4, 8, 12, 16, 20, 24, 28) for side in (-1, 1)
)


class WorldVideo:
    """The camera. It reads the simulated car's pose and draws the world."""

    def __init__(self, driver: SimDriver) -> None:
        self._driver = driver

    def frame(self) -> bytes | None:
        pose = self._driver.pose
        image = Image.new("RGB", (WIDTH, HEIGHT), SKY)
        draw = ImageDraw.Draw(image)

        draw.rectangle([(0, HORIZON_Y), (WIDTH, HEIGHT)], fill=GROUND)
        draw.line([(0, HORIZON_Y), (WIDTH, HORIZON_Y)], fill=HORIZON)

        self._draw_grid(draw, pose)
        self._draw_start_line(draw, pose)
        self._draw_gates(draw, pose)

        buffer = io.BytesIO()
        image.save(buffer, format="JPEG", quality=QUALITY)
        return buffer.getvalue()

    def close(self) -> None:
        pass

    def _project(self, pose: Pose, x_m: float, y_m: float) -> tuple[float, float] | None:
        dx = x_m - pose.x_m
        dy = y_m - pose.y_m
        cos_h = math.cos(pose.heading_rad)
        sin_h = math.sin(pose.heading_rad)
        forward = dx * cos_h + dy * sin_h
        if forward < NEAR_M:
            return None
        right = -dx * sin_h + dy * cos_h
        return (
            WIDTH / 2 - FOCAL * right / forward,
            HORIZON_Y + FOCAL * CAMERA_HEIGHT_M / forward,
        )

    def _draw_segment(
        self,
        draw: ImageDraw.ImageDraw,
        pose: Pose,
        start: tuple[float, float],
        end: tuple[float, float],
        colour: tuple[int, int, int],
        width: int = 1,
    ) -> None:
        # Whole segments only. Clipping against the camera plane would buy a
        # few pixels at the edge of the screen for a lot of arithmetic.
        first = self._project(pose, *start)
        second = self._project(pose, *end)
        if first is None or second is None:
            return
        draw.line([first, second], fill=colour, width=width)

    def _draw_grid(self, draw: ImageDraw.ImageDraw, pose: Pose) -> None:
        # The grid follows the car in whole steps, so it never runs out and
        # never betrays that the world is only a few metres wide.
        anchor_x = math.floor(pose.x_m / GRID_STEP_M) * GRID_STEP_M
        anchor_y = math.floor(pose.y_m / GRID_STEP_M) * GRID_STEP_M

        for offset in range(-GRID_HALF_M, GRID_HALF_M + 1, GRID_STEP_M):
            line_x = anchor_x + offset
            line_y = anchor_y + offset
            span = range(-GRID_HALF_M, GRID_HALF_M)
            for step in span:
                self._draw_segment(
                    draw,
                    pose,
                    (line_x, anchor_y + step * SEGMENT_M),
                    (line_x, anchor_y + (step + 1) * SEGMENT_M),
                    GRID,
                )
                self._draw_segment(
                    draw,
                    pose,
                    (anchor_x + step * SEGMENT_M, line_y),
                    (anchor_x + (step + 1) * SEGMENT_M, line_y),
                    GRID,
                )

    def _draw_start_line(self, draw: ImageDraw.ImageDraw, pose: Pose) -> None:
        for step in range(-4, 4):
            self._draw_segment(
                draw, pose, (0.0, float(step)), (0.0, float(step + 1)), START, width=3
            )

    def _draw_gates(self, draw: ImageDraw.ImageDraw, pose: Pose) -> None:
        for x_m, y_m in GATES:
            base = self._project(pose, x_m, y_m)
            if base is None:
                continue
            forward = math.hypot(x_m - pose.x_m, y_m - pose.y_m)
            height = FOCAL * 0.45 / max(forward, NEAR_M)
            half = height * 0.22
            draw.polygon(
                [
                    (base[0], base[1] - height),
                    (base[0] - half, base[1]),
                    (base[0] + half, base[1]),
                ],
                fill=GATE,
            )
