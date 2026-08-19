package com.acme.tmsdemo.scheduling;

import com.acme.tmsdemo.collection.CollectionPipelineService;
import com.acme.tmsdemo.collection.CollectionRun;
import com.acme.tmsdemo.collection.CollectionRunStatus;
import com.acme.tmsdemo.system.ExternalSystem;
import com.acme.tmsdemo.system.ExternalSystemRepository;
import com.acme.tmsdemo.waybill.WaybillPushService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.Mockito.*;

class AutomationSchedulerTest {
    @Test
    void 每分钟领取到期外部系统并记录执行结果() {
        var systems = mock(ExternalSystemRepository.class);
        var pipeline = mock(CollectionPipelineService.class);
        var pushes = mock(WaybillPushService.class);
        var system = mock(ExternalSystem.class);
        var run = mock(CollectionRun.class);
        Instant now = Instant.parse("2026-08-18T00:00:00Z");
        when(systems.findByScheduleEnabledTrueAndNextRunAtLessThanEqual(now)).thenReturn(List.of(system));
        when(system.getId()).thenReturn(7L);
        when(pipeline.execute(eq(7L), any())).thenReturn(run);
        when(run.getStatus()).thenReturn(CollectionRunStatus.SUCCESS);

        new AutomationScheduler(systems, pipeline, pushes, Clock.fixed(now, ZoneOffset.UTC)).collectDueSystems();

        verify(pipeline).execute(eq(7L), any());
        verify(system).recordCollectionResult(now, "SUCCESS");
        verify(systems).save(system);
    }
}
