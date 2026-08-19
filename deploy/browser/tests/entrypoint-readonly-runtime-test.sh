#!/usr/bin/env bash
set -euo pipefail

browser_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_dir="$(mktemp -d)"
fake_bin="${test_dir}/bin"
profile_dir="${test_dir}/profile"
runtime_home="${test_dir}/runtime-home"
child_pids="${test_dir}/child-pids"
chromium_count="${test_dir}/chromium-count"
runtime_probe="${test_dir}/runtime-probe"
log_file="${test_dir}/entrypoint.log"
display_number=197
x_lock="/tmp/.X${display_number}-lock"
x_socket="/tmp/.X11-unix/X${display_number}"
supervisor_pid=""

cleanup() {
  if [[ -n "${supervisor_pid}" ]] && kill -0 "${supervisor_pid}" 2>/dev/null; then
    kill -TERM "${supervisor_pid}" 2>/dev/null || true
    wait "${supervisor_pid}" 2>/dev/null || true
  fi
  if [[ -f "${child_pids}" ]]; then
    while read -r pid; do
      kill -TERM "${pid}" 2>/dev/null || true
    done < "${child_pids}"
  fi
  rm -f "${x_lock}" "${x_socket}"
  rm -rf "${test_dir}"
}
trap cleanup EXIT

mkdir -p "${fake_bin}" "${profile_dir}" "${runtime_home}" /tmp/.X11-unix
for command_name in Xvfb xdpyinfo x11vnc websockify python3 socat chromium; do
  ln -s "${browser_dir}/tests/fake-runtime-command.sh" "${fake_bin}/${command_name}"
done

PATH="${fake_bin}:${PATH}" \
DISPLAY=":${display_number}" \
PROFILE_DIR="${profile_dir}" \
BROWSER_RUNTIME_HOME="${runtime_home}" \
START_URL="about:blank" \
TEST_X_LOCK="${x_lock}" \
TEST_X_SOCKET="${x_socket}" \
TEST_CHILD_PIDS="${child_pids}" \
TEST_CHROMIUM_COUNT="${chromium_count}" \
TEST_CHROMIUM_RUNTIME_PROBE="${runtime_probe}" \
TEST_CHROMIUM_KEEP_RUNNING=true \
TEST_PROCESS_LIFETIME_SECONDS=30 \
bash "${browser_dir}/entrypoint.sh" >"${log_file}" 2>&1 &
supervisor_pid=$!

for _ in $(seq 1 60); do
  [[ -f "${runtime_probe}" ]] && break
  sleep 0.05
done

[[ -f "${runtime_probe}" ]] || {
  echo "Chromium 未获得运行时探针。日志：" >&2
  sed -n '1,160p' "${log_file}" >&2
  exit 1
}
[[ -f "${runtime_home}/.config/chromium/Crash Reports/handler-database-ready" ]] || {
  echo "Crashpad 未能在可写运行时目录建立数据库。" >&2
  exit 1
}
grep -Fx "HOME=${runtime_home}" "${runtime_probe}"
grep -Fx "XDG_CONFIG_HOME=${runtime_home}/.config" "${runtime_probe}"
grep -Fx "XDG_CACHE_HOME=${runtime_home}/.cache" "${runtime_probe}"
if grep -Fx 'ARG=--no-first-run' "${runtime_probe}"; then
  echo "Chromium 仍携带 --no-first-run，存在 SIGTRAP 回归风险。" >&2
  exit 1
fi
[[ -f "${profile_dir}/First Run" ]] || { echo "Profile 缺少 Chromium First Run 标记。" >&2; exit 1; }

echo "PASS：只读根运行时目录可供 Crashpad 使用，且未传递 --no-first-run。"
