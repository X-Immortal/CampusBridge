FROM ghcr.io/astral-sh/uv:0.12.15 AS uv
FROM python:3.13-slim AS build
COPY --from=uv /uv /bin/uv
WORKDIR /app
ENV UV_LINK_MODE=copy UV_PYTHON_DOWNLOADS=never
COPY pyproject.toml uv.lock ./
RUN uv sync --locked --no-dev --no-install-project
COPY src ./src
COPY skills ./skills
RUN uv sync --locked --no-dev --no-editable

FROM python:3.13-slim
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home agent
COPY --from=build /app/.venv /app/.venv
COPY alembic.ini ./
COPY migrations ./migrations
ENV PATH="/app/.venv/bin:$PATH" PYTHONUNBUFFERED=1 MEM0_DIR=/tmp/agent-mem0 MEM0_TELEMETRY=false
USER 10001
EXPOSE 8000
CMD ["sh", "-c", "alembic upgrade head && exec uvicorn campusbridge_agent.main:app --host 0.0.0.0 --port 8000"]
