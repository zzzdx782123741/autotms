# 共享浏览器运行时需求

## Chromium 自动恢复

共享浏览器运行时 MUST 在 Chromium 主进程正常或异常退出后自动重新启动 Chromium，且 MUST 保持同一 Profile PVC，以便保留有效登录会话。

### 场景：用户关闭最后一个 Chromium 窗口

- GIVEN Xvfb、noVNC、剪贴板和 CDP 代理均正常运行
- WHEN 用户关闭最后一个 Chromium 窗口
- THEN 浏览器容器 MUST 保持运行
- AND Chromium MUST 在短暂退避后重新启动
- AND API MUST 能重新访问 CDP `/json/version`

## 陈旧 X11 锁恢复

共享浏览器运行时 MUST 在容器启动时清理当前 DISPLAY 对应的陈旧 X11 锁和 Socket，避免已停止容器再次启动时永久失败。

### 场景：容器中遗留 Xvfb 锁

- GIVEN 当前容器内没有可用的 X Server
- AND `/tmp/.X<display>-lock` 或 `/tmp/.X11-unix/X<display>` 仍存在
- WHEN 浏览器入口脚本启动
- THEN 陈旧文件 MUST 被移除
- AND Xvfb MUST 成功启动

## 辅助进程失败

入口脚本 MUST 监控 Xvfb、x11vnc、websockify、剪贴板服务和 CDP 代理。任一辅助进程退出时，入口脚本 MUST 以非零状态退出，由 Docker 或 Kubernetes 重建容器。

### 场景：Xvfb 异常退出

- GIVEN Chromium 正在运行
- WHEN Xvfb 异常退出
- THEN 容器主进程 MUST 以非零状态退出
- AND 平台重启策略 MUST 创建新的健康运行实例

## 只读根文件系统下的 Chromium 启动

共享浏览器容器 MUST 保持根文件系统只读。入口脚本 MUST 将 `HOME`、`XDG_CONFIG_HOME` 和 `XDG_CACHE_HOME` 指向 `/tmp` 下由当前非 root 用户可写的运行时目录，以便 Chromium、Crashpad 和字体缓存创建必要文件。该运行时目录 MUST NOT 替代保存登录会话的 `PROFILE_DIR` PVC。

入口脚本 MUST NOT 向 Chromium 传递 `--no-first-run`，避免 Debian Chromium 在容器/Xvfb 环境中的 SIGTRAP 启动回归。入口脚本 MUST 在 `PROFILE_DIR` 中创建 Chromium 的 `First Run` 标记，以避免首次启动引导影响客户登录。

### 场景：只读根文件系统中的首次启动

- GIVEN 容器以用户 `10001` 运行且根文件系统只读
- AND `/tmp` 与 `PROFILE_DIR` 可写
- WHEN 入口脚本启动 Chromium
- THEN Chromium MUST 获得可写的 HOME、配置与缓存目录
- AND Crashpad 数据不得写入 `/home/browser`
- AND 启动参数 MUST NOT 包含 `--no-first-run`
- AND `PROFILE_DIR/First Run` MUST 存在
