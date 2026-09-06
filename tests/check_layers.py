"""Fails if the core imports anything from the outside world.

This test is dumb on purpose. It is the only one that stops the architecture
from dissolving under end-of-project pressure.
"""

from __future__ import annotations

import ast
import sys
from pathlib import Path

CORE = Path(__file__).resolve().parent.parent / "daemon" / "domain"

FORBIDDEN = {
    "socket",
    "time",
    "pigpio",
    "asyncio",
    "select",
    "selectors",
    "subprocess",
    "threading",
    "http",
    "urllib",
    "requests",
    "daemon.adapters",
    "daemon.app",
    "daemon.ports",
}


def imported_modules(source: Path) -> set[str]:
    tree = ast.parse(source.read_text(encoding="utf-8"), filename=str(source))
    names: set[str] = set()
    for node in ast.walk(tree):
        if isinstance(node, ast.Import):
            names.update(alias.name for alias in node.names)
        elif isinstance(node, ast.ImportFrom) and node.module is not None:
            names.add(node.module)
    return names


def main() -> int:
    failures: list[str] = []
    for source in sorted(CORE.rglob("*.py")):
        for name in sorted(imported_modules(source)):
            root = name.split(".")[0]
            if name in FORBIDDEN or root in FORBIDDEN:
                failures.append(f"{source.relative_to(CORE.parent.parent)}: {name}")

    if failures:
        print("FAIL - the core reaches outside:")
        for failure in failures:
            print(f"  {failure}")
        return 1

    checked = len(list(CORE.rglob("*.py")))
    print(f"OK - {checked} files in daemon/domain import nothing from the outside")
    return 0


if __name__ == "__main__":
    sys.exit(main())
