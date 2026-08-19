ALTER TABLE external_system
    ADD COLUMN schedule_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN schedule_frequency VARCHAR(16) NOT NULL DEFAULT 'DAILY',
    ADD COLUMN schedule_daily_time TIME NULL DEFAULT '00:00:00',
    ADD COLUMN schedule_interval_hours INT NULL,
    ADD COLUMN next_run_at TIMESTAMP(6) NULL,
    ADD COLUMN last_run_at TIMESTAMP(6) NULL,
    ADD COLUMN last_run_status VARCHAR(32) NULL;

-- 迁移时以“下一分钟可领取”初始化，避免老连接器永远没有首次调度时间。
UPDATE external_system SET next_run_at = DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 1 MINUTE)
WHERE next_run_at IS NULL;

ALTER TABLE waybill
    ADD COLUMN source_record_no VARCHAR(120) NULL,
    ADD COLUMN external_order_no VARCHAR(120) NULL,
    ADD COLUMN origin VARCHAR(160) NULL,
    ADD COLUMN destination VARCHAR(160) NULL,
    ADD COLUMN route_text VARCHAR(500) NULL,
    ADD COLUMN transport_mode VARCHAR(120) NULL,
    ADD COLUMN operation_mode VARCHAR(120) NULL,
    ADD COLUMN planned_vehicle_arrival_at VARCHAR(120) NULL,
    ADD COLUMN approval_status VARCHAR(120) NULL,
    ADD COLUMN collection_run_id BIGINT NULL,
    ADD COLUMN mapping_version INT NOT NULL DEFAULT 0,
    ADD COLUMN source_url VARCHAR(2048) NULL,
    ADD COLUMN collected_at TIMESTAMP(6) NULL,
    ADD COLUMN payload_version INT NOT NULL DEFAULT 1,
    ADD COLUMN next_push_at TIMESTAMP(6) NULL;

UPDATE waybill
SET source_record_no = waybill_no,
    collected_at = updated_at,
    next_push_at = CASE WHEN push_status IN ('PENDING', 'FAILED') THEN CURRENT_TIMESTAMP(6) ELSE NULL END;

ALTER TABLE waybill
    MODIFY COLUMN source_record_no VARCHAR(120) NOT NULL,
    ADD UNIQUE KEY uk_waybill_source_record_no (source_system_id, source_record_no),
    ADD KEY idx_waybill_next_push (push_status, next_push_at);

CREATE TABLE mapping_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source_system_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    rules_json LONGTEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_mapping_system_version (source_system_id, version_no),
    KEY idx_mapping_active (source_system_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE collection_run (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source_system_id BIGINT NOT NULL,
    trigger_type VARCHAR(24) NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMP(6) NOT NULL,
    finished_at TIMESTAMP(6) NULL,
    collected_count INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    exception_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(2000) NULL,
    PRIMARY KEY (id),
    KEY idx_collection_run_system_time (source_system_id, started_at),
    KEY idx_collection_run_status (source_system_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE raw_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    collection_run_id BIGINT NOT NULL,
    source_system_id BIGINT NOT NULL,
    source_url VARCHAR(2048) NOT NULL,
    raw_payload LONGTEXT NOT NULL,
    collected_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_raw_record_run (collection_run_id),
    KEY idx_raw_record_system_time (source_system_id, collected_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE collection_exception (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source_system_id BIGINT NOT NULL,
    raw_record_id BIGINT NOT NULL,
    raw_payload LONGTEXT NOT NULL,
    draft_payload LONGTEXT NOT NULL,
    error_message VARCHAR(2000) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    resolved_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    KEY idx_exception_status (status, created_at),
    KEY idx_exception_raw_record (raw_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE push_attempt (
    id BIGINT NOT NULL AUTO_INCREMENT,
    waybill_id BIGINT NOT NULL,
    attempt_no INT NOT NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message VARCHAR(2000) NULL,
    attempted_at TIMESTAMP(6) NOT NULL,
    next_retry_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    KEY idx_push_attempt_waybill (waybill_id, attempt_no),
    KEY idx_push_attempt_retry (status, next_retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
