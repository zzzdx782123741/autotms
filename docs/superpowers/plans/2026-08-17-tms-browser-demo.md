# TMS 通用运单归集 Demo Implementation Plan

> **范围说明：** 本文件记录最初的详细实施计划。用户随后将目标收缩为最小可行 Demo；当前范围、验收标准和剩余任务以 `openspec/changes/build-tms-browser-demo/proposal.md` 与 `tasks.md` 为准。多租户、高并发、完整调度/重试、多站点和生产运维不再阻塞本次 MVP。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 交付一个 Java + MySQL + Vue 的可运行 Demo，演示隔离浏览器登录、配置式运单采集、标准化以及模拟 TMS API 推送闭环。

**Architecture:** 使用 Spring Boot 模块化单体承载业务与 Kubernetes 编排，Vue 3 提供 Web 界面；`BrowserRuntime` 和 `CollectionRuntime` 均提供 Demo 与 Kubernetes/Playwright 两类实现，使本机无集群时可演示、部署集群后可接入真实 noVNC 浏览器。

**Tech Stack:** Java 21、Spring Boot 3.4、Spring Data JPA、Flyway、MySQL 8、H2、Fabric8 Kubernetes Client、Vue 3、TypeScript、Vite、Vitest、Kubernetes。

## Global Constraints

- 所有用户界面、业务错误、注释和文档使用中文。
- 验证码只允许用户本人在远程浏览器中处理，不实现任何自动打码或绕过。
- 账号密码、Cookie、浏览器档案内容不得进入业务数据库和日志。
- 任意外部 URL 在保存和导航前都必须执行 SSRF 校验。
- 生产代码必须遵循 RED → GREEN → REFACTOR。
- Demo 固定单用户，但所有业务表保留 `tenant_id=demo`。

---

### Task 1: 工程骨架与健康检查

**Files:**
- Create: `backend/pom.xml`
- Create: `backend/src/main/java/com/acme/tmsdemo/TmsDemoApplication.java`
- Create: `backend/src/main/resources/application.yml`
- Create: `backend/src/test/java/com/acme/tmsdemo/ApplicationSmokeTest.java`
- Create: `frontend/package.json`
- Create: `compose.yaml`

**Interfaces:**
- Produces: Spring Boot `/actuator/health`；Vue Vite 开发入口；MySQL 8 服务。

- [ ] 写 `ApplicationSmokeTest`，断言 Spring 上下文可启动。
- [ ] 运行 `mvn -Dtest=ApplicationSmokeTest test`，确认因应用类缺失而失败。
- [ ] 添加最小应用类、依赖和测试配置。
- [ ] 再次运行测试并确认通过。
- [ ] 添加 Vue 骨架与 Compose 配置，执行前后端构建。

### Task 2: 外部系统配置与 URL 安全

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/system/ExternalSystem.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/system/ExternalSystemService.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/system/ExternalSystemController.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/security/SafeUrlValidator.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/security/SafeUrlValidatorTest.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/system/ExternalSystemControllerTest.java`

**Interfaces:**
- Produces: `SafeUrlValidator.validate(String)`；`POST/GET/PATCH/DELETE /api/external-systems`。

- [ ] 先写测试覆盖 HTTPS、公网 HTTP 测试开关、环回、私网、链路本地、云元数据、非法协议和无效主机。
- [ ] 运行测试，确认因校验器不存在而失败。
- [ ] 实现解析与地址段判断，使测试通过。
- [ ] 先写控制器测试，覆盖新增、重复名称、非法 URL 和模式修改。
- [ ] 实现实体、仓储、服务和控制器，使测试通过。

### Task 3: 浏览器状态机与 Demo 运行时

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/BrowserSession.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/BrowserStateMachine.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/BrowserRuntime.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/DemoBrowserRuntime.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/BrowserSessionController.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/browser/BrowserStateMachineTest.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/browser/BrowserSessionControllerTest.java`

**Interfaces:**
- `BrowserRuntime.start(systemId, profileId): RuntimeHandle`
- `BrowserRuntime.stop(RuntimeHandle): void`
- Produces: 创建会话、完成登录、连接令牌和状态查询 API。

- [ ] 先写状态转换测试，覆盖按需、常驻、补登和非法转换。
- [ ] 运行并确认失败。
- [ ] 实现最小状态机并使测试通过。
- [ ] 先写 API 测试，断言连接令牌短时有效且只能兑换一次。
- [ ] 实现 Demo 运行时和会话 API，使测试通过。

### Task 4: Kubernetes 浏览器运行时

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/browser/KubernetesBrowserRuntime.java`
- Create: `deploy/browser/Dockerfile`
- Create: `deploy/browser/entrypoint.sh`
- Create: `deploy/k8s/browser-pod-template.yaml`
- Create: `deploy/k8s/network-policy.yaml`
- Test: `backend/src/test/java/com/acme/tmsdemo/browser/KubernetesBrowserRuntimeTest.java`

**Interfaces:**
- Consumes: `BrowserRuntime`。
- Produces: 带 PVC、Service、Ingress、安全上下文和资源上限的运行时资源。

- [ ] 先写资源构建测试，断言标签、PVC、非 root、安全上下文、资源限额和 Ingress auth 配置。
- [ ] 运行并确认失败。
- [ ] 使用 Fabric8 构建并创建资源，使测试通过。
- [ ] 添加 Chromium/noVNC 镜像与静态清单。
- [ ] 执行 Kubernetes dry-run 校验。

### Task 5: 采集模板与样例探测

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/collection/CollectionTemplate.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/collection/TemplateDefinition.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/collection/CollectionRuntime.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/collection/DemoCollectionRuntime.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/collection/CollectionController.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/collection/TemplateDefinitionTest.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/collection/CollectionFlowTest.java`

**Interfaces:**
- `CollectionRuntime.probe(system, handle): ProbeResult`
- `CollectionRuntime.collect(system, template, limits): CollectionResult`

- [ ] 先写模板校验测试，拒绝未知动作、超限值和任意脚本字段。
- [ ] 运行并确认失败。
- [ ] 实现受限 DSL 模型与校验，使测试通过。
- [ ] 先写 Demo 探测和分页采集测试。
- [ ] 实现可复现的两类样例表格运行时并使测试通过。

### Task 6: 运单双层存储与映射

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/waybill/RawWaybill.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/waybill/Waybill.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/waybill/WaybillMapper.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/waybill/WaybillController.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/waybill/WaybillMapperTest.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/waybill/WaybillIdempotencyTest.java`

**Interfaces:**
- `WaybillMapper.map(raw, mapping): StandardWaybill`
- Produces: `GET /api/waybills`、原始 JSON 查询、重新映射。

- [ ] 先写必填、类型清洗和未知字段保留测试。
- [ ] 运行并确认失败。
- [ ] 实现映射器并使测试通过。
- [ ] 先写同来源同运单更新、不同来源不冲突的持久化测试。
- [ ] 实现双层实体和服务，使测试通过。

### Task 7: 模拟 TMS 接收、推送与重试

**Files:**
- Create: `backend/src/main/java/com/acme/tmsdemo/mocktms/MockTmsController.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/mocktms/MockTmsService.java`
- Create: `backend/src/main/java/com/acme/tmsdemo/mocktms/WaybillPushService.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/mocktms/MockTmsIdempotencyTest.java`
- Test: `backend/src/test/java/com/acme/tmsdemo/mocktms/WaybillPushServiceTest.java`

**Interfaces:**
- Produces: `POST /api/mock-tms/waybills:batch`、接收列表、调用日志、批量推送和单条重试 API。

- [ ] 先写最多 50 条和幂等接收测试。
- [ ] 运行并确认失败。
- [ ] 实现模拟接收端并使测试通过。
- [ ] 先写三次重试、成功/失败状态转换测试。
- [ ] 实现推送服务并使测试通过。

### Task 8: Vue 业务流程

**Files:**
- Create: `frontend/src/router.ts`
- Create: `frontend/src/api.ts`
- Create: `frontend/src/views/SystemsView.vue`
- Create: `frontend/src/views/RemoteLoginView.vue`
- Create: `frontend/src/views/CollectionView.vue`
- Create: `frontend/src/views/WaybillsView.vue`
- Create: `frontend/src/views/MockTmsView.vue`
- Test: `frontend/src/views/*.spec.ts`

**Interfaces:**
- Consumes: Tasks 2、3、5、6、7 的 REST API。

- [ ] 先写系统新增和非法 URL 错误展示测试。
- [ ] 运行并确认失败。
- [ ] 实现系统页并使测试通过。
- [ ] 依次以失败测试驱动远程登录、采集配置、运单与模拟 TMS 页面。
- [ ] 完成响应式布局、加载、空、错误、提交中和防重复提交状态。

### Task 9: 产品技术方案与运行手册

**Files:**
- Create: `docs/产品方案.md`
- Create: `docs/技术方案.md`
- Create: `README.md`
- Modify: `openspec/changes/build-tms-browser-demo/tasks.md`

**Interfaces:**
- Produces: 研发无需询问产品即可实施和部署的长期文档。

- [ ] 写入已确认的主链路、混合模式、适配器边界、备选本地通道和 Demo 验收标准。
- [ ] 写入数据表、API、状态机、Pod 资源、网络安全、日志脱敏和故障恢复细节。
- [ ] 写入本地 Demo、Docker Compose 和 Kubernetes 部署命令。
- [ ] 扫描文档中的占位符、矛盾和未定义术语并修正。

### Task 10: 全链路验证与提交

**Files:**
- Modify: `README.md`
- Modify: `openspec/changes/build-tms-browser-demo/tasks.md`

**Interfaces:**
- Produces: 可复现的验证证据和最终 Git 提交。

- [ ] 运行后端全部测试与打包。
- [ ] 运行前端全部测试与构建。
- [ ] 启动 Demo，执行“新增系统 → 登录 → 探测 → 采集 → 模拟推送”冒烟流程。
- [ ] 执行 Compose 配置校验和 Kubernetes dry-run。
- [ ] 更新 tasks.md 勾选结果、记录未验证的真实账号和集群风险。
- [ ] 提交全部改动，提交信息使用 `feat: 完成通用运单归集 Demo`。
