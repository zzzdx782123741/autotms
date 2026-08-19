package com.acme.tmsdemo.waybill;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WaybillMapperTest {
    private final WaybillMapper mapper = new WaybillMapper();

    @Test
    void 映射必填字段并清洗重量金额() {
        var result = mapper.map(
            Map.of("单号", "SF10001", "重量列", "12.50 kg", "货款", "¥1,280.30", "额外列", "保留"),
            Map.of("waybillNo", "单号", "weight", "重量列", "codAmount", "货款"));

        assertThat(result.waybillNo()).isEqualTo("SF10001");
        assertThat(result.weight()).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(result.codAmount()).isEqualByComparingTo(new BigDecimal("1280.30"));
        assertThat(result.rawPayload()).containsEntry("额外列", "保留");
    }

    @Test
    void 没有运单号时拒绝生成标准运单() {
        assertThatThrownBy(() -> mapper.map(Map.of("状态", "运输中"), Map.of("waybillNo", "单号")))
            .hasMessageContaining("运单号");
    }
}
