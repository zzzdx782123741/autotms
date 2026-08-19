package com.acme.tmsdemo.waybill;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class WaybillService {
    private final WaybillRepository repository;
    private final ObjectMapper objectMapper;
    private final WaybillMapper mapper = new WaybillMapper();

    public WaybillService(WaybillRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Waybill upsert(long systemId, Map<String, Object> raw, Map<String, String> mapping) {
        StandardWaybill standard = mapper.map(raw, mapping);
        String json;
        try { json = objectMapper.writeValueAsString(raw); }
        catch (JsonProcessingException exception) { throw new IllegalArgumentException("原始运单无法序列化", exception); }
        Waybill entity = repository.findBySourceSystemIdAndWaybillNo(systemId, standard.waybillNo())
            .orElseGet(() -> new Waybill(systemId, standard, json));
        entity.updateFrom(standard, json);
        return repository.save(entity);
    }

    public List<Waybill> list() { return repository.findAll(); }

    @Transactional
    public Waybill upsertCanonical(long systemId, long runId, String sourceUrl, int mappingVersion,
                                   Map<String, Object> canonical, String rawJson) {
        String sourceRecordNo = canonical.get("sourceRecordNo").toString().trim();
        Waybill entity = repository.findBySourceSystemIdAndSourceRecordNo(systemId, sourceRecordNo)
            .orElseGet(() -> new Waybill(systemId, runId, sourceUrl, mappingVersion, canonical, rawJson));
        entity.updateCanonical(runId, sourceUrl, mappingVersion, canonical, rawJson);
        return repository.save(entity);
    }

    @Transactional
    public Waybill upsertCorrectedCanonical(long systemId, long runId, String sourceUrl, int mappingVersion,
                                            Map<String, Object> canonical, String rawJson) {
        String sourceRecordNo = canonical.get("sourceRecordNo").toString().trim();
        var existing = repository.findBySourceSystemIdAndSourceRecordNo(systemId, sourceRecordNo);
        if (existing.isEmpty()) {
            return repository.save(new Waybill(systemId, runId, sourceUrl, mappingVersion, canonical, rawJson));
        }
        Waybill entity = existing.get();
        entity.applyManualCorrection(runId, sourceUrl, mappingVersion, canonical, rawJson);
        return repository.save(entity);
    }
}
