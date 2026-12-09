#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "${PROJECT_DIR:?SERVER_PROJECT_DIR is required}/deploy/prod"
project_dir="$(cd ../.. && pwd)"

: "${MYSQL_PASSWORD:?MYSQL_PASSWORD is required}"
: "${JWT_SECRET:?JWT_SECRET is required}"
: "${CAMPUSBRIDGE_IDENTITY_SECRET:?CAMPUSBRIDGE_IDENTITY_SECRET is required}"
reset_demo_db="${RESET_DEMO_DB:-false}"
if [[ "$reset_demo_db" != true && "$reset_demo_db" != false ]]; then
  printf 'RESET_DEMO_DB 必须为 true 或 false。\n' >&2
  exit 1
fi

default_mysql_url='jdbc:mysql://mysql:3306/campusbridge?connectionTimeZone=Asia/Shanghai&sslMode=DISABLED&allowPublicKeyRetrieval=true'
mysql_url="${MYSQL_URL:-$default_mysql_url}"
mysql_user="${MYSQL_USERNAME:-campusbridge}"
mysql_network="${MYSQL_DOCKER_NETWORK:-campusbridge-database}"
mysql_password="$MYSQL_PASSWORD"
jdbc_pattern='^jdbc:mysql://([a-zA-Z0-9][a-zA-Z0-9.-]*|\[[0-9a-fA-F:.]+\])(:([0-9]{1,5}))?/([a-zA-Z0-9_][a-zA-Z0-9_-]{0,63})(\?[^[:space:]#]*)?$'
if [[ ! "$mysql_url" =~ $jdbc_pattern ]]; then
  printf 'MYSQL_URL 必须是指向单台 MySQL 主机和一个数据库的 JDBC 地址。\n' >&2
  exit 1
fi
mysql_host="${BASH_REMATCH[1]}"
mysql_host="${mysql_host#[}"
mysql_host="${mysql_host%]}"
mysql_port="${BASH_REMATCH[3]:-3306}"
mysql_database="${BASH_REMATCH[4]}"
if (( 10#$mysql_port < 1 || 10#$mysql_port > 65535 )); then
  printf 'MYSQL_URL 的端口必须在 1 到 65535 之间。\n' >&2
  exit 1
fi
mysql_port=$((10#$mysql_port))

staging_dir="$(mktemp -d "$PWD/.deployment.XXXXXX")"
backup_tmp=
cleanup() {
  if [[ -n "$backup_tmp" ]]; then
    rm -f -- "$backup_tmp"
  fi
  rm -rf -- "$staging_dir"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

write_env_value() {
  local key="$1" value="$2"
  value="${value//\\/\\\\}"
  value="${value//\"/\\\"}"
  value="${value//$'\n'/\\n}"
  value="${value//$'\r'/\\r}"
  value="${value//$'\t'/\\t}"
  value="${value//\$/\$\$}"
  printf '%s="%s"\n' "$key" "$value"
}
{
  write_env_value MYSQL_URL "$mysql_url"
  write_env_value MYSQL_USERNAME "$mysql_user"
  write_env_value MYSQL_DOCKER_NETWORK "$mysql_network"
  write_env_value MYSQL_PASSWORD "$mysql_password"
  write_env_value JWT_SECRET "$JWT_SECRET"
  write_env_value CAMPUSBRIDGE_IDENTITY_SECRET "$CAMPUSBRIDGE_IDENTITY_SECRET"
  write_env_value CAMPUSBRIDGE_MAIL_API_BASE "${CAMPUSBRIDGE_MAIL_API_BASE:-}"
  write_env_value CAMPUSBRIDGE_MAIL_API_KEY "${CAMPUSBRIDGE_MAIL_API_KEY:-}"
} > "$staging_dir/app.env"
mv -f -- "$staging_dir/app.env" .env
: >> .deployed-images.env
chmod 600 .env .deployed-images.env
unset MYSQL_URL MYSQL_USERNAME MYSQL_DOCKER_NETWORK MYSQL_PASSWORD JWT_SECRET \
  CAMPUSBRIDGE_IDENTITY_SECRET CAMPUSBRIDGE_MAIL_API_BASE CAMPUSBRIDGE_MAIL_API_KEY

services=()
if [[ -n "${CORE_SERVICE_IMAGE:-}" ]]; then
  export CORE_SERVICE_IMAGE
  services+=(core-service)
else
  unset CORE_SERVICE_IMAGE
fi
if [[ -n "${FRONTEND_IMAGE:-}" ]]; then
  export FRONTEND_IMAGE
  services+=(frontend)
else
  unset FRONTEND_IMAGE
fi
registry_token="${GHCR_TOKEN:-}"
unset GHCR_TOKEN

compose() {
  docker compose --env-file .env --env-file .deployed-images.env "$@" </dev/null
}

mysql_client() {
  local client="$1"
  shift
  MYSQL_PWD="$mysql_password" docker run --rm -i --network "$mysql_network" -e MYSQL_PWD \
    mysql:9.7.4 "$client" --protocol=TCP --host="$mysql_host" --port="$mysql_port" \
    --user="$mysql_user" --default-character-set=utf8mb4 "$@"
}

wait_for_backend() {
  curl --fail --silent --show-error --retry 20 --retry-all-errors --retry-delay 3 \
    --connect-timeout 3 --max-time 10 'http://127.0.0.1:18100/api/v1/content?size=1' >/dev/null
}

compose config --quiet

backup_dir="$project_dir/backups"
mkdir -p -- "$backup_dir"
backup_tmp="$(mktemp "$backup_dir/.campusbridge-XXXXXX")"
mysql_client mysqldump --no-tablespaces --single-transaction --skip-lock-tables --set-gtid-purged=OFF --skip-masking-policies \
  "$mysql_database" </dev/null \
  | gzip -c > "$backup_tmp"
backup_file="$backup_dir/campusbridge-$(date -u +%Y%m%dT%H%M%S%NZ).sql.gz"
mv -- "$backup_tmp" "$backup_file"
backup_tmp=
shopt -s nullglob
backups=("$backup_dir"/campusbridge-*.sql.gz)
shopt -u nullglob
if (( ${#backups[@]} > 5 )); then
  rm -- "${backups[@]:0:${#backups[@]}-5}"
fi
printf '已备份数据库 %s 至 %s。\n' "$mysql_database" "$backup_file"

if (( ${#services[@]} > 0 )); then
  registry_config="$staging_dir/registry"
  mkdir -- "$registry_config"
  printf '%s' "${registry_token:?GHCR_TOKEN is required}" \
    | DOCKER_CONFIG="$registry_config" docker login ghcr.io -u "${GHCR_USER:?GHCR_USER is required}" --password-stdin
  DOCKER_CONFIG="$registry_config" compose pull "${services[@]}"
fi
unset registry_token

if [[ "$reset_demo_db" == true ]]; then
  test -r "$project_dir/deploy/mysql/reseed_demo_data.sql"
  compose stop core-service
  drop_tables="$(mysql_client mysql --database="$mysql_database" --binary-mode --batch --raw --skip-column-names <<'SQL'
SELECT CONCAT('DROP TABLE ', CHAR(96), REPLACE(table_name, CHAR(96), REPEAT(CHAR(96), 2)), CHAR(96), ';')
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
ORDER BY table_name;
SQL
)"
  printf '%s\n' 'SET SESSION FOREIGN_KEY_CHECKS=0;' "$drop_tables" \
    | mysql_client mysql --database="$mysql_database" --binary-mode
fi

compose up -d --no-build --pull never --remove-orphans --wait
wait_for_backend

if [[ "$reset_demo_db" == true ]]; then
  mysql_client mysql --database="$mysql_database" --binary-mode < "$project_dir/deploy/mysql/reseed_demo_data.sql"
  if [[ "$(compose exec -T redis redis-cli FLUSHDB)" != OK ]]; then
    printf '清空演示环境 Redis 失败。\n' >&2
    exit 1
  fi
  compose restart core-service
  wait_for_backend
fi

curl --fail --silent --show-error --connect-timeout 3 --max-time 10 http://127.0.0.1:18101/ >/dev/null

sudo -n cp nginx/campusbridge.conf /etc/nginx/sites-available/campusbridge
sudo -n nginx -t
sudo -n systemctl reload nginx
curl --fail --silent --show-error --resolve campusbridge.trueisdui.online:443:127.0.0.1 \
  --connect-timeout 3 --max-time 10 'https://campusbridge.trueisdui.online/api/v1/content?size=1' >/dev/null

core_container="$(compose ps -q core-service)"
frontend_container="$(compose ps -q frontend)"
core_image="$(docker inspect --format '{{.Config.Image}}' "$core_container")"
frontend_image="$(docker inspect --format '{{.Config.Image}}' "$frontend_container")"
{
  write_env_value CORE_SERVICE_IMAGE "$core_image"
  write_env_value FRONTEND_IMAGE "$frontend_image"
} > "$staging_dir/images.env"
mv -f -- "$staging_dir/images.env" .deployed-images.env
printf 'CampusBridge 服务更新与 HTTPS 健康检查完成。\n'
