# The bench: the simulated car, the phone's part, and the console, together.
#
# They share one container on purpose. The driving commands are UDP, which no
# HTTP proxy will carry: keeping the car and the bench side by side means the
# datagrams never leave the container, and the browser only ever speaks HTTP.
FROM ghcr.io/astral-sh/uv:python3.13-bookworm-slim

WORKDIR /app
ENV UV_COMPILE_BYTECODE=1 UV_LINK_MODE=copy PYTHONUNBUFFERED=1

# The README is copied with them: hatchling reads it while building the
# project itself, and a missing one fails the whole sync.
COPY pyproject.toml uv.lock README.md ./
RUN uv sync --locked --no-install-project

COPY contract contract
COPY daemon daemon
COPY simulator simulator
COPY scripts scripts
COPY tests tests
RUN uv sync --locked && ./scripts/generate_proto.sh

# The console. The car's own ports stay inside.
EXPOSE 8000
ENTRYPOINT ["uv", "run", "python", "scripts/devstack.py", \
            "--no-gateway", "--bind", "0.0.0.0"]
