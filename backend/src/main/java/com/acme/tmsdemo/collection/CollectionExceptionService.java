package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.mapping.MappingVersionService;
import com.acme.tmsdemo.waybill.WaybillPushService;
import com.acme.tmsdemo.waybill.WaybillService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
public class CollectionExceptionService {
    private static final Set<String> EDITABLE_FIELDS = Set.of(
        "sourceRecordNo", "waybillNo", "externalOrderNo", "status", "origin", "destination",
        "routeText", "transportMode", "operationMode", "plannedVehicleArrivalAt", "carrier", "approvalStatus");

    private final CollectionExceptionRepository exceptions;
    private final RawRecordRepository rawRecords;
    private final MappingVersionService mappings;
    private final WaybillService waybills;
    private final WaybillPushService pushes;
    private final ObjectMapper objectMapper;

    public CollectionExceptionService(CollectionExceptionRepository exceptions, RawRecordRepository rawRecords,
                                      MappingVersionService mappings, WaybillService waybills,
                                      WaybillPushService pushes, ObjectMapper objectMapper) {
        this.exceptions = exceptions;
        this.rawRecords = rawRecords;
        this.mappings = mappings;
        this.waybills = waybills;
        this.pushes = pushes;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CollectionException updateDraft(long id, Map<String, Object> draft) {
        CollectionException entity = get(id);
        if (entity.getStatus() == ExceptionStatus.RESOLVED) {
            throw new IllegalStateException("已解决异常不能再次编辑");
        }
        LinkedHashMap<String, Object> safeDraft = new LinkedHashMap<>();
        draft.forEach((key, value) -> {
            if (EDITABLE_FIELDS.contains(key)) safeDraft.put(key, value);
        });
        try {
            entity.updateDraft(objectMapper.writeValueAsString(safeDraft));
            return exceptions.save(entity);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("标准字段草稿无法保存", exception);
        }
    }

    @Transactional
    public CollectionException resolve(long id) {
        CollectionException entity = get(id);
        if (entity.getStatus() == ExceptionStatus.RESOLVED) return entity;
        Map<String, Object> draft = draft(entity);
        String sourceRecordNo = text(draft.get("sourceRecordNo"));
        if (sourceRecordNo == null) throw new IllegalArgumentException("来源记录号 sourceRecordNo 为必填字段");
        RawRecord raw = rawRecords.findById(entity.getRawRecordId())
            .orElseThrow(() -> new IllegalStateException("异常对应的原始记录不存在"));
        int mappingVersion = mappings.active(entity.getSourceSystemId()).version();
        var waybill = waybills.upsertCorrectedCanonical(entity.getSourceSystemId(), raw.getCollectionRunId(),
            raw.getSourceUrl(), mappingVersion, draft, raw.getRawPayload());
        pushes.pushNow(waybill.getId());
        entity.resolve();
        return exceptions.save(entity);
    }

    private CollectionException get(long id) {
        return exceptions.findById(id).orElseThrow(() -> new IllegalArgumentException("异常记录不存在"));
    }

    private Map<String, Object> draft(CollectionException entity) {
        try {
            return objectMapper.readValue(entity.getDraftPayload(), new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("标准字段草稿已损坏", exception);
        }
    }

    private static String text(Object value) {
        if (value == null) return null;
        String text = value.toString().trim();
        return text.isBlank() ? null : text;
    }
}
