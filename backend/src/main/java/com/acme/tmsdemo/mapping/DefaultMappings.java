package com.acme.tmsdemo.mapping;

import java.util.List;

public final class DefaultMappings {
    private DefaultMappings() {}

    public static List<MappingRule> forListPage() {
        return List.of(
            MappingRule.direct("运单号", "sourceRecordNo"),
            // 京东 TMS 的列表主键叫“运输任务号”，业务含义等同于本系统来源幂等键。
            MappingRule.direct("运输任务号", "sourceRecordNo"),
            MappingRule.direct("状态", "status"),
            MappingRule.direct("承运商", "carrier"),
            MappingRule.direct("线路", "routeText"),
            MappingRule.regex("线路", "origin", "(?:^|\\n)(?:地区:\\s*)?([^/\\-\\n]+)\\s*(?:/|-)\\s*", 1),
            MappingRule.regex("线路", "destination", "(?:/|-)\\s*([^\\n]+)$", 1),
            MappingRule.direct("始发网点", "origin"),
            MappingRule.direct("目的网点", "destination"),
            MappingRule.direct("运输方式", "transportMode"),
            MappingRule.direct("运行模式", "operationMode"),
            MappingRule.direct("计划靠车时间", "plannedVehicleArrivalAt"),
            MappingRule.direct("外部订单号", "externalOrderNo"),
            MappingRule.direct("审批状态", "approvalStatus"),
            MappingRule.number("预计重量", "weight")
        );
    }
}
