# 模拟 TMS 推送规格

## Requirements

### Requirement: 内置模拟接收端

系统 SHALL 提供独立的模拟 TMS 批量接收接口，并在页面展示每次调用的请求时间、批次、结果和失败原因。

### Requirement: 推送状态

每条标准运单 MUST 具有 PENDING、PUSHING、SUCCESS 或 FAILED 推送状态。

### Requirement: 幂等接收

模拟 TMS MUST 使用“来源系统标识 + 运单号”作为幂等键，重复请求 SHALL 返回成功但不得创建重复接收记录。

### Requirement: 重试

推送失败后系统 SHALL 最多自动重试 3 次，并允许用户在页面手动重试。重试 MUST 复用同一幂等键。

### Requirement: 故障演示

Demo SHALL 允许管理员配置模拟失败比例，以验证失败状态和重试流程；默认失败比例 MUST 为 0。
