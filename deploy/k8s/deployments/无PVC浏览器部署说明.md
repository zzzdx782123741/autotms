# tms-browser 无 PVC 部署说明

## 什么时候使用

仅当 `browser-profile` PVC 不存在、长期 `Pending`，或目标集群暂时无法提供可用持久卷时，使用 `tms-browser-deployment-no-pvc.yaml`。

该文件只更新 `tms-demo` Namespace 中已有的 `deployment/tms-browser`，不会创建 PV、PVC、Service 或 Secret。它仍依赖已有的 `service/tms-browser` 和镜像拉取 Secret `swr-pull`。

## 重要取舍

浏览器 Profile 改为 Pod 的 `emptyDir`：同一 Pod 内容器崩溃重启时登录态通常仍在；Pod 被 Deployment 重建、迁移或节点故障后，第三方登录态会丢失，需要重新人工登录。它适合当前演示 MVP，但长期每日自动归集仍建议恢复可用的持久化存储。

## 发布

发布前先保留现场证据：

```bash
kubectl -n tms-demo get pod -l app=tms-browser -o wide
kubectl -n tms-demo describe pod -l app=tms-browser
kubectl -n tms-demo get pvc browser-profile
kubectl -n tms-demo logs deployment/tms-browser --tail=200
```

如果事件中明确出现 PVC 未绑定、挂载失败或没有可用 PV，再应用无 PVC 版：

```bash
kubectl apply --server-side --dry-run=server -f tms-browser-deployment-no-pvc.yaml
kubectl apply --server-side -f tms-browser-deployment-no-pvc.yaml
kubectl -n tms-demo rollout status deployment/tms-browser --timeout=10m
```

这次 Pod 模板发生变化，`apply` 会自动触发重建，无需再执行一次 `rollout restart`。以后若只是覆盖了相同的稳定镜像标签，则仍需执行：

```bash
kubectl -n tms-demo rollout restart deployment/tms-browser
kubectl -n tms-demo rollout status deployment/tms-browser --timeout=10m
```

## 验证

```bash
kubectl -n tms-demo get pod -l app=tms-browser -o wide
kubectl -n tms-demo get endpoints tms-browser
kubectl -n tms-demo logs deployment/tms-browser --tail=200
kubectl -n tms-demo get pods -l app=tms-browser \
  -o jsonpath='{range .items[*]}{.metadata.name}{"\t"}{.status.containerStatuses[0].imageID}{"\n"}{end}'
```

当前浏览器镜像期望 digest：

`sha256:e9264b4ec57645b95a74b866e390b1e9fb984bba2148927cc503038d51fdd70b`

如果 Pod 已为 `Ready` 且 Service 有 Endpoint，但页面仍显示 `Internal Server Error`，问题就不在 PVC，需要继续检查 API 日志和 `tms-demo-api` 到 `http://tms-browser:9222` 的集群内连通性。
