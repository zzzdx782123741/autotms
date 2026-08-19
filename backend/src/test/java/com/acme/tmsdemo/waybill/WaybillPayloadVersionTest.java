package com.acme.tmsdemo.waybill;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class WaybillPayloadVersionTest {
    @Test
    void 人工修正标准字段时递增载荷版本以生成新幂等键() {
        var waybill = new Waybill(2L, 1L, "https://source/waybills", 1,
            Map.<String,Object>of("sourceRecordNo", "R-1", "status", "待处理"), "{}");

        waybill.applyManualCorrection(1L, "https://source/waybills", 2,
            Map.<String,Object>of("sourceRecordNo", "R-1", "status", "已修正"), "{}");

        assertThat(waybill.getPayloadVersion()).isEqualTo(2);
        assertThat(waybill.getStatus()).isEqualTo("已修正");
    }
}
