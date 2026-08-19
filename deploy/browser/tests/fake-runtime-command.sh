#!/usr/bin/env bash
set -euo pipefail

command_name="$(basename "$0")"

record_long_running_process() {
  printf '%s\n' "$$" >> "${TEST_CHILD_PIDS}"
  sleep "${TEST_PROCESS_LIFETIME_SECONDS:-30}"
}

case "${command_name}" in
  Xvfb)
    # 模拟真实 Xvfb：陈旧锁未清理时拒绝启动，让测试验证入口脚本的恢复行为。
    if [[ -e "${TEST_X_LOCK}" || -e "${TEST_X_SOCKET}" ]]; then
      exit 91
    fi
    printf '%s\n' "$$" >> "${TEST_CHILD_PIDS}"
    sleep "${TEST_XVFB_LIFETIME_SECONDS:-${TEST_PROCESS_LIFETIME_SECONDS:-30}}"
    ;;
  xdpyinfo)
    exit 0
    ;;
  chromium)
    if [[ -n "${TEST_CHROMIUM_RUNTIME_PROBE:-}" ]]; then
      runtime_probe_dir="${XDG_CONFIG_HOME}/chromium/Crash Reports"
      mkdir -p "${runtime_probe_dir}"
      : > "${runtime_probe_dir}/handler-database-ready"
      printf 'HOME=%s\nXDG_CONFIG_HOME=%s\nXDG_CACHE_HOME=%s\n' \
        "${HOME:-}" "${XDG_CONFIG_HOME:-}" "${XDG_CACHE_HOME:-}" > "${TEST_CHROMIUM_RUNTIME_PROBE}"
      printf 'ARG=%s\n' "$@" >> "${TEST_CHROMIUM_RUNTIME_PROBE}"
    fi

    count=0
    if [[ -f "${TEST_CHROMIUM_COUNT}" ]]; then
      read -r count < "${TEST_CHROMIUM_COUNT}"
    fi
    count=$((count + 1))
    printf '%s\n' "${count}" > "${TEST_CHROMIUM_COUNT}"

    # 第一次退出模拟用户关闭最后一个窗口；第二次保持运行，证明发生了自动恢复。
    if [[ "${count}" -eq 1 ]] && [[ "${TEST_CHROMIUM_KEEP_RUNNING:-false}" != true ]]; then
      exit 0
    fi
    record_long_running_process
    ;;
  x11vnc|websockify|python3|socat)
    record_long_running_process
    ;;
  *)
    printf '不支持的测试命令：%s\n' "${command_name}" >&2
    exit 92
    ;;
esac
