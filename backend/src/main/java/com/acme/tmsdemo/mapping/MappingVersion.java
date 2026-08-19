package com.acme.tmsdemo.mapping;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "mapping_version", uniqueConstraints =
    @UniqueConstraint(name = "uk_mapping_system_version", columnNames = {"source_system_id", "version_no"}))
public class MappingVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "source_system_id", nullable = false)
    private Long sourceSystemId;
    @Column(name = "version_no", nullable = false)
    private int version;
    @Lob @Column(name = "rules_json", nullable = false, columnDefinition = "LONGTEXT")
    private String rulesJson;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "source_schema_fingerprint", length = 64)
    private String sourceSchemaFingerprint;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected MappingVersion() {}

    MappingVersion(long sourceSystemId, int version, String rulesJson, String sourceSchemaFingerprint) {
        this.sourceSystemId = sourceSystemId;
        this.version = version;
        this.rulesJson = rulesJson;
        this.sourceSchemaFingerprint = sourceSchemaFingerprint;
        this.active = true;
    }

    public Long getId() { return id; }
    public Long getSourceSystemId() { return sourceSystemId; }
    public int getVersion() { return version; }
    public String getRulesJson() { return rulesJson; }
    public boolean isActive() { return active; }
    public String getSourceSchemaFingerprint() { return sourceSchemaFingerprint; }
    public Instant getCreatedAt() { return createdAt; }
    public void deactivate() { active = false; }
}
