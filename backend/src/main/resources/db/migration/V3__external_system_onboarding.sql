ALTER TABLE external_system
    ADD COLUMN source_schema_json LONGTEXT NULL,
    ADD COLUMN source_schema_fingerprint VARCHAR(64) NULL,
    ADD COLUMN source_schema_url VARCHAR(2048) NULL,
    ADD COLUMN source_schema_detected_at TIMESTAMP(6) NULL;

ALTER TABLE mapping_version
    ADD COLUMN source_schema_fingerprint VARCHAR(64) NULL;

ALTER TABLE external_system
    ALTER COLUMN schedule_enabled SET DEFAULT FALSE;

-- 只有已经完成活动映射且存在人工成功记录的旧连接保留原调度开关。
UPDATE external_system AS es
SET schedule_enabled = FALSE,
    next_run_at = NULL
WHERE NOT EXISTS (
    SELECT 1 FROM mapping_version AS mv
    WHERE mv.source_system_id = es.id AND mv.active = TRUE
)
OR NOT EXISTS (
    SELECT 1 FROM collection_run AS cr
    WHERE cr.source_system_id = es.id
      AND cr.trigger_type = 'MANUAL'
      AND (cr.status = 'SUCCESS' OR (cr.status = 'PARTIAL_SUCCESS' AND cr.success_count > 0))
);
