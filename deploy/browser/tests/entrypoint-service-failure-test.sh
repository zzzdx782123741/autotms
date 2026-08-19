#!/usr/bin/env bash
set -euo pipefail

browser_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_dir="$(mktemp -d)"
fake_bin="${test_dir}/bin"
profile_dir="${test_dir}/profile"
chromium_count="${test_dir}/chromium-count"
child_pids="${test_dir}/child-pids"
log_file="${test_dir}/entrypoint.log"
display_number=198
x_lock="/tmp/.X${display_number}-lock"
x_socket="/tmp/.X11-unix/X${display_number}"
supervisor_pid=""

# bash 已结束但尚未 wait 的子进程会短暂成为僵尸；kill -0 对僵尸仍返回成功，不能据此判为运行中。
process_is_running() {
  local pid="$1"
  kill -0 "${pid}" 2>/dev/null || return 1
  local state
  state="$(ps -o stat= -p "${pid}" 2>/dev/null | tr -d '[:space:]')"
  [[ -n "${state}" && "${state}" != Z* ]]
}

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

PATH="${fake_bin}:${PATH}" \
DISPLAY=":${display_number}" \
PROFILE_DIR="${profile_dir}" \
START_URL="about:blank" \
CHROMIUM_RESTART_DELAY_SECONDS=0.05 \
TEST_X_LOCK="${x_lock}" \
TEST_X_SOCKET="${x_socket}" \
TEST_CHROMIUM_COUNT="${chromium_count}" \
TEST_CHILD_PIDS="${child_pids}" \
TEST_XVFB_LIFETIME_SECONDS=0.2 \
TEST_PROCESS_LIFETIME_SECONDS=30 \
bash "${browser_dir}/entrypoint.sh" >"${log_file}" 2>&1 &
supervisor_pid=$!

exited=false
for _ in $(seq 1 60); do
  if ! process_is_running "${supervisor_pid}"; then
    exited=true
    break
  fi
  sleep 0.05
done

if [[ "${exited}" != true ]]; then
  printf 'Xvfb 退出后入口脚本仍在运行，容器平台无法触发重建。日志：\n' >&2
  sed -n '1,160p' "${log_file}" >&2
  exit 1
fi

set +e
wait "${supervisor_pid}"
status=$?
set -e
supervisor_pid=""
if [[ "${status}" -eq 0 ]]; then
  printf '辅助进程失败时入口脚本必须返回非零状态。日志：\n' >&2
  sed -n '1,160p' "${log_file}" >&2
  exit 1
fi

printf 'PASS：Xvfb 退出后入口脚本以非零状态退出。\n'
