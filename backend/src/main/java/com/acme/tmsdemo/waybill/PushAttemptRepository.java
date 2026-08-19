package com.acme.tmsdemo.waybill;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PushAttemptRepository extends JpaRepository<PushAttempt, Long> {
    List<PushAttempt> findByWaybillIdOrderByAttemptNoAsc(long waybillId);
}
