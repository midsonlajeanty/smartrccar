"""The real camera, through picamera2. Skeleton until the hardware is here.

The import is deferred to construction for the same reason as pigpio: the
whole project has to keep running on a laptop where this module does not
exist.
"""

from __future__ import annotations

import io
from typing import Any

WIDTH = 640
HEIGHT = 360


class CameraVideo:
    def __init__(self) -> None:
        try:
            from picamera2 import Picamera2
        except ModuleNotFoundError as exc:
            raise SystemExit(
                "the camera needs picamera2, which only exists on the Pi. "
                "On a laptop, leave RC_DRIVER=sim and you get the test pattern."
            ) from exc

        self._camera: Any = Picamera2()
        self._camera.configure(
            self._camera.create_video_configuration(main={"size": (WIDTH, HEIGHT)})
        )
        self._camera.start()

    def frame(self) -> bytes | None:
        buffer = io.BytesIO()
        self._camera.capture_file(buffer, format="jpeg")
        return buffer.getvalue()

    def close(self) -> None:
        self._camera.stop()
