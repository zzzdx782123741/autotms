# 设计

## 交互状态

接入状态不单独落库，由外部系统登录状态、waybillUrl、来源结构快照、活动映射及人工执行记录实时计算。未完成接入时展示五步向导；存在成功或有成功记录的部分成功人工批次后展示维护总览。

## 来源结构与推荐

字段检测复用共享 Chromium 的 CDP 表格读取能力。样例仅随响应返回；数据库只保存字段描述 JSON、SHA-256 结构指纹、来源 URL 和检测时间。结构指纹以排序后的字段名、类型和派生标记生成，避免字段顺序变化造成误报。

CDP 检测以可见的 `.el-table` 为候选容器，分别读取主表的 header wrapper 与 body wrapper，并按原始列索引配对；固定列副本、空表头、选择列和“操作”列不作为来源字段。该策略同时覆盖顺丰和京东当前使用的 Element UI 表格结构，不按站点名称维护字段白名单。业务层只排除明确的车/司机敏感字段，其他未知字段保留为“待配置”。

推荐规则使用中文字段别名字典和现有派生字段：运单号或运输任务号映射 sourceRecordNo，承运商名称映射 carrier，线路映射 routeText 并可派生 origin/destination，预计重量映射 weight。未知字段不生成规则。

## API

- `POST /api/browser-sessions/{id}/capture-current-page`：读取会话当前 URL，不改变登录状态。
- `POST /api/external-systems/{id}/source-schema-detections`：检测并保存结构元数据，响应携带临时样例和推荐规则。
- `GET /api/external-systems/{id}/source-schema`：读取最近结构元数据。
- `GET /api/external-systems/{id}/setup-status`：返回五步状态和整体完成状态。
- `GET /api/mapping-metadata`：返回标准字段与转换目录。
- `POST .../mapping-preview`：返回样例级与规则级结果及整体验证摘要。
- `PUT .../mappings`：请求携带规则和 sourceSchemaFingerprint，激活经过服务端验证的新版本。

## 数据与兼容

V3 为 external_system 增加 source_schema_json、source_schema_fingerprint、source_schema_url、source_schema_detected_at；为 mapping_version 增加 source_schema_fingerprint。新连接的 schedule_enabled 默认 false、next_run_at 为 null。迁移时仅保留具备活动映射且存在成功人工执行记录的旧连接调度，其余连接关闭调度。

## 页面

接入向导使用可访问的步骤列表，包含文字状态与 aria-current。映射工作台只允许选择检测字段和标准目录；展示样例、转换参数、预览输出和逐规则错误。所有异步按钮防重复提交，成功、警告和错误使用不同语义提示。

## 实际架构

Web/Nginx 将 `/browser/` 转发到共享 tms-browser noVNC；API 通过共享 CDP 读取当前 URL 和列表。动态创建每系统 Pod、Ingress 或 PVC 不属于当前实现，只作为未来多租户隔离方案。
