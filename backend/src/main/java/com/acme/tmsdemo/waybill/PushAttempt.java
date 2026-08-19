package com.acme.tmsdemo.waybill;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "push_attempt")
public class PushAttempt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "waybill_id", nullable = false)
    private Long waybillId;
    @Column(name = "attempt_no", nullable = false)
    private int attemptNo;
    @Column(name = "idempotency_key", nullable = false, length = 160)
    private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private PushAttemptStatus status;
    @Column(name = "error_message", length = 2000)
    private String errorMessage;
    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt = Instant.now();
    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    protected PushAttempt() {}

    public PushAttempt(long waybillId, int attemptNo, String idempotencyKey,
                       PushAttemptStatus status, String errorMessage, Instant nextRetryAt) {
        this.waybillId = waybillId;
        this.attemptNo = attemptNo;
        this.idempotencyKey = idempotencyKey;
        this.status = status;
        this.errorMessage = errorMessage;
        this.nextRetryAt = nextRetryAt;
    }

    public Long getId() { return id; }
    public Long getWaybillId() { return waybillId; }
    public int getAttemptNo() { return attemptNo; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public PushAttemptStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getAttemptedAt() { return attemptedAt; }
    public Instant getNextRetryAt() { return nextRetryAt; }
}
