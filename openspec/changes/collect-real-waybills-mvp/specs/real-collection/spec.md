# 真实归集需求

## Requirement: 禁止生产假数据

系统 MUST 从已登录第三方页面读取归集数据；运行时不支持或页面结构不匹配时 MUST 明确失败，MUST NOT 返回固定样例作为成功结果。

### Scenario: 运行时无法读取页面

- GIVEN 当前浏览器运行时不支持真实 DOM 读取
- WHEN 用户执行归集
- THEN 接口返回明确错误
- AND 数据库不新增样例运单

## Requirement: 只读第一页归集

系统 MUST 通过受控 CDP 表达式读取已配置运单页的同源 iframe 主表格，MUST NOT 点击或提交第三方页面。

### Scenario: 顺丰任务监控页存在数据

- GIVEN 用户已登录并打开配置的任务监控页
- WHEN 用户执行真实归集
- THEN 系统读取当前第一页顶层表头和可见任务行
- AND 最多处理 100 行
- AND 返回真实读取数量与页数 1

## Requirement: 真实字段归一化

系统 MUST 使用页面真实任务 ID 作为来源单号，并 MUST 保存真实原始字段。

### Scenario: 任务信息包含状态与 ID

- GIVEN 一行的任务信息为“状态: 已完成 ID: 010788703”
- WHEN 系统归一化该行
- THEN `waybillNo` 为 `010788703`
- AND `status` 为 `已完成`
- AND 承运商来自页面的“承运商名称”
- AND 原始页面字段被保留
