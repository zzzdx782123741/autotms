package com.acme.tmsdemo.mapping;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.acme.tmsdemo.source.SourceSchemaService;

import java.util.List;

@Service
public class MappingVersionService {
    private final MappingVersionRepository repository;
    private final ObjectMapper objectMapper;
    private final SourceSchemaService schemas;
    private final StandardFieldCatalog catalog;

    public MappingVersionService(MappingVersionRepository repository, ObjectMapper objectMapper,
                                 SourceSchemaService schemas, StandardFieldCatalog catalog) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.schemas = schemas;
        this.catalog = catalog;
    }

    @Transactional
    public MappingSnapshot activate(long systemId, String sourceSchemaFingerprint, List<MappingRule> rules) {
        var schema = schemas.get(systemId);
        if (sourceSchemaFingerprint == null || !sourceSchemaFingerprint.equals(schema.fingerprint())) {
            throw new IllegalArgumentException("来源字段结构已变化，请重新检测字段并验证映射");
        }
        validate(rules, schemas.fieldNames(systemId));
        repository.findBySourceSystemIdAndActiveTrue(systemId).forEach(MappingVersion::deactivate);
        int version = repository.findFirstBySourceSystemIdOrderByVersionDesc(systemId)
            .map(previous -> previous.getVersion() + 1).orElse(1);
        try {
            MappingVersion saved = repository.save(new MappingVersion(systemId, version,
                objectMapper.writeValueAsString(rules), sourceSchemaFingerprint));
            return snapshot(saved);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("映射规则无法保存", exception);
        }
    }

    public MappingSnapshot active(long systemId) {
        return repository.findFirstBySourceSystemIdAndActiveTrueOrderByVersionDesc(systemId)
            .map(this::snapshot)
            .orElseGet(() -> new MappingSnapshot(0, false, null, DefaultMappings.forListPage()));
    }

    private MappingSnapshot snapshot(MappingVersion entity) {
        try {
            List<MappingRule> rules = objectMapper.readValue(entity.getRulesJson(), new TypeReference<>() {});
            return new MappingSnapshot(entity.getVersion(), entity.isActive(),
                entity.getSourceSchemaFingerprint(), rules);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("已保存的映射规则损坏", exception);
        }
    }

    private void validate(List<MappingRule> rules, java.util.Set<String> sourceFields) {
        if (rules == null || rules.isEmpty()) throw new IllegalArgumentException("至少配置一条映射规则");
        long identifiers = rules.stream().filter(rule -> "sourceRecordNo".equals(rule.targetField())).count();
        if (identifiers != 1) throw new IllegalArgumentException("必须且只能配置一个来源记录号映射");
        java.util.Set<String> targets = new java.util.HashSet<>();
        for (MappingRule rule : rules) {
            if (!sourceFields.contains(rule.sourceField())) {
                throw new IllegalArgumentException("来源字段不存在：" + rule.sourceField());
            }
            if (!targets.add(rule.targetField())) {
                throw new IllegalArgumentException("标准字段只能映射一次：" + rule.targetField());
            }
            var target = catalog.require(rule.targetField());
            if (!target.allowedTransforms().contains(rule.transform())) {
                throw new IllegalArgumentException("转换方式与标准字段类型不兼容：" + rule.targetField());
            }
            if ((rule.transform() == MappingTransform.REGEX_EXTRACT
                || rule.transform() == MappingTransform.DATETIME_PARSE)
                && (rule.expression() == null || rule.expression().isBlank())) {
                throw new IllegalArgumentException("转换规则缺少必要参数：" + rule.targetField());
            }
            if (rule.transform() == MappingTransform.ENUM_MAP && rule.enumValues().isEmpty()) {
                throw new IllegalArgumentException("枚举转换至少配置一组对应关系：" + rule.targetField());
            }
        }
    }

    public record MappingSnapshot(int version, boolean active, String sourceSchemaFingerprint,
                                  List<MappingRule> rules) {}
}
