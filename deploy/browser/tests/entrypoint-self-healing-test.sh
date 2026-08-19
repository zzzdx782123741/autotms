#!/usr/bin/env bash
set -euo pipefail

browser_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_dir="$(mktemp -d)"
fake_bin="${test_dir}/bin"
profile_dir="${test_dir}/profile"
chromium_count="${test_dir}/chromium-count"
child_pids="${test_dir}/child-pids"
log_file="${test_dir}/entrypoint.log"
display_number=199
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

mkdir -p "${fake_bin}" "${profile_dir}" /tmp/.X11-unix
for command_name in Xvfb xdpyinfo x11vnc websockify python3 socat chromium; do
  ln -s "${browser_dir}/tests/fake-runtime-command.sh" "${fake_bin}/${command_name}"
done

# 复现停止容器后遗留的 X11 锁和 Socket。
touch "${x_lock}" "${x_socket}"

PATH="${fake_bin}:${PATH}" \
DISPLAY=":${display_number}" \
PROFILE_DIR="${profile_dir}" \
START_URL="about:blank" \
CHROMIUM_RESTART_DELAY_SECONDS=0.05 \
TEST_X_LOCK="${x_lock}" \
TEST_X_SOCKET="${x_socket}" \
TEST_CHROMIUM_COUNT="${chromium_count}" \
TEST_CHILD_PIDS="${child_pids}" \
TEST_PROCESS_LIFETIME_SECONDS=30 \
bash "${browser_dir}/entrypoint.sh" >"${log_file}" 2>&1 &
supervisor_pid=$!

for _ in $(seq 1 60); do
  if [[ -f "${chromium_count}" ]] && [[ "$(<"${chromium_count}")" -ge 2 ]]; then
    break
  fi
  if ! kill -0 "${supervisor_pid}" 2>/dev/null; then
    printf '入口脚本在 Chromium 自动恢复前退出。日志：\n' >&2
    sed -n '1,160p' "${log_file}" >&2
    exit 1
  fi
  sleep 0.05
done

actual_count=0
if [[ -f "${chromium_count}" ]]; then
  read -r actual_count < "${chromium_count}"
fi
if [[ "${actual_count}" -lt 2 ]]; then
  printf '期望 Chromium 至少启动 2 次，实际为 %s。日志：\n' "${actual_count}" >&2
  sed -n '1,160p' "${log_file}" >&2
  exit 1
fi

if [[ -e "${x_lock}" || -e "${x_socket}" ]]; then
  printf '入口脚本未清理 DISPLAY :%s 的陈旧 X11 文件。\n' "${display_number}" >&2
  exit 1
fi

kill -TERM "${supervisor_pid}"
wait "${supervisor_pid}"
supervisor_pid=""

printf 'PASS：陈旧 X11 锁已清理，Chromium 退出后已自动拉起。\n'
