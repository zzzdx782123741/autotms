package com.acme.tmsdemo.mocktms;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockTmsServiceTest {
    @Test
    void 相同来源和运单号重复接收仍只有一条() {
        var service = new MockTmsService();
        var item = new MockTmsWaybillInput("sf", "SF10001", "运输中");
        service.receive(List.of(item));
        var second = service.receive(List.of(item));

        assertThat(service.received()).hasSize(1);
        assertThat(second.items().getFirst().duplicate()).isTrue();
    }

    @Test
    void 单批超过五十条时拒绝() {
        var service = new MockTmsService();
        var items = java.util.stream.IntStream.range(0, 51)
            .mapToObj(i -> new MockTmsWaybillInput("sf", "SF" + i, "待揽收")).toList();
        assertThatThrownBy(() -> service.receive(items)).hasMessageContaining("50");
    }
}
