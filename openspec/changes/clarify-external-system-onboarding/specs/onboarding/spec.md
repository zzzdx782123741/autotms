# 外部系统接入规格

## Requirements

### Requirement: 每个连接独立接入

系统 MUST 将接入状态限定在单个外部系统连接。新增第三方账号、租户或需要独立登录状态的业务主体时 MUST 新建连接并执行接入向导；已有连接的日常维护 MUST NOT 强制重跑完整向导。

### Requirement: 五步接入向导

未完成接入的连接 MUST 按“登录外部系统、确认运单列表页、检测来源字段、配置并验证映射、首次归集并推送”的顺序展示接入向导。未来步骤 MUST 在前置条件满足前保持不可用，已完成步骤 SHALL 允许返回。

### Requirement: 局部失效

登录失效 MUST 使登录步骤进入错误状态；来源 URL 缺失 MUST 使页面确认步骤失效；当前来源结构与已激活映射指纹不一致 MUST 使字段检测和映射步骤失效。TMS 推送失败 MUST NOT 使接入向导回退。

### Requirement: 维护总览

完成首次真实试运行的连接 MUST 默认展示配置总览，包含登录、来源页面、字段检测、活动映射、自动归集和最近执行状态。用户 SHALL 能主动重新进入任一已开放配置项。

### Requirement: 自动归集启用门禁

新连接 MUST 预设 Asia/Shanghai 每日 00:00，但 MUST 默认关闭自动归集。只有至少一次 MANUAL 执行结果为 SUCCESS，或 PARTIAL_SUCCESS 且 successCount 大于零时，系统才 MUST 允许启用自动归集。
