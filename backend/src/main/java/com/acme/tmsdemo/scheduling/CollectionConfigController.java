package com.acme.tmsdemo.scheduling;

import com.acme.tmsdemo.system.ExternalSystem;
import com.acme.tmsdemo.system.ExternalSystemService;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalTime;
import com.acme.tmsdemo.system.SetupStatusService;

@RestController
@RequestMapping("/api/external-systems/{systemId}/collection-config")
public class CollectionConfigController {
    private final ExternalSystemService systems;
    private final SetupStatusService setupStatus;

    public CollectionConfigController(ExternalSystemService systems, SetupStatusService setupStatus) {
        this.systems = systems;
        this.setupStatus = setupStatus;
    }

    @GetMapping
    CollectionConfigResponse get(@PathVariable long systemId) {
        return response(systems.get(systemId));
    }

    @PatchMapping
    CollectionConfigResponse update(@PathVariable long systemId, @RequestBody CollectionConfigRequest request) {
        ExternalSystem system = systems.get(systemId);
        if (request.enabled() && !setupStatus.hasSuccessfulTrial(systemId)) {
            throw new IllegalArgumentException("请先完成一次成功的首次归集并推送，再启用自动归集");
        }
        system.updateSchedule(request.toSchedule(), Instant.now());
        return response(systems.save(system));
    }

    private CollectionConfigResponse response(ExternalSystem system) {
        return new CollectionConfigResponse(system.isScheduleEnabled(), system.getScheduleFrequency(),
            system.getScheduleDailyTime(), system.getScheduleIntervalHours(), "Asia/Shanghai",
            system.getNextRunAt(), system.getLastRunAt(), system.getLastRunStatus());
    }

    record CollectionConfigRequest(boolean enabled, ScheduleFrequency frequency,
                                   LocalTime dailyTime, Integer intervalHours) {
        CollectionSchedule toSchedule() {
            return new CollectionSchedule(enabled, frequency,
                dailyTime == null && frequency == ScheduleFrequency.DAILY ? LocalTime.MIDNIGHT : dailyTime,
                intervalHours);
        }
    }

    record CollectionConfigResponse(boolean enabled, ScheduleFrequency frequency, LocalTime dailyTime,
                                    Integer intervalHours, String timezone, Instant nextRunAt,
                                    Instant lastRunAt, String lastRunStatus) {}
}
