package com.acme.tmsdemo.mapping;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MappingVersionRepository extends JpaRepository<MappingVersion, Long> {
    Optional<MappingVersion> findFirstBySourceSystemIdAndActiveTrueOrderByVersionDesc(long sourceSystemId);
    Optional<MappingVersion> findFirstBySourceSystemIdOrderByVersionDesc(long sourceSystemId);
    List<MappingVersion> findBySourceSystemIdAndActiveTrue(long sourceSystemId);
}
