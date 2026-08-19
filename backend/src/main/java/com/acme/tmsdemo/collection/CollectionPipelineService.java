package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.mapping.MappingEngine;
import com.acme.tmsdemo.mapping.MappingVersionService;
import com.acme.tmsdemo.system.ExternalSystemService;
import com.acme.tmsdemo.waybill.WaybillService;
import com.acme.tmsdemo.waybill.WaybillPushService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CollectionPipelineService {
    private final ExternalSystemService systems;
    private final BrowserCollectionRuntime runtime;
    private final MappingVersionService mappings;
    private final MappingEngine mappingEngine;
    private final ObjectMapper objectMapper;
    private final CollectionRunRepository runs;
    private final RawRecordRepository rawRecords;
    private final CollectionExceptionRepository exceptions;
    private final WaybillService waybills;
    private final WaybillPushService pushes;

    public CollectionPipelineService(ExternalSystemService systems, BrowserCollectionRuntime runtime,
                                     MappingVersionService mappings, MappingEngine mappingEngine,
                                     ObjectMapper objectMapper, CollectionRunRepository runs,
                                     RawRecordRepository rawRecords, CollectionExceptionRepository exceptions,
                                     WaybillService waybills, WaybillPushService pushes) {
        this.systems = systems;
        this.runtime = runtime;
        this.mappings = mappings;
        this.mappingEngine = mappingEngine;
        this.objectMapper = objectMapper;
        this.runs = runs;
        this.rawRecords = rawRecords;
        this.exceptions = exceptions;
        this.waybills = waybills;
        this.pushes = pushes;
    }

    public CollectionRun execute(long systemId, CollectionTrigger trigger) {
        if (runs.existsBySourceSystemIdAndStatus(systemId, CollectionRunStatus.RUNNING)) {
            throw new IllegalStateException("该外部系统已有归集任务正在执行，本次触发已跳过");
        }
        var system = systems.get(systemId);
        CollectionRun run = runs.save(new CollectionRun(systemId, trigger));
        try {
            var rows = runtime.collect(system);
            var mapping = mappings.active(systemId);
            int successCount = 0;
            int exceptionCount = 0;
            for (Map<String, Object> row : rows) {
                String rawJson = json(row);
                RawRecord rawRecord = rawRecords.save(
                    new RawRecord(run.getId(), systemId, system.getWaybillUrl(), rawJson));
                try {
                    Map<String, Object> canonical = mappingEngine.map(row, mapping.rules());
                    var waybill = waybills.upsertCanonical(systemId, run.getId(), system.getWaybillUrl(),
                        mapping.version(), canonical, rawJson);
                    pushes.pushNow(waybill.getId());
                    successCount++;
                } catch (RuntimeException exception) {
                    // 单条映射或校验错误不能拖垮整个批次；原始记录保持只读，供异常修复追溯。
                    exceptions.save(new CollectionException(systemId, rawRecord.getId(), rawJson,
                        safeMessage(exception)));
                    exceptionCount++;
                }
            }
            run.finish(rows.size(), successCount, exceptionCount);
            return runs.save(run);
        } catch (RuntimeException exception) {
            String message = safeMessage(exception);
            run.fail(message, message.contains("登录") || message.toLowerCase().contains("login"));
            runs.save(run);
            throw exception;
        }
    }

    private String json(Map<String, Object> row) {
        try {
            return objectMapper.writeValueAsString(row);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("原始记录无法序列化", exception);
        }
    }

    private static String safeMessage(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }
}
