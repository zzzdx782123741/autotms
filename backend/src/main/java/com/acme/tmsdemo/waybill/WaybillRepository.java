package com.acme.tmsdemo.waybill;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface WaybillRepository extends JpaRepository<Waybill, Long> {
    Optional<Waybill> findBySourceSystemIdAndWaybillNo(Long sourceSystemId, String waybillNo);
    Optional<Waybill> findBySourceSystemIdAndSourceRecordNo(Long sourceSystemId, String sourceRecordNo);
    List<Waybill> findByPushStatusIn(List<PushStatus> statuses);
    List<Waybill> findTop100ByPushStatusInAndNextPushAtLessThanEqualOrderByNextPushAtAsc(
        List<PushStatus> statuses, Instant now);
}
