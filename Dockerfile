FROM ghcr.io/astral-sh/uv:python3.13-bookworm-slim

WORKDIR /app
ENV UV_COMPILE_BYTECODE=1 UV_LINK_MODE=copy PYTHONUNBUFFERED=1


COPY pyproject.toml uv.lock README.md ./
RUN uv sync --locked --no-install-project

COPY contract contract
COPY daemon daemon
COPY simulator simulator
COPY scripts scripts
COPY tests tests
RUN uv sync --locked && ./scripts/generate_proto.sh


RUN useradd --system --create-home --uid 10001 rc && chown -R rc:rc /app
USER rc

EXPOSE 8000
ENTRYPOINT ["uv", "run", "python", "scripts/devstack.py", \
            "--no-gateway", "--bind", "0.0.0.0"]
