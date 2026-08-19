CREATE TABLE external_system (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    login_url VARCHAR(2048) NOT NULL,
    waybill_url VARCHAR(2048) NULL,
    browser_mode VARCHAR(24) NOT NULL,
    status VARCHAR(32) NOT NULL,
    restart_login_failures INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_external_system_tenant_name (tenant_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE waybill (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id VARCHAR(64) NOT NULL,
    source_system_id BIGINT NOT NULL,
    waybill_no VARCHAR(120) NOT NULL,
    status VARCHAR(80) NULL,
    carrier VARCHAR(120) NULL,
    weight DECIMAL(18,4) NULL,
    cod_amount DECIMAL(18,2) NULL,
    raw_payload LONGTEXT NOT NULL,
    push_status VARCHAR(16) NOT NULL,
    retry_count INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_waybill_source_no (source_system_id, waybill_no),
    KEY idx_waybill_push_status (push_status),
    KEY idx_waybill_updated_at (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
