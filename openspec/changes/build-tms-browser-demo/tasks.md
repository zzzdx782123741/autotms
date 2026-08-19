# MVP 实施任务

- [x] 1. 建立 Java 21 + Spring Boot、Vue 3、MySQL/Flyway 工程骨架。
- [x] 2. 以 TDD 实现 URL 最小安全校验、会话状态机、映射、原始数据和幂等。
- [x] 3. 实现单用户登录及受保护 API。
- [x] 4. 实现 Chromium + noVNC 镜像、Kubernetes Pod/PVC/Service/Ingress 编排。
- [x] 5. 以 TDD 实现 60 秒一次性 noVNC WebSocket 令牌。
- [x] 6. 实现内置示例滑块页面、样例采集和模拟 TMS 推送闭环。
- [x] 7. 实现 Vue 核心页面、登录测试、构建和响应式基本布局。
- [x] 8. 提供 Docker Compose、本地 H2 演示模式和 Kubernetes 清单。
- [x] 8.1 将源成果迁入 `/Users/zdx78/Workbuddy/TMS/tms-demo`，核对全部 102 个源受控文件，并在目标目录重新执行测试、构建、清单校验和本地浏览器闭环。
- [ ] 9. 在有 Docker/Kubernetes 的目标环境执行真实 noVNC 滑块、PVC 会话复用和一次完整 E2E（当前机器无 Docker daemon/集群）。
- [ ] 10. 使用客户提供的一个真实运单系统账号固化采集模板并替换样例采集器。

## 后续而非 Demo 阻塞项

- 多租户/RBAC、50+ 并发容量验证、分布式互斥、完整调度与重试。
- 生产级凭据/档案加密、审计、监控、备份和灾备。
- 多站点适配、插件/本地代理备用通道、正式 TMS API。
