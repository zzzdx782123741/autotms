package com.acme.tmsdemo.collection;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateDefinitionTest {
    @Test
    void 接受受限动作和合理边界() {
        var template = new TemplateDefinition(
            List.of(new TemplateAction("NAVIGATE", "https://example.com/waybills", null),
                new TemplateAction("READ_TABLE", "table", null)),
            new CollectionLimits(20, 1000, 300),
            Map.of("waybillNo", "运单号"));
        assertThatCode(template::validate).doesNotThrowAnyException();
    }

    @Test
    void 拒绝脚本动作和不受控上限() {
        var script = new TemplateDefinition(
            List.of(new TemplateAction("EVALUATE_SCRIPT", null, "document.cookie")),
            new CollectionLimits(20, 1000, 300), Map.of());
        assertThatThrownBy(script::validate).hasMessageContaining("不允许的采集动作");

        var unlimited = new TemplateDefinition(List.of(new TemplateAction("READ_TABLE", "table", null)),
            new CollectionLimits(1001, 100000, 7200), Map.of());
        assertThatThrownBy(unlimited::validate).hasMessageContaining("采集上限");
    }
}
