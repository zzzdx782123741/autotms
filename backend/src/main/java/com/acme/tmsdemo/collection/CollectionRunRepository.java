package com.acme.tmsdemo.collection;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CollectionRunRepository extends JpaRepository<CollectionRun, Long> {
    boolean existsBySourceSystemIdAndStatus(long sourceSystemId, CollectionRunStatus status);
    List<CollectionRun> findAllByOrderByStartedAtDesc();
    List<CollectionRun> findBySourceSystemIdOrderByStartedAtDesc(long sourceSystemId);
}
