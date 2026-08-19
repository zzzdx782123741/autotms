package com.acme.tmsdemo.collection;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "collection_run")
public class CollectionRun {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "source_system_id", nullable = false)
    private Long sourceSystemId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
    private CollectionTrigger triggerType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private CollectionRunStatus status = CollectionRunStatus.RUNNING;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();
    @Column(name = "finished_at")
    private Instant finishedAt;
    @Column(name = "collected_count", nullable = false)
    private int collectedCount;
    @Column(name = "success_count", nullable = false)
    private int successCount;
    @Column(name = "exception_count", nullable = false)
    private int exceptionCount;
    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    protected CollectionRun() {}
    CollectionRun(long sourceSystemId, CollectionTrigger triggerType) {
        this.sourceSystemId = sourceSystemId;
        this.triggerType = triggerType;
    }

    void finish(int collected, int success, int exceptions) {
        this.collectedCount = collected;
        this.successCount = success;
        this.exceptionCount = exceptions;
        this.status = exceptions == 0 ? CollectionRunStatus.SUCCESS
            : success == 0 ? CollectionRunStatus.FAILED : CollectionRunStatus.PARTIAL_SUCCESS;
        this.finishedAt = Instant.now();
    }

    void fail(String message, boolean reauth) {
        this.status = reauth ? CollectionRunStatus.REAUTH_REQUIRED : CollectionRunStatus.FAILED;
        this.errorMessage = message;
        this.finishedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getSourceSystemId() { return sourceSystemId; }
    public CollectionTrigger getTriggerType() { return triggerType; }
    public CollectionRunStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public int getCollectedCount() { return collectedCount; }
    public int getSuccessCount() { return successCount; }
    public int getExceptionCount() { return exceptionCount; }
    public String getErrorMessage() { return errorMessage; }
}
