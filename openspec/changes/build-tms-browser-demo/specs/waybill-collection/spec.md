# 通用运单采集规格

## Requirements

### Requirement: 通用登录与配置式采集边界

系统 SHALL 允许用户配置任意通过安全校验的 Web 运单系统，但 MUST 明确区分“可登录”和“已支持采集”。未知网站首次接入时不保证自动采集成功。

### Requirement: 受限采集模板

采集模板 MUST 使用受限 JSON DSL，允许的动作仅限导航、等待、定位、点击、读取、翻页和滚动；系统 MUST NOT 执行用户提供的任意 JavaScript。

### Requirement: 自动探测

系统 SHALL 探测标准 HTML table、ARIA grid、常见列表及同源 iframe，并返回候选数据区域、表头和最多 20 行样例数据。

### Requirement: 标准与原始数据双存储

系统 MUST 保存原始记录 JSON、来源 URL、模板版本、抓取批次和抓取时间；标准模型 MUST 以运单号为唯一必填字段。

#### Scenario: 标准映射变更

- GIVEN 原始记录已经保存
- WHEN 技术人员更新字段映射
- THEN 系统可以重新转换历史原始记录
- AND 不需要再次访问第三方网站

### Requirement: 去重和更新

系统 MUST 使用“外部系统配置 ID + 运单号”作为幂等键；重复采集时 SHALL 更新状态等可变字段而非新建重复运单。

### Requirement: 执行边界

每次采集 MUST 配置最大页数、最大记录数和最长运行时间。达到任一边界时 SHALL 正常结束并记录截断原因。

### Requirement: 部分成功

当部分页面成功、后续页面失败时，系统 SHALL 保存已获取记录并将批次标记为 PARTIAL_SUCCESS，同时记录失败步骤。
