#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"

set -a
# shellcheck disable=SC1091
source .env
set +a
: "${MYSQL_CONTAINER:?请在 .env 中填写 MYSQL_CONTAINER}"
: "${MYSQL_PASSWORD:?请在 .env 中填写 MYSQL_PASSWORD}"
if [[ ! "$MYSQL_PASSWORD" =~ ^[a-fA-F0-9]{64}$ ]]; then
  echo 'MYSQL_PASSWORD 必须为 openssl rand -hex 32 生成的 64 位十六进制字符串。' >&2
  exit 1
fi
if [[ "${CAMPUSBRIDGE_IDENTITY_SECRET:-}" != campusbridge-demo-identity-key-for-fixtures-only ]]; then
  echo '演示数据初始化需要 .env.example 中的配套实名密钥。' >&2
  exit 1
fi

docker network inspect shared-mysql >/dev/null
mysql_root() {
  docker exec -i "$MYSQL_CONTAINER" sh -c \
    'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot --batch --skip-column-names'
}

existing=$(mysql_root <<'SQL'
SELECT
  (SELECT COUNT(*) FROM INFORMATION_SCHEMA.SCHEMATA WHERE SCHEMA_NAME = 'campusbridge')
  + (SELECT COUNT(*) FROM mysql.user WHERE User = 'campusbridge');
SQL
)
if [[ "$existing" != 0 ]]; then
  echo 'CampusBridge 数据库或账号已存在，停止初始化。' >&2
  exit 1
fi

mysql_root <<SQL
CREATE DATABASE campusbridge CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'campusbridge'@'%' IDENTIFIED BY '$MYSQL_PASSWORD';
GRANT ALL PRIVILEGES ON campusbridge.* TO 'campusbridge'@'%';
SQL

for sql in ../mysql/schema.sql ../mysql/reseed_demo_data.sql; do
  docker exec -i -e MYSQL_PWD="$MYSQL_PASSWORD" "$MYSQL_CONTAINER" \
    mysql -ucampusbridge campusbridge < "$sql"
done
echo 'CampusBridge 数据库与演示数据初始化完成。'
