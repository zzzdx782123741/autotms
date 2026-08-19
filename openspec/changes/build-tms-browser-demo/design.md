# MVP 技术设计

## 方案结论

主链路采用“中心 Kubernetes 隔离 Chromium + noVNC”。验证码由客户在远程桌面中亲自完成；VNC 把浏览器收到的真实鼠标/键盘事件传入 X11，不再通过截图坐标或后端合成轨迹。

```mermaid
flowchart LR
  U["客户 Web 浏览器"] --> V["noVNC / WebSocket"]
  V --> C["专属 Chromium Pod"]
  C --> W["第三方运单系统"]
  A["Java API"] --> K["Kubernetes API"]
  K --> C
  A --> M["MySQL"]
  A --> T["模拟 TMS API"]
```

## Demo 与真实运行时

- `demo`：无需集群，用内置交互页和确定性两条样例运单跑产品闭环。它不证明真实验证码或真实采集。
- `kubernetes`：创建 Chromium/noVNC Pod、Service、两个 Ingress 和系统专属 PVC。noVNC 静态资源可加载，真正承载桌面画面的 `/websockify` 必须消费 60 秒一次性令牌。
- 当前 Maven 工程实现了 Kubernetes 编排和令牌，但真实集群、Ingress-NGINX 变量展开、浏览器镜像和 PVC 恢复仍需按验收手册冒烟。

## 会话模式

- 默认 `ON_DEMAND`：产品状态机在登录后进入 `KEEP_ALIVE`；设计目标为 30 分钟后停 Pod、保留 PVC，采集时恢复。
- 可选 `ALWAYS_ON`：针对频繁失效的网站保留 Pod。
- MVP 只实现模式、状态和 PVC 挂载；自动到期回收、重建补登提醒和分布式互斥列为后续。

## 采集边界

MVP 的 `DemoCollectionRuntime` 返回稳定样例，验证归一化、原始 JSON、数据库幂等和模拟推送。真实网站需要新增基于 CDP/Playwright 的采集运行时，并针对一个客户系统保存受限模板；用户不能提交任意 JavaScript。

## 最小安全边界

- 只接受 HTTPS；拒绝 localhost、私网、链路本地与云元数据地址。
- URL 创建时校验；生产采集导航和重定向仍需重复校验。
- 浏览器 Pod 非 root、只读根文件系统、去 capabilities、有限资源、独立 PVC。
- WebSocket 使用 256-bit 随机、服务端仅存 SHA-256 摘要、默认 60 秒、绑定浏览器会话、成功后即删除的令牌；WebSocket Ingress 关闭 access log。
- Demo 密码只来自环境变量；第三方密码和 Cookie 不进入业务 API、数据库或日志。浏览器 Profile 存 PVC；生产上线前需选择存储层加密或应用层加密方案。

## 技术栈

- 前端：Vue 3、TypeScript、Vite、Vitest。
- 后端：Java 21、Spring Boot 3.4、Spring Security、JPA、Flyway。
- 数据：MySQL 8；测试 H2 MySQL 模式；本地 Demo 可用 H2 文件库。
- 部署：Kubernetes、Ingress-NGINX、PVC、Chromium、Xvfb、x11vnc、websockify/noVNC。

完整实现细节、部署参数、风险和验收步骤见 `docs/技术方案.md`。
