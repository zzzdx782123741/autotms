package com.acme.tmsdemo.system;

import com.acme.tmsdemo.browser.BrowserStatus;
import com.acme.tmsdemo.collection.CollectionRun;
import com.acme.tmsdemo.collection.CollectionRunRepository;
import com.acme.tmsdemo.collection.CollectionRunStatus;
import com.acme.tmsdemo.collection.CollectionTrigger;
import com.acme.tmsdemo.mapping.MappingVersionService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SetupStatusService {
    private final ExternalSystemService systems;
    private final MappingVersionService mappings;
    private final CollectionRunRepository runs;

    public SetupStatusService(ExternalSystemService systems, MappingVersionService mappings,
                              CollectionRunRepository runs) {
        this.systems = systems;
        this.mappings = mappings;
        this.runs = runs;
    }

    public SetupStatus get(long systemId) {
        ExternalSystem system = systems.get(systemId);
        boolean loggedIn = isLoggedIn(system.getStatus());
        boolean pageConfirmed = system.getWaybillUrl() != null && !system.getWaybillUrl().isBlank();
        boolean schemaDetected = system.getSourceSchemaFingerprint() != null;
        var mapping = mappings.active(systemId);
        boolean mappingReady = mapping.active() && schemaDetected
            && system.getSourceSchemaFingerprint().equals(mapping.sourceSchemaFingerprint());
        boolean trialSucceeded = hasSuccessfulTrial(systemId);

        boolean[] complete = {loggedIn, pageConfirmed, schemaDetected, mappingReady, trialSucceeded};
        String[] codes = {"LOGIN", "SOURCE_PAGE", "SOURCE_SCHEMA", "MAPPING", "TRIAL_RUN"};
        String[] names = {"登录外部系统", "确认运单列表页", "检测来源字段", "配置并验证映射", "首次归集并推送"};
        List<SetupStep> steps = new ArrayList<>();
        boolean blocked = false;
        for (int index = 0; index < codes.length; index++) {
            StepStatus status;
            String message = null;
            if (complete[index]) {
                status = StepStatus.COMPLETE;
            } else if (blocked) {
                status = StepStatus.LOCKED;
            } else if (index == 0 && (system.getStatus() == BrowserStatus.REAUTH_REQUIRED
                || system.getStatus() == BrowserStatus.FAILED)) {
                status = StepStatus.ERROR;
                message = "登录状态失效，请重新登录";
                blocked = true;
            } else if (index == 3 && schemaDetected && mapping.active()
                && !system.getSourceSchemaFingerprint().equals(mapping.sourceSchemaFingerprint())) {
                status = StepStatus.ERROR;
                message = "来源字段结构已变化，请重新验证映射";
                blocked = true;
            } else {
                status = StepStatus.CURRENT;
                blocked = true;
            }
            steps.add(new SetupStep(codes[index], names[index], status, message));
        }
        return new SetupStatus(trialSucceeded, trialSucceeded, system.isScheduleEnabled(),
            system.getSourceSchemaFingerprint(), mapping.version(), steps);
    }

    public boolean hasSuccessfulTrial(long systemId) {
        return runs.findBySourceSystemIdOrderByStartedAtDesc(systemId).stream().anyMatch(this::isSuccessfulManualRun);
    }

    private boolean isSuccessfulManualRun(CollectionRun run) {
        return run.getTriggerType() == CollectionTrigger.MANUAL
            && (run.getStatus() == CollectionRunStatus.SUCCESS
                || run.getStatus() == CollectionRunStatus.PARTIAL_SUCCESS && run.getSuccessCount() > 0);
    }

    private boolean isLoggedIn(BrowserStatus status) {
        return status == BrowserStatus.KEEP_ALIVE || status == BrowserStatus.HIBERNATED
            || status == BrowserStatus.COLLECTING || status == BrowserStatus.ALWAYS_ON;
    }

    public enum StepStatus { COMPLETE, CURRENT, LOCKED, ERROR }
    public record SetupStep(String code, String name, StepStatus status, String message) {}
    public record SetupStatus(boolean completed, boolean successfulTrial, boolean scheduleEnabled,
                              String sourceSchemaFingerprint, int mappingVersion, List<SetupStep> steps) {}
}
