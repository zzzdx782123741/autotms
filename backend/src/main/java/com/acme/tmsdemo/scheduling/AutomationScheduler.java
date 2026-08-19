package com.acme.tmsdemo.scheduling;

import com.acme.tmsdemo.collection.CollectionPipelineService;
import com.acme.tmsdemo.collection.CollectionTrigger;
import com.acme.tmsdemo.system.ExternalSystemRepository;
import com.acme.tmsdemo.waybill.WaybillPushService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.Instant;

@Component
public class AutomationScheduler {
    private final ExternalSystemRepository systems;
    private final CollectionPipelineService pipeline;
    private final WaybillPushService pushes;
    private final Clock clock;

    @Autowired
    public AutomationScheduler(ExternalSystemRepository systems, CollectionPipelineService pipeline,
                               WaybillPushService pushes) {
        this(systems, pipeline, pushes, Clock.systemUTC());
    }

    AutomationScheduler(ExternalSystemRepository systems, CollectionPipelineService pipeline,
                        WaybillPushService pushes, Clock clock) {
        this.systems = systems;
        this.pipeline = pipeline;
        this.pushes = pushes;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void collectDueSystems() {
        Instant now = clock.instant();
        systems.findByScheduleEnabledTrueAndNextRunAtLessThanEqual(now).forEach(system -> {
            String status;
            try {
                status = pipeline.execute(system.getId(), CollectionTrigger.SCHEDULED).getStatus().name();
            } catch (RuntimeException exception) {
                // 批次失败详情已经由归集管道持久化；调度配置只保留最近结果并推进下一次执行。
                status = "FAILED";
            }
            system.recordCollectionResult(now, status);
            systems.save(system);
        });
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void retryDuePushes() {
        pushes.processDue(clock.instant());
    }
}
