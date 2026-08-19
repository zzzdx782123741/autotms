# 设计

## 数据流

`调度/手动触发 -> collection_run -> raw_record -> mapping_version -> waybill 或 collection_exception -> push_attempt -> Mock TMS`

## 标准模型

来源记录号 `sourceRecordNo` 是来源系统内的幂等标识；`waybillNo` 是可选的正式运单号。标准字段还包括外部订单号、业务状态、起点、终点、线路原文、运输方式、运行模式、计划靠车时间、承运商和审批状态。原始 JSON、来源 URL、抓取批次、抓取时间和映射版本用于追溯。

## 映射

映射规则为受限 JSON：`DIRECT`、`REGEX_EXTRACT`、`ENUM_MAP`、`DATETIME_PARSE`、`NUMBER_CLEAN`。规则保存为版本；每个系统最多一个 ACTIVE 版本。激活新版本只影响未来归集，不重处理 OPEN 异常，也不覆盖成功运单。

## 调度

系统每分钟扫描到期配置。频率仅允许 `DAILY` 与 `INTERVAL`；间隔仅允许 1、2、4、6、12 小时。单个来源系统已有 RUNNING 批次时跳过触发。MVP 使用数据库状态和事务保证同一系统不重叠。

## 推送

标准化成功后创建待推送任务。可重试错误按 1、5、30 分钟重试，最多三次自动重试；不可重试错误直接 FAILED。幂等键为 `waybillId:payloadVersion`，同一载荷的所有网络重试复用该键。

## 页面

- 外部系统详情：登录和 URL、频率、字段映射预览、立即执行、执行历史。
- 运单中心：全部有效标准运单及推送状态，支持单条重试。
- 异常中心：原始数据只读、标准草稿可编辑，重新校验后生成待手动推送运单。

“模拟 TMS”和原独立归集入口从主导航隐藏。

## 共享浏览器自恢复

浏览器容器不再把单次 Chromium 进程直接作为容器主进程，而由入口脚本承担轻量监督职责：用户关闭最后一个窗口时只重启 Chromium，不终止 Xvfb、noVNC、剪贴板和 CDP 代理。任一基础辅助进程异常退出时，监督进程必须以非零状态退出，交由 Docker/Kubernetes 重启整个容器。

容器启动前在确认当前容器尚无可用 X Server 的前提下清理当前 DISPLAY 对应的陈旧锁和 Unix Socket；Chromium 每次拉起前清理 Profile 的 Singleton 锁。Compose 使用 `unless-stopped`，Kubernetes 沿用 Pod 的 `Always` 重启语义。该设计仅解决单容器 MVP 的进程恢复，不引入完整进程管理器。

Kubernetes 的根文件系统为只读，因此 Chromium 不能依赖镜像内的 `/home/browser`。入口脚本将运行时 HOME、XDG 配置和缓存统一设置为 `/tmp/browser-runtime`（`emptyDir`），Crashpad 与字体缓存仅写入该临时目录；登录 Cookie 和 Profile 仍只写入 `/browser-profile` PVC。由于 Debian Chromium 的 `--no-first-run` 在 Xvfb 容器中曾出现 SIGTRAP 回归，入口脚本不再传入该参数，而是在 Profile 中写入 Chromium 识别的 `First Run` 标记。

## Kubernetes 稳定标签发布

浏览器、API、Web 各自提供一个只包含 Deployment 的独立 YAML，沿用现有 Namespace、Service、Secret 和 PVC。三个清单固定使用稳定标签：浏览器 `real-browser-mvp`、API 与 Web `auto-collection-mvp`，并统一配置 `imagePullPolicy: Always`。

稳定标签是 MVP 阶段简化运维的发布入口，不等同于不可变版本。每次发布顺序必须为“本地构建并覆盖推送稳定标签 → 运维显式 `rollout restart` → 等待 rollout → 记录 Pod 的 `imageID` digest”。仅重复 `kubectl apply` 相同 YAML 不会触发新 Pod。浏览器与 API 使用 `Recreate`，避免共享 Profile PVC 冲突和两个调度器重叠；Web 使用滚动更新。回滚依赖发布前记录的 digest 或保留的归档标签。
