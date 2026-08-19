package com.acme.tmsdemo.waybill;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Component
public class PushRetryPolicy {
    private static final long[] DELAYS_MINUTES = {1, 5, 30};

    public Optional<Instant> nextRetryAt(int failedAttemptCount, Instant now) {
        if (failedAttemptCount < 1 || failedAttemptCount > DELAYS_MINUTES.length) return Optional.empty();
        return Optional.of(now.plus(DELAYS_MINUTES[failedAttemptCount - 1], ChronoUnit.MINUTES));
    }
}
