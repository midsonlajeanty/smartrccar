"""An animated test pattern, so the video path can be built without a camera.

It carries a frame counter, a moving bar and a clock. That is deliberate: a
still image cannot tell you whether the stream is live, frozen or looping,
and those are exactly the three failures worth seeing at a glance.
"""

from __future__ import annotations

import io
import time

from PIL import Image, ImageDraw

from daemon.domain.state import Setpoint

WIDTH = 640
HEIGHT = 360
QUALITY = 70
BAR_WIDTH = 60
COLOURS = (
    (255, 255, 255),
    (255, 176, 0),
    (255, 45, 22),
    (0, 227, 106),
)


class TestPatternVideo:
    def __init__(self) -> None:
        self._count = 0
        self._started_at = time.monotonic()
        self._setpoint = Setpoint()

    def observe(self, setpoint: Setpoint) -> None:
        """The pattern shows what the car was told, so a frozen stream is
        obvious: the bars stop following the thumb."""
        self._setpoint = setpoint

    def frame(self) -> bytes | None:
        self._count += 1
        elapsed = time.monotonic() - self._started_at

        image = Image.new("RGB", (WIDTH, HEIGHT), (18, 18, 22))
        draw = ImageDraw.Draw(image)

        for index, colour in enumerate(COLOURS):
            top = index * HEIGHT // len(COLOURS)
            draw.rectangle([(0, top), (40, top + HEIGHT // len(COLOURS))], fill=colour)

        sweep = int((elapsed * 120) % (WIDTH + BAR_WIDTH)) - BAR_WIDTH
        draw.rectangle([(sweep, 0), (sweep + BAR_WIDTH, HEIGHT)], fill=(44, 44, 52))

        draw.text((60, 24), f"MIRE  {self._count:06d}", fill=(255, 255, 255))
        draw.text((60, 44), f"{elapsed:7.1f} s", fill=(142, 142, 136))
        draw.text(
            (60, 64),
            f"steering {self._setpoint.steering:+4d}   throttle {self._setpoint.throttle:+4d}",
            fill=(142, 142, 136),
        )

        centre = HEIGHT // 2
        draw.line([(60, centre), (WIDTH - 20, centre)], fill=(44, 44, 52))
        steering_x = 60 + int((self._setpoint.steering + 100) / 200 * (WIDTH - 80))
        draw.rectangle(
            [(steering_x - 4, centre - 30), (steering_x + 4, centre + 30)], fill=(255, 255, 255)
        )

        buffer = io.BytesIO()
        image.save(buffer, format="JPEG", quality=QUALITY)
        return buffer.getvalue()

    def close(self) -> None:
        pass
