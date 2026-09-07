"""Fails if a core reaches outside its own world.

This test is dumb on purpose. It is the only one that stops the architecture
from dissolving under end-of-project pressure. It covers the three projects,
because the rule is the same everywhere: domain/ knows nobody.
"""

from __future__ import annotations

import ast
import re
import sys
from collections.abc import Iterator
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

PYTHON_FORBIDDEN = frozenset(
    {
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
)

KOTLIN_FORBIDDEN = ("org.springframework", "io.ktor", "android.", "androidx.", "jakarta.")


@dataclass(frozen=True)
class Core:
    label: str
    path: Path
    suffix: str


CORES = (
    Core("daemon", ROOT / "daemon" / "domain", ".py"),
    Core("gateway", ROOT / "gateway/src/main/kotlin/mbds/smartrccar/gateway/domain", ".kt"),
    Core("controller", ROOT / "controller/app/src/main/kotlin", ".kt"),
)

KOTLIN_IMPORT = re.compile(r"^\s*import\s+([\w.]+)", re.MULTILINE)


def python_offences(source: Path) -> Iterator[str]:
    tree = ast.parse(source.read_text(encoding="utf-8"), filename=str(source))
    for node in ast.walk(tree):
        names: list[str] = []
        if isinstance(node, ast.Import):
            names = [alias.name for alias in node.names]
        elif isinstance(node, ast.ImportFrom) and node.module is not None:
            names = [node.module]
        for name in names:
            if name in PYTHON_FORBIDDEN or name.split(".")[0] in PYTHON_FORBIDDEN:
                yield name


def kotlin_offences(source: Path) -> Iterator[str]:
    for name in KOTLIN_IMPORT.findall(source.read_text(encoding="utf-8")):
        if name.startswith(KOTLIN_FORBIDDEN):
            yield name


def main() -> int:
    failures: list[str] = []
    checked = 0

    for core in CORES:
        if not core.path.exists():
            print(f"skip  {core.label}: {core.path.relative_to(ROOT)} does not exist yet")
            continue
        sources = sorted(core.path.rglob(f"*{core.suffix}"))
        if core.label == "controller":
            sources = [path for path in sources if "domain" in path.parts]
        offences = python_offences if core.suffix == ".py" else kotlin_offences
        for source in sources:
            checked += 1
            for name in offences(source):
                failures.append(f"{source.relative_to(ROOT)}: {name}")
        print(f"ok    {core.label}: {len(sources)} files in its core")

    if failures:
        print("\nFAIL - a core reaches outside:")
        for failure in failures:
            print(f"  {failure}")
        return 1

    print(f"\nOK - {checked} core files import nothing from the outside")
    return 0


if __name__ == "__main__":
    sys.exit(main())
