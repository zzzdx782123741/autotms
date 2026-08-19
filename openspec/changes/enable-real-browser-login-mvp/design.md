# 技术设计

采用单实例共享浏览器以缩短交付路径：

1. `tms-browser` Deployment 运行 Chromium、Xvfb、x11vnc 与 noVNC，Profile 挂载 RWO PVC。
2. `SharedBrowserRuntime` 解析可信配置中的 `tms-browser` 服务名，并以其 ClusterIP 调用 CDP 打开登录页；这是为了满足 Chromium 对远程调试接口 `Host` 的 DNS 重绑定保护。
3. 返回 `/browser/vnc.html?autoconnect=true&resize=scale&path=browser/websockify`。
4. 前端 nginx 将 `/browser/` 代理至 `tms-browser:6080`，并用 `auth_request` 调用后端 `/api/auth/me`。
5. 控制台的本地粘贴辅助框使用同源 `postMessage` 把文字交给 noVNC；桥接脚本调用同一浏览器容器内的受保护 UTF-8 X11 剪贴板端点，再通过 RFB 发送原生 `Ctrl+V`。这是因为当前 noVNC 与 x11vnc 未协商 Extended Clipboard 时会退回 Latin-1，无法可靠传输中文。
6. noVNC 桥接脚本先向父页面报告就绪，并在完成按键发送后回传结果；控制台仅在收到结果后显示成功，避免把未生效的消息误报为成功。
7. Xvfb 与控制台远程画面统一使用 1440×900（16:10），Chromium 显式使用同尺寸窗口，避免无窗口管理器环境下 `--start-maximized` 失效。
8. 新增系统只采集系统名称和登录页 URL；完成登录后跳转到采集配置页，再保存用户当前找到的运单页 URL。
9. 本机文字进入远程输入框时，文字只经控制台同源、鉴权的 `/browser-clipboard` 入口写入浏览器容器的 X11 `CLIPBOARD`，不进入业务 API、不落盘、不记录日志；随后 noVNC 向已聚焦的远程输入框发送原生 `Ctrl+V`。不再使用会破坏中文的 RFB Latin-1 剪贴板，也不使用对真实业务输入框兼容性不足的逐字 Unicode keysym。
10. 用户点击“完成登录”时，共享浏览器运行时通过 Chromium CDP `/json/list` 读取当前活动 HTTP(S) 标签页 URL，并随完成登录结果返回；控制台跳转后自动预填。该 URL 最终本就需要保存为采集配置，因此不再依赖跨桌面剪贴板搬运。

这是单用户 MVP。共享浏览器意味着多个用户会看到同一桌面，因此不得作为生产多租户方案。

## 风险分级与验证强度

- 高风险核心链路：真实账号输入、验证码交互、浏览器会话与 `/browser/` 访问控制。使用单元测试、完整后端测试、鉴权接口冒烟和真实 noVNC 验收。
- 中风险交互链路：VNC 原生剪贴板粘贴、CDP 当前 URL 获取、完成登录后的 URL 配置和远程画面比例。使用组件测试、运行时测试、生产构建和实际嵌入浏览器冒烟。
- 中风险部署兼容：容器健康检查、Compose 配置和 K8s 资源结构。使用真实容器启动、Compose 解析和 YAML 解析验证；目标集群仍需一次人工验收。
- 低风险展示文案：只做前端测试与生产构建，不增加截图回归或重型 E2E 框架。

为保证 MVP 交付效率，本变更不引入每用户动态 Pod、通配域名、动态 Ingress、自动验证码识别或真实运单采集。
