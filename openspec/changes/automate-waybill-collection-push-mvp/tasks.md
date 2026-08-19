# 任务

- [x] RED/GREEN：扩展标准模型并迁移既有运单。
- [x] RED/GREEN：实现版本映射、预览和受限转换。
- [x] RED/GREEN：实现抓取批次、不可变原始记录和异常修复。
- [x] RED/GREEN：实现调度配置、到期领取与禁止重叠。
- [x] RED/GREEN：实现持久化推送、幂等键和三次重试。
- [x] RED/GREEN：重构外部系统、运单中心和异常中心页面。
- [x] RED/GREEN：共享浏览器关闭窗口后自动拉起，并可从陈旧 X11 锁恢复。
- [x] RED/GREEN：修复只读根文件系统下 Chromium Crashpad 目录与 `--no-first-run` SIGTRAP 启动风险。
- [x] RED/GREEN：提供不创建也不引用 PV/PVC 的浏览器 MVP 降级 Deployment，并保留启动与安全契约。
- [ ] 完成真实顺丰在线闭环与 K8s 部署验证。
  - [x] 后端 38 项、前端 9 项测试及生产构建通过。
  - [x] 现有 MySQL V1 → V2 迁移通过，20 条历史真实记录完成幂等字段回填。
  - [x] 本地 Compose 健康；前后端 `linux/amd64` 镜像构建通过；K8s 清单可渲染。
  - [ ] 当前共享 Chromium 账号 `testcache` 无运单页角色，需有权限账号重新登录后执行在线抓取。
  - [x] 三个 `linux/amd64` 镜像已推送 SWR，并生成现有 `tms-demo` Namespace 的增量清单。
  - [x] RED/GREEN：生成三个使用稳定标签的独立 Deployment YAML，并验证镜像、拉取策略、升级策略和运行依赖契约。
  - [ ] 本机 `kubectl` 未设置 current-context，尚未更新目标集群。
