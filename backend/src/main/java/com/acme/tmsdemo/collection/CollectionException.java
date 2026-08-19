package com.acme.tmsdemo.collection;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "collection_exception")
public class CollectionException {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "source_system_id", nullable = false)
    private Long sourceSystemId;
    @Column(name = "raw_record_id", nullable = false)
    private Long rawRecordId;
    @Lob @Column(name = "raw_payload", nullable = false, columnDefinition = "LONGTEXT")
    private String rawPayload;
    @Lob @Column(name = "draft_payload", nullable = false, columnDefinition = "LONGTEXT")
    private String draftPayload = "{}";
    @Column(name = "error_message", nullable = false, length = 2000)
    private String errorMessage;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private ExceptionStatus status = ExceptionStatus.OPEN;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected CollectionException() {}
    CollectionException(long systemId, long rawRecordId, String rawPayload, String errorMessage) {
        this.sourceSystemId = systemId;
        this.rawRecordId = rawRecordId;
        this.rawPayload = rawPayload;
        this.errorMessage = errorMessage;
    }
    public Long getId() { return id; }
    public Long getSourceSystemId() { return sourceSystemId; }
    public Long getRawRecordId() { return rawRecordId; }
    public String getRawPayload() { return rawPayload; }
    public String getDraftPayload() { return draftPayload; }
    public String getErrorMessage() { return errorMessage; }
    public ExceptionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void updateDraft(String draftPayload) { this.draftPayload = draftPayload; }
    public void resolve() { this.status = ExceptionStatus.RESOLVED; this.resolvedAt = Instant.now(); }
}
