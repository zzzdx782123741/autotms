package com.acme.tmsdemo.mapping;

import java.util.Map;

public record MappingRule(String sourceField, String targetField, MappingTransform transform,
                          String expression, Integer groupIndex, Map<String, String> enumValues) {
    public MappingRule {
        if (sourceField == null || sourceField.isBlank() || targetField == null || targetField.isBlank()) {
            throw new IllegalArgumentException("来源字段和标准字段不能为空");
        }
        transform = transform == null ? MappingTransform.DIRECT : transform;
        enumValues = enumValues == null ? Map.of() : Map.copyOf(enumValues);
    }

    public static MappingRule direct(String sourceField, String targetField) {
        return new MappingRule(sourceField, targetField, MappingTransform.DIRECT, null, null, Map.of());
    }

    public static MappingRule regex(String sourceField, String targetField, String expression, int groupIndex) {
        return new MappingRule(sourceField, targetField, MappingTransform.REGEX_EXTRACT,
            expression, groupIndex, Map.of());
    }

    public static MappingRule number(String sourceField, String targetField) {
        return new MappingRule(sourceField, targetField, MappingTransform.NUMBER_CLEAN,
            null, null, Map.of());
    }
}
