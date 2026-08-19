# Git 流水线发布规格

## Requirements

### Requirement: Git 是发布源头

开发环境更新 MUST 以已验证并提交到 `main` 的代码为输入。流水线 MUST 从对应提交构建镜像，不得把未提交的开发机文件作为发布来源。

### Requirement: 稳定标签覆盖发布

流水线 SHALL 继续覆盖推送三个 Deployment 已锁定的稳定镜像标签。镜像标签保持不变时，Deployment MUST 使用 `imagePullPolicy: Always`，发布步骤 MUST 显式重建发生变化的 Pod。

### Requirement: 按变化服务发布

后端代码变化 SHALL 构建并发布 `tms-demo-api`；前端代码变化 SHALL 构建并发布 `tms-demo-web`；浏览器运行时变化 SHALL 构建并发布 `tms-browser`。未发生变化的服务 SHOULD 不重启，以减少开发环境中断。

### Requirement: 发布可追溯

每次发布 MUST 记录 Git 提交号、流水线构建结果、镜像 digest、Pod `imageID` 和冒烟验证结果。Pod `imageID` MUST 与流水线推送后的目标 digest 一致。

### Requirement: 安全边界

Git 仓库 MUST NOT 保存 SWR 密码、Kubeconfig、第三方系统真实账号密码、`.env` 密钥文件或浏览器运行截图。凭据 MUST 由流水线密钥或 Kubernetes Secret 管理。

### Requirement: 可回滚

稳定标签被覆盖前，流水线 SHOULD 为同一镜像保留提交号归档标签或记录不可变 digest。回滚 MUST 使用已知旧 digest 或归档标签，不得假设稳定标签仍指向旧版本。
