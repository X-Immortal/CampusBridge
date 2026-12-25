#!/usr/bin/env bash
# 使用临时 PostgreSQL 运行后端验收。传入 -k test_core_service 可单独验证双服务交互。
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"
container_id=
cleanup() {
    if [[ -n "$container_id" ]]; then
        docker rm -f "$container_id" >/dev/null
    fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

test_password="$(openssl rand -hex 24)"
container_id="$(docker run --rm -d --label campusbridge.test=pgvector \
    --tmpfs /var/lib/postgresql/data:rw,size=256m -p 127.0.0.1::5432 \
    -e POSTGRES_PASSWORD="$test_password" -e POSTGRES_DB=campusbridge_agent \
    pgvector/pgvector:pg16)"

for attempt in $(seq 1 60); do
    if docker exec "$container_id" pg_isready -h 127.0.0.1 -U postgres >/dev/null 2>&1; then
        break
    fi
    if [[ "$attempt" == 60 ]]; then
        docker logs "$container_id" >&2
        exit 1
    fi
    sleep 1
done

binding="$(docker port "$container_id" 5432/tcp)"
export AGENT_DATABASE_URL="postgresql://postgres:$test_password@127.0.0.1:${binding##*:}/campusbridge_agent"
export JWT_SECRET=ci-example-jwt-secret-at-least-32-bytes
export EMBEDDING_DIMS=8
uv sync --locked
uv run --locked alembic upgrade head
uv run --locked ruff check
uv run --locked pyright
uv run --locked pytest tests/unit tests/integration "$@"
uv run --locked alembic check
