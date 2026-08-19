# 运单来源系统展示与筛选规格

## Requirements

### Requirement: 可读的来源系统

运单中心 MUST 使用外部系统连接名称展示每条运单的来源，并 SHALL 同时展示系统 ID 作为辅助追溯信息。若对应连接不存在，系统 MUST 展示“系统 #ID”兜底。

### Requirement: 来源系统筛选

来源系统筛选 MUST 是由当前外部系统连接生成的下拉选项，MUST 包含“全部来源系统”。选择一个系统后，列表 MUST 只保留 `sourceSystemId` 与该连接 ID 一致的运单。
