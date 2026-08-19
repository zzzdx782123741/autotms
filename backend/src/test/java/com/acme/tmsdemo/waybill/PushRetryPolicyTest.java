package com.acme.tmsdemo.waybill;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PushRetryPolicyTest {
    @Test
    void 三次重试分别等待一五三十分钟且之后不再重试() {
        Instant now = Instant.parse("2026-08-18T00:00:00Z");
        var policy = new PushRetryPolicy();

        assertThat(Duration.between(now, policy.nextRetryAt(1, now).orElseThrow())).isEqualTo(Duration.ofMinutes(1));
        assertThat(Duration.between(now, policy.nextRetryAt(2, now).orElseThrow())).isEqualTo(Duration.ofMinutes(5));
        assertThat(Duration.between(now, policy.nextRetryAt(3, now).orElseThrow())).isEqualTo(Duration.ofMinutes(30));
        assertThat(policy.nextRetryAt(4, now)).isEmpty();
    }
}
