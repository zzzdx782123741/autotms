#!/usr/bin/env bash
set -euo pipefail

browser_image="${BROWSER_IMAGE:?请通过 BROWSER_IMAGE 指定待验证镜像}"
container_name="tms-browser-readonly-test-${RANDOM}-${RANDOM}"
container_started=false

cleanup() {
  if [[ "${container_started}" == true ]]; then
    docker stop "${container_name}" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

docker run -d --rm \
  --name "${container_name}" \
  --platform linux/amd64 \
  --read-only \
  --user 10001:10001 \
  --cap-drop ALL \
  --security-opt no-new-privileges \
  --tmpfs /tmp:rw,uid=10001,gid=10001,mode=1777 \
  --tmpfs /browser-profile:rw,uid=10001,gid=10001,mode=0700 \
  "${browser_image}" >/dev/null
container_started=true

for _ in $(seq 1 40); do
  if docker exec "${container_name}" python3 -c 'import urllib.request; urllib.request.urlopen("http://127.0.0.1:9222/json/version", timeout=1)' >/dev/null 2>&1; then
    break
  fi
  sleep 0.25
done

docker exec "${container_name}" python3 -c 'import urllib.request; urllib.request.urlopen("http://127.0.0.1:9222/json/version", timeout=1)' >/dev/null || {
  docker logs --tail=240 "${container_name}" >&2
  echo "只读根文件系统下 Chromium CDP 未就绪。" >&2
  exit 1
}

chromium_pid="$(docker exec "${container_name}" sh -c 'pgrep -o -f "/usr/lib/chromium/chromium"')"
runtime_env="$(docker exec "${container_name}" sh -c "tr '\\000' '\\n' < /proc/${chromium_pid}/environ")"
grep -Fx 'HOME=/tmp/browser-runtime' <<<"${runtime_env}"
grep -Fx 'XDG_CONFIG_HOME=/tmp/browser-runtime/.config' <<<"${runtime_env}"
grep -Fx 'XDG_CACHE_HOME=/tmp/browser-runtime/.cache' <<<"${runtime_env}"

logs="$(docker logs --tail=240 "${container_name}" 2>&1)"
if grep -Fq 'chrome_crashpad_handler: --database is required' <<<"${logs}"; then
  echo "Crashpad 未获得可写数据库目录。" >&2
  exit 1
fi
if grep -Fq 'Trace/breakpoint trap' <<<"${logs}"; then
  echo "Chromium 出现 SIGTRAP。" >&2
  exit 1
fi

echo "PASS：只读根、非 root、最小能力下 Chromium 与 Crashpad 均可启动。"
