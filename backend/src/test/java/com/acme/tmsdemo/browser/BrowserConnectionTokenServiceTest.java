package com.acme.tmsdemo.browser;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class BrowserConnectionTokenServiceTest {
    @Test
    void 令牌只能使用一次且绑定浏览器会话() {
        var service = new BrowserConnectionTokenService(
            Clock.fixed(Instant.parse("2026-08-17T10:00:00Z"), ZoneOffset.UTC), 60);
        String token = service.issue("browser-one");

        assertThat(service.consume("browser-two", token)).isFalse();
        assertThat(service.consume("browser-one", token)).isTrue();
        assertThat(service.consume("browser-one", token)).isFalse();
    }

    @Test
    void 过期令牌被拒绝() {
        var issued = new BrowserConnectionTokenService(
            Clock.fixed(Instant.parse("2026-08-17T10:00:00Z"), ZoneOffset.UTC), 60);
        String token = issued.issue("browser-one");
        issued.setClockForTest(Clock.fixed(Instant.parse("2026-08-17T10:01:01Z"), ZoneOffset.UTC));

        assertThat(issued.consume("browser-one", token)).isFalse();
    }
}
