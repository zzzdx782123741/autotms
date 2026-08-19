# 映射与异常规格

## Requirements

### Requirement: 标准字段

标准运单 MUST 使用 sourceRecordNo 作为来源幂等字段，waybillNo SHALL 为可选字段。模型 SHALL 支持外部订单号、状态、起点、终点、线路、运输方式、运行模式、计划靠车时间、承运商和审批状态。

### Requirement: 受限版本映射

映射 MUST 版本化，并 MUST 只支持 DIRECT、REGEX_EXTRACT、ENUM_MAP、DATETIME_PARSE、NUMBER_CLEAN。系统 MUST NOT 执行用户脚本。激活前 MUST 使用两条真实样例预览并验证 sourceRecordNo。

### Requirement: 异常修复

映射或校验失败 MUST 创建 OPEN 异常，不得创建无效标准运单。用户 SHALL 能编辑标准字段草稿并重新校验；成功后异常 MUST 变为 RESOLVED，并生成 PENDING 运单。

### Requirement: 隐私字段

系统 MUST NOT 保存“车/司机”等非必要敏感字段。
