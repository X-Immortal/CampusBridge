#!/usr/bin/env bash
set -euo pipefail
cd "${PROJECT_DIR:?SERVER_PROJECT_DIR is required}/deploy/prod"
test -f .env

# 未更新的服务继续使用服务器 .env 中记录的镜像。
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

if (( ${#services[@]} > 0 )); then
  registry_config=$(mktemp -d "$PWD/.registry-auth.XXXXXX")
  trap 'rm -rf -- "$registry_config"' EXIT
  export DOCKER_CONFIG="$registry_config"
  printf '%s' "${GHCR_TOKEN:?GHCR_TOKEN is required}" \
    | docker login ghcr.io -u "${GHCR_USER:?GHCR_USER is required}" --password-stdin
  unset GHCR_TOKEN
  docker compose pull "${services[@]}"
fi

docker compose config --quiet
docker compose up -d --no-build --pull never --remove-orphans --wait
curl --fail --silent --show-error --retry 20 --retry-all-errors --retry-delay 3 \
  --connect-timeout 3 --max-time 10 'http://127.0.0.1:18100/api/v1/content?size=1' >/dev/null
curl --fail --silent --show-error http://127.0.0.1:18101/ >/dev/null

sudo -n cp nginx/campusbridge.conf /etc/nginx/sites-available/campusbridge
sudo -n nginx -t
sudo -n systemctl reload nginx
curl --fail --silent --show-error --resolve campusbridge.trueisdui.online:443:127.0.0.1 \
  https://campusbridge.trueisdui.online/api/v1/content?size=1 >/dev/null

save_image() {
  local key="$1" value="$2"
  if grep -q "^$key=" .env; then
    sed -i "s|^$key=.*|$key=$value|" .env
  else
    printf '\n%s=%s\n' "$key" "$value" >> .env
  fi
}
if [[ -n "${CORE_SERVICE_IMAGE:-}" ]]; then save_image CORE_SERVICE_IMAGE "$CORE_SERVICE_IMAGE"; fi
if [[ -n "${FRONTEND_IMAGE:-}" ]]; then save_image FRONTEND_IMAGE "$FRONTEND_IMAGE"; fi
echo 'CampusBridge 服务更新与 HTTPS 健康检查完成。'
