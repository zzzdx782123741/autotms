package com.acme.tmsdemo.waybill;

import com.acme.tmsdemo.mocktms.MockTmsService;
import com.acme.tmsdemo.mocktms.MockTmsWaybillInput;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class WaybillPushService {
    private final WaybillRepository waybills;
    private final PushAttemptRepository attempts;
    private final PushRetryPolicy retryPolicy;
    private final MockTmsService target;

    public WaybillPushService(WaybillRepository waybills, PushAttemptRepository attempts,
                              PushRetryPolicy retryPolicy, MockTmsService target) {
        this.waybills = waybills;
        this.attempts = attempts;
        this.retryPolicy = retryPolicy;
        this.target = target;
    }

    @Transactional
    public Waybill pushNow(long waybillId) {
        Waybill waybill = waybills.findById(waybillId)
            .orElseThrow(() -> new IllegalArgumentException("运单不存在"));
        waybill.markPushing();
        waybills.save(waybill);
        int attemptNo = waybill.getRetryCount() + 1;
        String idempotencyKey = waybill.getId() + ":" + waybill.getPayloadVersion();
        try {
            target.receive(List.of(new MockTmsWaybillInput(String.valueOf(waybill.getSourceSystemId()),
                waybill.getSourceRecordNo(), waybill.getStatus())));
            waybill.markSuccess();
            attempts.save(new PushAttempt(waybill.getId(), attemptNo, idempotencyKey,
                PushAttemptStatus.SUCCESS, null, null));
        } catch (IllegalArgumentException exception) {
            waybill.markTerminalFailure();
            attempts.save(new PushAttempt(waybill.getId(), attemptNo, idempotencyKey,
                PushAttemptStatus.FAILED, message(exception), null));
        } catch (RuntimeException exception) {
            int failedCount = waybill.getRetryCount() + 1;
            var next = retryPolicy.nextRetryAt(failedCount, Instant.now());
            if (next.isPresent()) {
                waybill.registerRetry(next.get());
                attempts.save(new PushAttempt(waybill.getId(), attemptNo, idempotencyKey,
                    PushAttemptStatus.RETRY_WAIT, message(exception), next.get()));
            } else {
                waybill.markTerminalFailure();
                attempts.save(new PushAttempt(waybill.getId(), attemptNo, idempotencyKey,
                    PushAttemptStatus.FAILED, message(exception), null));
            }
        }
        return waybills.save(waybill);
    }

    public void processDue(Instant now) {
        waybills.findTop100ByPushStatusInAndNextPushAtLessThanEqualOrderByNextPushAtAsc(
            List.of(PushStatus.PENDING, PushStatus.RETRY_WAIT), now)
            .forEach(item -> pushNow(item.getId()));
    }

    private static String message(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }
}
