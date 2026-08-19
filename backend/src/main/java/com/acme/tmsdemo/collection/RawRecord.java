package com.acme.tmsdemo.collection;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "raw_record")
public class RawRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "collection_run_id", nullable = false)
    private Long collectionRunId;
    @Column(name = "source_system_id", nullable = false)
    private Long sourceSystemId;
    @Column(name = "source_url", nullable = false, length = 2048)
    private String sourceUrl;
    @Lob @Column(name = "raw_payload", nullable = false, columnDefinition = "LONGTEXT")
    private String rawPayload;
    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt = Instant.now();

    protected RawRecord() {}
    RawRecord(long runId, long systemId, String sourceUrl, String rawPayload) {
        this.collectionRunId = runId;
        this.sourceSystemId = systemId;
        this.sourceUrl = sourceUrl;
        this.rawPayload = rawPayload;
    }
    public Long getId() { return id; }
    public Long getCollectionRunId() { return collectionRunId; }
    public Long getSourceSystemId() { return sourceSystemId; }
    public String getSourceUrl() { return sourceUrl; }
    public String getRawPayload() { return rawPayload; }
    public Instant getCollectedAt() { return collectedAt; }
}
