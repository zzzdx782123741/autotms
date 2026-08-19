# 设计

## 总体设计

GitHub 保存唯一的源代码版本，外部流水线负责构建 `linux/amd64` 镜像并推送到 SWR。Kubernetes Deployment 继续引用稳定标签，人工发布阶段通过 `rollout restart` 使新 Pod 按 `Always` 策略重新拉取镜像。

固定标签减少了运维反复修改 YAML 的成本，但标签本身不可追溯。因此以 Git 提交号、SWR digest 和 Pod `imageID` 组成发布证据链；流水线同时保留提交号归档标签是推荐增强项。

## 服务映射

| 代码范围 | SWR 镜像 | Kubernetes Deployment |
| --- | --- | --- |
| `backend/` | `tms-demo-backend:auto-collection-mvp` | `tms-demo-api` |
| `frontend/` | `tms-demo-frontend:auto-collection-mvp` | `tms-demo-web` |
| `deploy/browser/` | `tms-browser:real-browser-mvp` | `tms-browser` |

## 关键取舍

- 当前开发环境接受稳定标签覆盖，以适配既有流水线和运维习惯。
- 不要求每次修改 Deployment YAML；相同 YAML 的 `apply` 不会产生新 ReplicaSet，也不会主动拉取被覆盖的标签。
- API 和浏览器使用 `Recreate`，发布会短暂中断；只发布变化服务可降低影响。
- 数据库迁移属于高风险步骤，必须在流水线/发布清单中单独识别，并在执行前备份或快照。
- 不在仓库内新增真实流水线凭据或假设某个 CI 产品；文档只规定流水线必须达到的输入、输出和证据。
