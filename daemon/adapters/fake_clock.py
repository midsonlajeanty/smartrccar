"""A clock that only moves when a test tells it to.

This is what makes the safety tests instant: a 300 ms timeout is checked by
advancing a counter, not by waiting.
"""

from __future__ import annotations


class FakeClock:
    def __init__(self, start_ms: int = 0) -> None:
        self._now_ms = start_ms

    def now_ms(self) -> int:
        return self._now_ms

    def sleep(self, seconds: float) -> None:
        self.advance(round(seconds * 1000))

    def advance(self, milliseconds: int) -> None:
        if milliseconds < 0:
            raise ValueError("a clock does not go backwards")
        self._now_ms += milliseconds
