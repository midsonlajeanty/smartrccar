from __future__ import annotations

import io

import segno

SCALE = 6
BORDER = 2


def svg(url: str) -> bytes:
    buffer = io.BytesIO()
    segno.make(url, error="m").save(
        buffer, kind="svg", scale=SCALE, border=BORDER, dark="#ffffff", light=None
    )
    return buffer.getvalue()
