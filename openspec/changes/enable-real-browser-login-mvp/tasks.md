# 任务

- [x] RED：新增共享浏览器运行时测试，证明当前实现缺少真实 CDP 导航和同源 noVNC 地址。
- [x] GREEN：实现最小 `SharedBrowserRuntime`。
- [x] 更新 nginx，使 `/browser/` 支持鉴权后的 noVNC HTTP/WebSocket 代理。
- [x] 更新 Compose 与 K8s NodePort 清单，部署共享浏览器和 Profile PVC。
- [x] 更新界面与文档，明确真实登录、样例采集边界。
- [x] 运行后端测试、前端测试/构建与 K8s 清单静态验证，并在 Compose 中完成真实 noVNC 视觉验收。
- [ ] 在有 kubeconfig 的目标集群执行一次真实 noVNC 登录/滑块人工验收。
- [x] RED/GREEN：增加简体中文浏览器与本地到远程粘贴能力。
- [x] 在隔离真实容器中验证中文设置页和中英文混合远程文本输入。
- [x] RED/GREEN：增加 noVNC 粘贴就绪/结果确认，禁止未确认时提示成功。
- [x] RED/GREEN：新增登录完成后配置运单页 URL 的前后端行为。
- [x] 修复 16:10 远程画面与 Chromium 窗口尺寸，并完成隔离浏览器冒烟。
- [x] RED/GREEN：支持读取远程 Chromium 当前网址并自动带入运单页配置。
- [x] RED/GREEN：将远程输入改为容器内 UTF-8 X11 剪贴板同步与原生 Ctrl+V，并覆盖中文回归。
- [x] RED/GREEN：完成登录时通过 CDP 自动读取当前活动标签页 URL。
- [x] 使用实际控制台父页面 + noVNC iframe 完成双向链路验收。
