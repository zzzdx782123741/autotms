# 自动归集规格

## Requirements

### Requirement: 可配置调度

系统 MUST 为每个外部系统保存独立调度配置，默认预设每日 00:00 但保持关闭，时区 MUST 为 Asia/Shanghai。只有首次人工真实归集存在成功记录后，系统才 MUST 允许启用自动抓取。系统 SHALL 支持关闭自动抓取、每日指定时间以及每隔 1、2、4、6、12 小时。

### Requirement: 禁止重叠

同一外部系统存在 RUNNING 批次时，系统 MUST NOT 启动第二个批次。

### Requirement: 执行追溯

每次执行 MUST 保存触发方式、开始时间、结束时间、状态、读取数、成功数、异常数和错误原因。登录失效 MUST 标记为 REAUTH_REQUIRED。

### Requirement: 原始记录不可变

每条抓取记录 MUST 保存原始 JSON、来源 URL、抓取时间和批次；后续编辑 MUST NOT 修改原始 JSON。
