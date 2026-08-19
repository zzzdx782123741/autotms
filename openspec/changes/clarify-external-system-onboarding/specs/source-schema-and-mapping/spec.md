# 来源字段检测与映射规格

## Requirements

### Requirement: 显式检测真实来源字段

系统 MUST 在用户点击“检测字段”后从已确认的真实列表页读取表头和最多两条样例。系统 MUST 保存字段名、推断类型、来源 URL、检测时间和稳定结构指纹，MUST NOT 保存样例业务值。检测 MUST NOT 创建原始记录、标准运单、异常或推送尝试。

系统 MUST 支持表头表体分离的通用 Element UI 数据表格，MUST NOT 依赖单一第三方系统的容器类名或字段白名单。除空列、操作列和明确的车/司机敏感字段外，检测到的业务字段 MUST 全部进入来源结构，以便管理员决定是否映射。

### Requirement: 确定性映射建议

系统 SHALL 根据标准化字段名、别名字典和已知派生规则给出确定性建议。无法可靠识别的字段 MUST 标记为待配置，MUST NOT 使用大模型或任意脚本猜测。

### Requirement: 标准字段目录

后端 MUST 提供标准字段中文名、代码、数据类型、是否必填、业务说明及允许的转换方式。目录 MUST 包含 sourceRecordNo、waybillNo、externalOrderNo、status、origin、destination、routeText、transportMode、operationMode、plannedVehicleArrivalAt、carrier、approvalStatus、weight 和 codAmount。

### Requirement: 映射验证与激活

映射激活前 MUST 使用最多两条实时样例验证。系统 MUST 验证来源字段存在、目标字段受支持、目标字段唯一、sourceRecordNo 恰好一次、转换方式兼容且必要参数完整。任意规则修改 MUST 使前端上一次验证结果失效。

### Requirement: 版本边界

映射版本 MUST 绑定来源结构指纹。新版本激活后 MUST 只供后续归集使用，MUST NOT 自动覆盖历史成功运单或重处理历史异常。
