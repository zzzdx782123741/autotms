package com.acme.tmsdemo.source;

import com.acme.tmsdemo.collection.BrowserCollectionRuntime;
import com.acme.tmsdemo.mapping.DefaultMappings;
import com.acme.tmsdemo.mapping.MappingRule;
import com.acme.tmsdemo.system.ExternalSystem;
import com.acme.tmsdemo.system.ExternalSystemService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SourceSchemaService {
    private final ExternalSystemService systems;
    private final BrowserCollectionRuntime runtime;
    private final ObjectMapper objectMapper;

    public SourceSchemaService(ExternalSystemService systems, BrowserCollectionRuntime runtime,
                               ObjectMapper objectMapper) {
        this.systems = systems;
        this.runtime = runtime;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public DetectionResponse detect(long systemId) {
        ExternalSystem system = systems.get(systemId);
        BrowserCollectionRuntime.ProbeResult probe = runtime.probe(system);
        Set<String> derived = Set.copyOf(probe.derivedFields());
        List<SourceField> fields = probe.columns().stream()
            .map(name -> new SourceField(name, inferType(name, probe.sampleRows()), derived.contains(name)))
            .toList();
        String fingerprint = fingerprint(fields);
        Instant detectedAt = Instant.now();
        String json = write(fields);
        system.updateSourceSchema(json, fingerprint, system.getWaybillUrl(), detectedAt);
        systems.save(system);
        SourceSchemaSnapshot snapshot = new SourceSchemaSnapshot(fingerprint, system.getWaybillUrl(), detectedAt, fields);
        return new DetectionResponse(snapshot, probe.sampleRows(), recommend(fields));
    }

    public SourceSchemaSnapshot get(long systemId) {
        ExternalSystem system = systems.get(systemId);
        if (system.getSourceSchemaFingerprint() == null || system.getSourceSchemaJson() == null) {
            throw new java.util.NoSuchElementException("尚未检测来源字段");
        }
        try {
            List<SourceField> fields = objectMapper.readValue(system.getSourceSchemaJson(), new TypeReference<>() {});
            return new SourceSchemaSnapshot(system.getSourceSchemaFingerprint(), system.getSourceSchemaUrl(),
                system.getSourceSchemaDetectedAt(), fields);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("来源字段快照损坏", exception);
        }
    }

    public Set<String> fieldNames(long systemId) {
        return get(systemId).fields().stream().map(SourceField::name).collect(java.util.stream.Collectors.toSet());
    }

    private List<MappingRule> recommend(List<SourceField> fields) {
        Set<String> names = fields.stream().map(SourceField::name).collect(java.util.stream.Collectors.toSet());
        Set<String> selectedTargets = new java.util.HashSet<>();
        // 别名可能同时出现在一个列表中；按预设优先级每个标准字段只推荐一次，避免生成无法激活的重复目标。
        return DefaultMappings.forListPage().stream()
            .filter(rule -> names.contains(rule.sourceField()))
            .filter(rule -> selectedTargets.add(rule.targetField()))
            .toList();
    }

    private static String inferType(String name, List<Map<String, Object>> rows) {
        Object sample = rows.stream().map(row -> row.get(name)).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if (sample instanceof Number) return "NUMBER";
        if (name.contains("时间") || name.contains("日期")) return "DATETIME";
        return "STRING";
    }

    private String fingerprint(List<SourceField> fields) {
        List<SourceField> ordered = new ArrayList<>(fields);
        ordered.sort(Comparator.comparing(SourceField::name));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(objectMapper.writeValueAsString(ordered).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | JsonProcessingException exception) {
            throw new IllegalStateException("无法生成来源结构指纹", exception);
        }
    }

    private String write(List<SourceField> fields) {
        try {
            return objectMapper.writeValueAsString(fields);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("来源字段结构无法保存", exception);
        }
    }

    public record SourceField(String name, String type, boolean derived) {}
    public record SourceSchemaSnapshot(String fingerprint, String sourceUrl, Instant detectedAt,
                                       List<SourceField> fields) {}
    public record DetectionResponse(SourceSchemaSnapshot snapshot, List<Map<String, Object>> sampleRows,
                                    List<MappingRule> recommendedRules) {}
}
