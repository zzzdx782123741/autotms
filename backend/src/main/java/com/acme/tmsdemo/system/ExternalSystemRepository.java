package com.acme.tmsdemo.system;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface ExternalSystemRepository extends JpaRepository<ExternalSystem, Long> {
    boolean existsByTenantIdAndName(String tenantId, String name);
    List<ExternalSystem> findByScheduleEnabledTrueAndNextRunAtLessThanEqual(Instant now);
}
