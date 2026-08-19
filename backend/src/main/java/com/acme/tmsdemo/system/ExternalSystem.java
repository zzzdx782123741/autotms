package com.acme.tmsdemo.system;

import com.acme.tmsdemo.browser.BrowserMode;
import com.acme.tmsdemo.browser.BrowserStatus;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;
import java.time.LocalTime;
import com.acme.tmsdemo.scheduling.CollectionSchedule;
import com.acme.tmsdemo.scheduling.ScheduleFrequency;

@Entity
@Table(name = "external_system")
public class ExternalSystem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 64)
    private String tenantId = "demo";
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 2048)
    private String loginUrl;
    @Column(length = 2048)
    private String waybillUrl;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private BrowserMode browserMode = BrowserMode.ON_DEMAND;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BrowserStatus status = BrowserStatus.LOGGED_OUT;
    @Column(nullable = false)
    private int restartLoginFailures;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "schedule_enabled", nullable = false)
    private boolean scheduleEnabled = false;
    @Enumerated(EnumType.STRING)
    @Column(name = "schedule_frequency", nullable = false, length = 16)
    private ScheduleFrequency scheduleFrequency = ScheduleFrequency.DAILY;
    @Column(name = "schedule_daily_time")
    private LocalTime scheduleDailyTime = LocalTime.MIDNIGHT;
    @Column(name = "schedule_interval_hours")
    private Integer scheduleIntervalHours;
    @Column(name = "next_run_at")
    private Instant nextRunAt;
    @Column(name = "last_run_at")
    private Instant lastRunAt;
    @Column(name = "last_run_status", length = 32)
    private String lastRunStatus;
    @Lob
    @Column(name = "source_schema_json", columnDefinition = "LONGTEXT")
    private String sourceSchemaJson;
    @Column(name = "source_schema_fingerprint", length = 64)
    private String sourceSchemaFingerprint;
    @Column(name = "source_schema_url", length = 2048)
    private String sourceSchemaUrl;
    @Column(name = "source_schema_detected_at")
    private Instant sourceSchemaDetectedAt;

    protected ExternalSystem() {}

    public ExternalSystem(String name, String loginUrl, String waybillUrl, BrowserMode browserMode) {
        this.name = name;
        this.loginUrl = loginUrl;
        this.waybillUrl = waybillUrl;
        this.browserMode = browserMode == null ? BrowserMode.ON_DEMAND : browserMode;
    }

    public Long getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getLoginUrl() { return loginUrl; }
    public String getWaybillUrl() { return waybillUrl; }
    public BrowserMode getBrowserMode() { return browserMode; }
    public BrowserStatus getStatus() { return status; }
    public int getRestartLoginFailures() { return restartLoginFailures; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isScheduleEnabled() { return scheduleEnabled; }
    public ScheduleFrequency getScheduleFrequency() { return scheduleFrequency; }
    public LocalTime getScheduleDailyTime() { return scheduleDailyTime; }
    public Integer getScheduleIntervalHours() { return scheduleIntervalHours; }
    public Instant getNextRunAt() { return nextRunAt; }
    public Instant getLastRunAt() { return lastRunAt; }
    public String getLastRunStatus() { return lastRunStatus; }
    @JsonIgnore public String getSourceSchemaJson() { return sourceSchemaJson; }
    public String getSourceSchemaFingerprint() { return sourceSchemaFingerprint; }
    public String getSourceSchemaUrl() { return sourceSchemaUrl; }
    public Instant getSourceSchemaDetectedAt() { return sourceSchemaDetectedAt; }
    public boolean isAlwaysOnSuggested() { return restartLoginFailures >= 3; }
    public void setStatus(BrowserStatus status) { this.status = status; }
    public void setBrowserMode(BrowserMode browserMode) { this.browserMode = browserMode; }
    public void setWaybillUrl(String waybillUrl) { this.waybillUrl = waybillUrl; }

    public void updateSourceSchema(String json, String fingerprint, String sourceUrl, Instant detectedAt) {
        this.sourceSchemaJson = json;
        this.sourceSchemaFingerprint = fingerprint;
        this.sourceSchemaUrl = sourceUrl;
        this.sourceSchemaDetectedAt = detectedAt;
    }

    public void updateSchedule(CollectionSchedule schedule, Instant now) {
        this.scheduleEnabled = schedule.enabled();
        this.scheduleFrequency = schedule.frequency();
        this.scheduleDailyTime = schedule.dailyTime();
        this.scheduleIntervalHours = schedule.intervalHours();
        this.nextRunAt = schedule.enabled() ? schedule.nextAfter(now) : null;
    }

    public CollectionSchedule collectionSchedule() {
        return new CollectionSchedule(scheduleEnabled, scheduleFrequency,
            scheduleDailyTime, scheduleIntervalHours);
    }

    public void recordCollectionResult(Instant now, String status) {
        this.lastRunAt = now;
        this.lastRunStatus = status;
        this.nextRunAt = scheduleEnabled ? collectionSchedule().nextAfter(now) : null;
    }
}
