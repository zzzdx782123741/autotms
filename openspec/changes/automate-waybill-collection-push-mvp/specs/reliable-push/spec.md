# 可靠推送规格

## Requirements

### Requirement: 推送状态

有效运单 MUST 具有 PENDING、PUSHING、RETRY_WAIT、SUCCESS 或 FAILED 状态。推送失败 MUST 留在运单中心，不得进入映射异常中心。

### Requirement: 幂等和载荷版本

同一载荷的重试 MUST 使用相同幂等键。人工修正标准字段 MUST 增加 payloadVersion 并产生新幂等键。

### Requirement: 自动重试

可重试错误 MUST 在 1、5、30 分钟后重试；三次自动重试耗尽后 MUST 标记 FAILED。参数或认证错误 MUST 直接 FAILED。用户 SHALL 能手动重试 FAILED 运单。

### Requirement: 重启恢复

待推送任务和尝试记录 MUST 持久化，应用重启后 SHALL 继续处理到期任务。
