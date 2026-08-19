# TMS 通用运单归集 Demo

中心服务器版最小 Demo：Vue 3 + Java 21 + MySQL。当前单用户 MVP 在 Kubernetes 中运行一个共享 Chromium/noVNC 浏览器，让客户人工登录真实第三方账号并操作验证码；共享浏览器运行时可只读归集已打开运单页的当前第一页真实数据。

## 本地启动（无需 Docker）

前置条件：JDK 21、Maven 3.9+、Node.js 22+ 与 npm。仓库不包含开发机临时下载的 JDK、Maven、`node_modules` 或构建产物。

终端一：

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

终端二：

```bash
cd frontend
npm ci
npm run dev
```

访问 `http://localhost:5173`，账号 `demo`，密码 `demo123`。新增系统时可使用 `https://1.1.1.1/login` 作为界面演示地址；本地 `demo` runtime 不具备真实浏览器，执行归集会明确失败，不会生成样例运单。

## Docker Compose

```bash
docker compose up --build
```

访问 `http://localhost:8088`。该方式使用 MySQL 和真实 Chromium/noVNC 容器；点击远程登录后会在同源页面内显示真实浏览器。

每一条外部系统连接（包括同平台的独立账号、租户或业务主体）都独立完成一次五步接入向导：

1. 在共享远程 Chromium 中完成真实登录，点击“登录完成并继续”。
2. 打开真实运单列表页，点击“读取当前页面并继续”；URL 由 CDP 自动获取，不手工复制。
3. 点击“检测字段”，读取列表结构和最多两条临时样例；样例不落库，也不会生成或推送运单。
4. 管理员确认“来源字段 → 标准字段 → 转换方式”，验证通过后点击“启用此映射”。
5. 点击“首次归集并推送”验证完整真实链路；成功后才可启用默认 `Asia/Shanghai` 每日 `00:00` 的自动归集。

接入完成后页面切换为配置总览。重新登录、修改映射或频率、查看执行记录和“立即归集并推送”都不强制重跑完整向导。来源结构变化时只回退到字段检测和映射步骤。

成功标准化的数据统一进入“运单中心”；TMS 推送失败也保留在这里并支持单条重试。只有映射或字段校验失败的数据进入“异常中心”，原始 JSON 只读。

“模拟 TMS”仍保留为后台验收接口，但不再出现在客户主导航中。

远程 Chromium 默认使用简体中文。若要粘贴本机复制的账号、密码或验证码：先在远程页面点击目标输入框，再把文字粘贴到 noVNC 上方的“待输入到远程浏览器的内容”，等提示“粘贴通道已就绪”后点击“粘贴到远程输入框”。文字经同源鉴权入口写入浏览器容器内的 UTF-8 X11 剪贴板，再发送原生 `Ctrl+V`；该方式兼容 HTTP NodePort，不依赖浏览器 Clipboard API，文字不经过业务 API、不落盘且不记录日志。

登录完成后先点击“登录完成并继续”，再在同一个远程浏览器中打开运单列表并点击“读取当前页面并继续”。后端通过 Chromium CDP 读取当前 HTTP(S) 标签页地址，来源字段也由该真实页面自动检测；界面不允许自由编造来源字段。

## 验证

```bash
cd backend
mvn test

cd ../frontend
npm ci
npm test
npm run build

cd ..
kubectl kustomize deploy/k8s
```

## 当前 NodePort 环境启用真实登录

日常开发环境更新已改为“Git 提交 → 流水线构建并覆盖稳定标签 → 人工发布 → 核对 imageID”。完整说明见 [开发环境更新与部署流程](docs/开发环境更新与部署流程.md)。下面的本地构建命令仅用于流水线不可用时的应急处理，不是默认发布方式；SWR 凭据必须通过本机安全存储或流水线密钥提供，不能写入仓库。

当前集群已经运行 `tms-demo` Namespace 和 Web NodePort `30888`。不要继续使用 `BROWSER_RUNTIME=demo`，按下面步骤更新：

```bash
# 1. 应急：构建并推送三个 amd64 镜像；执行前先通过安全方式登录 SWR。
# 该 SWR 环境曾拒绝 OCI manifest，因此显式输出 Docker v2 媒体类型。
docker buildx build --platform linux/amd64 \
  --provenance=false --sbom=false \
  --output type=registry,name=swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-backend:auto-collection-mvp,oci-mediatypes=false \
  backend
docker buildx build --platform linux/amd64 \
  --provenance=false --sbom=false \
  --output type=registry,name=swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-frontend:auto-collection-mvp,oci-mediatypes=false \
  frontend
docker buildx build --platform linux/amd64 \
  --provenance=false --sbom=false \
  --output type=registry,name=swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-browser:real-browser-mvp,oci-mediatypes=false \
  deploy/browser

# 2. 部署共享 Chromium/noVNC + Profile PVC。
kubectl apply -f deploy/k8s/real-browser-addon.yaml

# 3. 切换 API 到真实共享浏览器，并更新后端/前端镜像。
kubectl -n tms-demo set image deployment/tms-demo-api \
  api=swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-backend:auto-collection-mvp
kubectl -n tms-demo set env deployment/tms-demo-api \
  BROWSER_RUNTIME=shared \
  TMS_DEMO_BROWSER_SHARED_CDP_URL=http://tms-browser:9222 \
  'TMS_DEMO_BROWSER_SHARED_REMOTE_URL=/browser/vnc.html?autoconnect=true&resize=scale&path=browser/websockify'
kubectl -n tms-demo set image deployment/tms-demo-web \
  web=swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-frontend:auto-collection-mvp

# 4. 等待三个组件就绪。
kubectl -n tms-demo rollout status deployment/tms-browser
kubectl -n tms-demo rollout status deployment/tms-demo-api
kubectl -n tms-demo rollout status deployment/tms-demo-web
```

更新后仍从 `http://<节点公网IP>:30888` 访问。新增真实外部系统并填写其 HTTPS 登录 URL，点击“远程登录”应看到真实 Chromium，而不是“第三方运单系统登录演示”。

## 重要边界

- `BROWSER_RUNTIME=shared` 是单用户、单浏览器 MVP；并发客户会共享同一桌面，不可用于生产多租户。
- 共享浏览器模式会读取当前已打开运单页第一页的真实 DOM 数据，最多 100 条；当前不翻页、不点击查询按钮，也不承诺兼容其他页面结构。
- 只有在目标 K8s 集群中实际看到 Chromium 并完成一次真实网站登录/滑块，才能认定核心问题已验证。
