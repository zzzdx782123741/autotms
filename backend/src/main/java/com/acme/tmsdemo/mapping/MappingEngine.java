package com.acme.tmsdemo.mapping;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class MappingEngine {
    public Map<String, Object> map(Map<String, ?> raw, List<MappingRule> rules) {
        var result = new LinkedHashMap<String, Object>();
        for (MappingRule rule : rules) {
            Object source = raw.get(rule.sourceField());
            Object value = transformValue(source, rule);
            if (value != null && !value.toString().isBlank()) result.put(rule.targetField(), value);
        }
        if (text(result.get("sourceRecordNo")) == null) {
            throw new MappingValidationException("来源记录号 sourceRecordNo 为必填字段");
        }
        return result;
    }

    public Object transformValue(Object source, MappingRule rule) {
        if (source == null) return null;
        String value = source.toString().trim();
        return switch (rule.transform()) {
            case DIRECT -> value;
            case REGEX_EXTRACT -> regex(value, rule);
            case ENUM_MAP -> rule.enumValues().getOrDefault(value, value);
            case DATETIME_PARSE -> OffsetDateTime.parse(value,
                rule.expression() == null ? DateTimeFormatter.ISO_OFFSET_DATE_TIME
                    : DateTimeFormatter.ofPattern(rule.expression()));
            case NUMBER_CLEAN -> decimal(value);
        };
    }

    private String regex(String value, MappingRule rule) {
        if (rule.expression() == null || rule.expression().isBlank()) {
            throw new MappingValidationException("正则提取规则缺少表达式");
        }
        var matcher = Pattern.compile(rule.expression()).matcher(value);
        int group = rule.groupIndex() == null ? 0 : rule.groupIndex();
        if (!matcher.find() || group > matcher.groupCount()) return null;
        return matcher.group(group).trim();
    }

    private BigDecimal decimal(String value) {
        String cleaned = value.replace(",", "").replaceAll("[^0-9.\\-]", "");
        return cleaned.isBlank() ? null : new BigDecimal(cleaned);
    }

    private String text(Object value) {
        if (value == null) return null;
        String text = value.toString().trim();
        return text.isBlank() ? null : text;
    }
}
