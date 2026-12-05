#!/usr/bin/env bash
# 使用一次性 MySQL 验证初始化 SQL 和全部后端测试。
set -euo pipefail

project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_container_id=
redis_container_id=
cleanup() {
    if [[ -n "$redis_container_id" ]]; then
        docker rm -f "$redis_container_id" >/dev/null
    fi
    if [[ -n "$test_container_id" ]]; then
        docker rm -f "$test_container_id" >/dev/null
    fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

test_password="$(openssl rand -hex 24)"
test_container_id="$(docker run --rm -d --label campusbridge.test=mysql \
    --tmpfs /var/lib/mysql:rw,size=1g -p 127.0.0.1::3306 \
    -e TZ=Asia/Shanghai -e MYSQL_ROOT_PASSWORD="$test_password" -e MYSQL_ROOT_HOST=% \
    -v "$project_root/deploy/mysql/my.cnf:/etc/mysql/conf.d/campusbridge.cnf:ro" \
    mysql:9.7.4)"

redis_container_id="$(docker run --rm -d --label campusbridge.test=redis --tmpfs /data \
    -p 127.0.0.1::6379 redis:8.2-alpine)"
redis_binding="$(docker port "$redis_container_id" 6379/tcp)"
export SPRING_DATA_REDIS_HOST=127.0.0.1
export SPRING_DATA_REDIS_PORT="${redis_binding##*:}"
export CAMPUSBRIDGE_TEST_REDIS_PORT="$SPRING_DATA_REDIS_PORT"

mysql_test() {
    docker exec -i "$test_container_id" sh -c \
        'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=TCP --host=127.0.0.1 --user=root --default-character-set=utf8mb4 "$@"' sh "$@"
}

for attempt in $(seq 1 90); do
    if mysql_test --execute='SELECT 1' >/dev/null 2>&1 &&
        [[ $(docker exec "$redis_container_id" redis-cli ping) == PONG ]]; then
        break
    fi
    if [[ "$attempt" == 90 ]]; then
        printf 'Temporary MySQL or Redis did not become ready within 90 attempts\n' >&2
        docker logs "$test_container_id" >&2
        exit 1
    fi
    sleep 1
done

# 正式 SQL 在临时容器内导入；业务测试分别使用独立测试库。
mysql_test < "$project_root/deploy/mysql/schema.sql"
mysql_test < "$project_root/deploy/mysql/reseed_demo_data.sql"
mysql_test --execute='CREATE DATABASE campusbridge_task_test; CREATE DATABASE campusbridge_content_test;'

sed '/^CREATE SCHEMA IF NOT EXISTS campusbridge;$/d; /^USE campusbridge;$/d' \
    "$project_root/deploy/mysql/schema.sql" | mysql_test campusbridge_task_test

test_binding="$(docker port "$test_container_id" 3306/tcp)"
test_url="jdbc:mysql://127.0.0.1:${test_binding##*:}"
test_options='connectionTimeZone=Asia/Shanghai&sslMode=DISABLED&allowPublicKeyRetrieval=true'
export CAMPUSBRIDGE_TEST_MYSQL_URL="$test_url/campusbridge_task_test?$test_options"
export CAMPUSBRIDGE_TEST_MYSQL_USER=root
export CAMPUSBRIDGE_TEST_MYSQL_PASSWORD="$test_password"
export CAMPUSBRIDGE_MYSQL_TEST_URL="$test_url/campusbridge_content_test?$test_options"
export CAMPUSBRIDGE_MYSQL_TEST_USER=root
export CAMPUSBRIDGE_MYSQL_TEST_PASSWORD="$test_password"
export TZ=Asia/Shanghai

cd "$project_root/backend"
mvn -B -ntp clean checkstyle:check verify
