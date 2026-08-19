package com.acme.tmsdemo.waybill;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "waybill", uniqueConstraints = {
    @UniqueConstraint(name = "uk_waybill_source_no", columnNames = {"source_system_id", "waybill_no"}),
    @UniqueConstraint(name = "uk_waybill_source_record_no", columnNames = {"source_system_id", "source_record_no"})
})
public class Waybill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 64)
    private String tenantId = "demo";
    @Column(name = "source_system_id", nullable = false)
    private Long sourceSystemId;
    @Column(name = "waybill_no", nullable = false, length = 120)
    private String waybillNo;
    @Column(name = "source_record_no", nullable = false, length = 120)
    private String sourceRecordNo;
    @Column(name = "external_order_no", length = 120)
    private String externalOrderNo;
    @Column(length = 80)
    private String status;
    @Column(length = 120)
    private String carrier;
    @Column(length = 160)
    private String origin;
    @Column(length = 160)
    private String destination;
    @Column(name = "route_text", length = 500)
    private String routeText;
    @Column(name = "transport_mode", length = 120)
    private String transportMode;
    @Column(name = "operation_mode", length = 120)
    private String operationMode;
    @Column(name = "planned_vehicle_arrival_at", length = 120)
    private String plannedVehicleArrivalAt;
    @Column(name = "approval_status", length = 120)
    private String approvalStatus;
    @Column(precision = 18, scale = 4)
    private BigDecimal weight;
    @Column(precision = 18, scale = 2)
    private BigDecimal codAmount;
    @Lob
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String rawPayload;
    @Column(name = "collection_run_id")
    private Long collectionRunId;
    @Column(name = "mapping_version", nullable = false)
    private int mappingVersion;
    @Column(name = "source_url", length = 2048)
    private String sourceUrl;
    @Column(name = "collected_at")
    private Instant collectedAt;
    @Column(name = "payload_version", nullable = false)
    private int payloadVersion = 1;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PushStatus pushStatus = PushStatus.PENDING;
    @Column(nullable = false)
    private int retryCount;
    @Column(name = "next_push_at")
    private Instant nextPushAt = Instant.now();
    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Waybill() {}

    public Waybill(Long sourceSystemId, StandardWaybill standard, String rawPayload) {
        this.sourceSystemId = sourceSystemId;
        this.sourceRecordNo = standard.waybillNo();
        updateFrom(standard, rawPayload);
    }

    public Waybill(Long sourceSystemId, Long collectionRunId, String sourceUrl, int mappingVersion,
                   java.util.Map<String, Object> canonical, String rawPayload) {
        this.sourceSystemId = sourceSystemId;
        this.sourceRecordNo = text(canonical.get("sourceRecordNo"));
        this.waybillNo = valueOr(text(canonical.get("waybillNo")), this.sourceRecordNo);
        updateCanonical(collectionRunId, sourceUrl, mappingVersion, canonical, rawPayload);
    }

    public void updateFrom(StandardWaybill standard, String rawPayload) {
        this.waybillNo = standard.waybillNo();
        this.sourceRecordNo = standard.waybillNo();
        this.status = standard.status();
        this.carrier = standard.carrier();
        this.weight = standard.weight();
        this.codAmount = standard.codAmount();
        this.rawPayload = rawPayload;
        this.updatedAt = Instant.now();
    }

    public void updateCanonical(Long collectionRunId, String sourceUrl, int mappingVersion,
                                java.util.Map<String, Object> canonical, String rawPayload) {
        this.collectionRunId = collectionRunId;
        this.sourceUrl = sourceUrl;
        this.mappingVersion = mappingVersion;
        this.sourceRecordNo = text(canonical.get("sourceRecordNo"));
        this.waybillNo = valueOr(text(canonical.get("waybillNo")), this.sourceRecordNo);
        this.externalOrderNo = text(canonical.get("externalOrderNo"));
        this.status = text(canonical.get("status"));
        this.carrier = text(canonical.get("carrier"));
        this.origin = text(canonical.get("origin"));
        this.destination = text(canonical.get("destination"));
        this.routeText = text(canonical.get("routeText"));
        this.transportMode = text(canonical.get("transportMode"));
        this.operationMode = text(canonical.get("operationMode"));
        this.plannedVehicleArrivalAt = text(canonical.get("plannedVehicleArrivalAt"));
        this.approvalStatus = text(canonical.get("approvalStatus"));
        this.rawPayload = rawPayload;
        this.collectedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public void applyManualCorrection(Long collectionRunId, String sourceUrl, int mappingVersion,
                                      java.util.Map<String, Object> canonical, String rawPayload) {
        updateCanonical(collectionRunId, sourceUrl, mappingVersion, canonical, rawPayload);
        this.payloadVersion++;
        this.retryCount = 0;
        this.pushStatus = PushStatus.PENDING;
        this.nextPushAt = Instant.now();
    }

    private static String text(Object value) { return value == null ? null : value.toString().trim(); }
    private static String valueOr(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }

    public Long getId() { return id; }
    public Long getSourceSystemId() { return sourceSystemId; }
    public String getWaybillNo() { return waybillNo; }
    public String getSourceRecordNo() { return sourceRecordNo; }
    public String getExternalOrderNo() { return externalOrderNo; }
    public String getStatus() { return status; }
    public String getCarrier() { return carrier; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public String getRouteText() { return routeText; }
    public String getTransportMode() { return transportMode; }
    public String getOperationMode() { return operationMode; }
    public String getPlannedVehicleArrivalAt() { return plannedVehicleArrivalAt; }
    public String getApprovalStatus() { return approvalStatus; }
    public BigDecimal getWeight() { return weight; }
    public BigDecimal getCodAmount() { return codAmount; }
    public String getRawPayload() { return rawPayload; }
    public Long getCollectionRunId() { return collectionRunId; }
    public int getMappingVersion() { return mappingVersion; }
    public String getSourceUrl() { return sourceUrl; }
    public Instant getCollectedAt() { return collectedAt; }
    public int getPayloadVersion() { return payloadVersion; }
    public PushStatus getPushStatus() { return pushStatus; }
    public int getRetryCount() { return retryCount; }
    public Instant getNextPushAt() { return nextPushAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void markPushing() { pushStatus = PushStatus.PUSHING; }
    public void markSuccess() { pushStatus = PushStatus.SUCCESS; nextPushAt = null; }
    public void markFailed() { pushStatus = PushStatus.FAILED; retryCount++; nextPushAt = null; }
    public int registerRetry(Instant nextRetryAt) {
        retryCount++;
        pushStatus = PushStatus.RETRY_WAIT;
        nextPushAt = nextRetryAt;
        return retryCount;
    }
    public void markTerminalFailure() { retryCount++; pushStatus = PushStatus.FAILED; nextPushAt = null; }
}
