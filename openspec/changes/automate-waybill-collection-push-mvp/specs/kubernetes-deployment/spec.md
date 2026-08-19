# Kubernetes 发布规格

## Requirements

### Requirement: 独立 Deployment 交付物

系统 MUST 为 `tms-browser`、`tms-demo-api`、`tms-demo-web` 分别提供一个只包含对应 Deployment 的 YAML。清单 MUST 使用 `tms-demo` Namespace，并 MUST 保留现有标签选择器、端口、探针、资源限制及运行依赖。

### Requirement: 稳定标签覆盖发布

浏览器 MUST 使用 `tms-browser:real-browser-mvp`，API MUST 使用 `tms-demo-backend:auto-collection-mvp`，Web MUST 使用 `tms-demo-frontend:auto-collection-mvp`。三个容器 MUST 使用 `imagePullPolicy: Always`，以便 Pod 重建时重新解析被覆盖的稳定标签。

### Requirement: 受控升级

浏览器和 API Deployment MUST 使用 `Recreate` 策略，Web Deployment SHALL 使用滚动更新。运维在覆盖推送稳定标签后 MUST 显式执行三个 Deployment 的 `rollout restart`，并 MUST 在发布后记录各 Pod 的实际 `imageID` digest。相同 YAML 的重复 `apply` MUST NOT 被描述为能够独立触发镜像更新。

### 场景：稳定标签已经被新镜像覆盖

- GIVEN 三个稳定标签已被新镜像覆盖推送到 SWR
- WHEN 运维应用 Deployment YAML 并执行 `rollout restart`
- THEN 新 Pod MUST 使用 `Always` 拉取策略重新解析稳定标签
- AND 浏览器与 API MUST 不出现新旧 Pod 重叠
- AND 运维 MUST 能读取实际 `imageID` 作为发布和回滚依据

### Requirement: 无持久卷浏览器降级清单

系统 MUST 额外提供一份仅包含 `tms-browser` Deployment 的无 PVC 清单，供目标集群没有可用 StorageClass、PV 或 PVC 无法绑定时使用。该清单 MUST 使用 Pod 级 `emptyDir` 挂载 `/browser-profile` 与 `/tmp`，MUST NOT 创建或引用 PV/PVC，并 MUST 保留浏览器镜像、端口、探针、非 root、只读根文件系统及资源限制。

无 PVC 清单 MUST 明确说明：容器在同一个 Pod 内重启时 `emptyDir` 可保留，但 Pod 被重新创建、迁移或节点故障后登录 Cookie 与浏览器 Profile 会丢失，需要重新登录第三方系统。因此它是当前 MVP 的可部署降级方案，不是长期定时归集的最终存储方案。

### 场景：目标集群无法提供浏览器持久卷

- GIVEN `browser-profile` PVC 不存在或无法绑定
- WHEN 运维应用无 PVC 浏览器 Deployment
- THEN Pod MUST 不依赖任何 PV/PVC 即可被调度
- AND Chromium MUST 仍可写入 `/browser-profile` 与 `/tmp`
- AND API MUST 仍可通过 Service 访问浏览器的 CDP 端口
- AND 运维 MUST 被告知 Pod 重建后需要重新登录
