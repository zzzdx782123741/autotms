#!/usr/bin/env bash
set -euo pipefail

# Linux 版 Chromium 结合语言包与系统语言环境决定界面语言；仅传 --lang 仍会显示英文。
export LANG=zh_CN.UTF-8
export LANGUAGE=zh_CN:zh

# Kubernetes 根文件系统为只读，Chromium/Crashpad 不能再写镜像内的 /home/browser。
# 登录会话仍由 PROFILE_DIR PVC 保存；这里只存崩溃报告、字体缓存等可丢弃运行时文件。
browser_runtime_home="${BROWSER_RUNTIME_HOME:-/tmp/browser-runtime}"
export HOME="${browser_runtime_home}"
export XDG_CONFIG_HOME="${browser_runtime_home}/.config"
export XDG_CACHE_HOME="${browser_runtime_home}/.cache"
export XDG_RUNTIME_DIR="${browser_runtime_home}/.runtime"
mkdir -p "${XDG_CONFIG_HOME}" "${XDG_CACHE_HOME}" "${XDG_RUNTIME_DIR}"
chmod 0700 "${browser_runtime_home}" "${XDG_CONFIG_HOME}" "${XDG_CACHE_HOME}" "${XDG_RUNTIME_DIR}"

# Debian Chromium 的 --no-first-run 在 Xvfb 容器中曾触发 SIGTRAP；使用其识别的标记避免首启引导。
touch "${PROFILE_DIR}/First Run"

# 同一个已停止容器再次启动时，/tmp 可保留上次 Xvfb 留下的锁和 Socket。
# 入口脚本是容器的首个业务进程，此时本容器内还没有 X Server，可以安全清理当前 DISPLAY。
display_number="${DISPLAY#:}"
display_number="${display_number%%.*}"
rm -f "/tmp/.X${display_number}-lock" "/tmp/.X11-unix/X${display_number}"

service_pids=()
chromium_pid=""

stop_children() {
  if [[ -n "${chromium_pid}" ]] && kill -0 "${chromium_pid}" 2>/dev/null; then
    kill -TERM "${chromium_pid}" 2>/dev/null || true
  fi
  for pid in "${service_pids[@]}"; do
    if kill -0 "${pid}" 2>/dev/null; then
      kill -TERM "${pid}" 2>/dev/null || true
    fi
  done
  wait 2>/dev/null || true
}

handle_termination() {
  trap - TERM INT
  stop_children
  exit 0
}
trap handle_termination TERM INT

# 真实鼠标事件先进入虚拟桌面，再由 X11 交给 Chromium；业务后端不合成验证码轨迹。
Xvfb "${DISPLAY}" -screen 0 1440x900x24 -nolisten tcp &
xvfb_pid=$!
service_pids+=("${xvfb_pid}")

# Xvfb 建立 socket 后 x11vnc 才能连接；直接并行启动会偶发得到一个没有 VNC 后端的“假健康”容器。
for _ in $(seq 1 50); do
  if xdpyinfo -display "${DISPLAY}" >/dev/null 2>&1; then
    break
  fi
  sleep 0.1
done
xdpyinfo -display "${DISPLAY}" >/dev/null

x11vnc -display "${DISPLAY}" -forever -shared -nopw -rfbport 5900 -localhost &
x11vnc_pid=$!
service_pids+=("${x11vnc_pid}")
websockify --web=/usr/share/novnc 6080 localhost:5900 &
websockify_pid=$!
service_pids+=("${websockify_pid}")
python3 /opt/tms-browser/tms_clipboard_server.py &
clipboard_pid=$!
service_pids+=("${clipboard_pid}")
socat TCP-LISTEN:9222,fork,reuseaddr TCP:127.0.0.1:9223 &
cdp_proxy_pid=$!
service_pids+=("${cdp_proxy_pid}")

# 容器以非 root、禁止提权且关闭用户命名空间运行，Chromium 的 Linux setuid sandbox 无法启动。
# MVP 由 Pod/容器边界隔离浏览器，因此显式关闭进程内 sandbox，避免改为特权容器。
# 用户关闭最后一个窗口只代表本次 Chromium 进程结束，不应让共享浏览器服务永久下线。
# 监督循环保留 Xvfb/noVNC，并使用同一 Profile 在短暂退避后重新拉起 Chromium。
while true; do
  # Pod/容器重建或 Chromium 非正常结束时，Profile 中的单实例锁会阻止下一次启动。
  # 本 MVP 严格保持一个 Chromium 实例，因此每次拉起前清理锁不会造成并发写入。
  rm -f "${PROFILE_DIR}/SingletonLock" "${PROFILE_DIR}/SingletonCookie" "${PROFILE_DIR}/SingletonSocket"

  chromium \
    --user-data-dir="${PROFILE_DIR}" \
    --remote-debugging-address=0.0.0.0 \
    --remote-debugging-port=9223 \
    --no-sandbox \
    --disable-dev-shm-usage \
    --no-default-browser-check \
    --lang=zh-CN \
    --accept-lang=zh-CN,zh \
    --window-position=0,0 \
    --window-size=1440,900 \
    "${START_URL}" &
  chromium_pid=$!

  while kill -0 "${chromium_pid}" 2>/dev/null; do
    for pid in "${service_pids[@]}"; do
      if ! kill -0 "${pid}" 2>/dev/null; then
        printf '浏览器基础进程 %s 已退出，交由容器平台重建。\n' "${pid}" >&2
        stop_children
        exit 1
      fi
    done
    sleep 0.25
  done

  chromium_status=0
  wait "${chromium_pid}" || chromium_status=$?
  chromium_pid=""
  printf 'Chromium 已退出（状态 %s），将在短暂退避后重新启动。\n' "${chromium_status}" >&2
  sleep "${CHROMIUM_RESTART_DELAY_SECONDS:-1}"
done
