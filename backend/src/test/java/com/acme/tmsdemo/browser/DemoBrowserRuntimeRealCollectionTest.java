package com.acme.tmsdemo.browser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoBrowserRuntimeRealCollectionTest {
    @Test
    void 演示运行时禁止用固定样例冒充真实采集() {
        assertThatThrownBy(() -> new DemoBrowserRuntime().readTable("https://carrier.example/waybills"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("不支持真实归集");
    }
}
