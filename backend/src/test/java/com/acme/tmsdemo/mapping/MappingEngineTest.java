package com.acme.tmsdemo.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MappingEngineTest {
    @Test
    void 同一来源字段可以用受限规则映射多个标准字段() {
        var rules = List.of(
            MappingRule.regex("任务信息", "sourceRecordNo", "ID:\\s*(\\d+)", 1),
            MappingRule.regex("任务信息", "status", "状态:\\s*([^\\n]+)", 1),
            MappingRule.regex("线路", "origin", "^([^/]+)\\s*/", 1),
            MappingRule.regex("线路", "destination", "/\\s*([^\\n]+)$", 1),
            MappingRule.direct("运输方式", "transportMode"),
            MappingRule.direct("承运商名称", "carrier")
        );

        var result = new MappingEngine().map(Map.of(
            "任务信息", "状态: 已完成\nID: 010788703",
            "线路", "371WH / 021WW",
            "运输方式", "陆运",
            "承运商名称", "真实承运商"
        ), rules);

        assertThat(result).containsEntry("sourceRecordNo", "010788703")
            .containsEntry("status", "已完成")
            .containsEntry("origin", "371WH")
            .containsEntry("destination", "021WW")
            .containsEntry("transportMode", "陆运")
            .containsEntry("carrier", "真实承运商");
    }

    @Test
    void 缺少来源记录号时拒绝生成标准运单() {
        assertThatThrownBy(() -> new MappingEngine().map(
            Map.of("状态", "已完成"),
            List.of(MappingRule.direct("状态", "status"))))
            .isInstanceOf(MappingValidationException.class)
            .hasMessageContaining("来源记录号");
    }

    @Test
    void 顺丰多行线路应忽略地区代码并提取真实起终点() {
        var result = new MappingEngine().map(
            Map.of("运单号", "010788703", "线路", "地区: 711Y\n371WH - 021WW"),
            DefaultMappings.forListPage());

        assertThat(result.get("origin")).isEqualTo("371WH");
        assertThat(result.get("destination")).isEqualTo("021WW");
        assertThat(result.get("routeText")).isEqualTo("地区: 711Y\n371WH - 021WW");
    }

    @Test
    void 京东任务号和网点字段应生成可用的默认标准映射() {
        var result = new MappingEngine().map(
            Map.of(
                "运输任务号", "RZ20260819001",
                "运输方式", "整车",
                "始发网点", "上海分拨中心",
                "目的网点", "北京分拨中心",
                "预计重量", "1,200 kg"),
            DefaultMappings.forListPage());

        assertThat(result)
            .containsEntry("sourceRecordNo", "RZ20260819001")
            .containsEntry("transportMode", "整车")
            .containsEntry("origin", "上海分拨中心")
            .containsEntry("destination", "北京分拨中心")
            .containsEntry("weight", new java.math.BigDecimal("1200"));
    }
}
