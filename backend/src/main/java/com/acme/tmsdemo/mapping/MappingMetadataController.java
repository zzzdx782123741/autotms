package com.acme.tmsdemo.mapping;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
public class MappingMetadataController {
    private final StandardFieldCatalog catalog;

    public MappingMetadataController(StandardFieldCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/mapping-metadata")
    MetadataResponse get() {
        List<TransformOption> transforms = Arrays.stream(MappingTransform.values())
            .map(value -> new TransformOption(value.name(), displayName(value), parameterHint(value)))
            .toList();
        return new MetadataResponse(catalog.fields(), transforms);
    }

    private static String displayName(MappingTransform transform) {
        return switch (transform) {
            case DIRECT -> "直接映射";
            case REGEX_EXTRACT -> "正则提取";
            case ENUM_MAP -> "枚举转换";
            case DATETIME_PARSE -> "日期解析";
            case NUMBER_CLEAN -> "数值清洗";
        };
    }

    private static String parameterHint(MappingTransform transform) {
        return switch (transform) {
            case REGEX_EXTRACT -> "填写正则表达式和分组序号";
            case ENUM_MAP -> "配置来源值与标准值的对应关系";
            case DATETIME_PARSE -> "填写来源日期格式";
            default -> null;
        };
    }

    record MetadataResponse(List<StandardFieldCatalog.StandardField> standardFields,
                            List<TransformOption> transforms) {}
    record TransformOption(String code, String name, String parameterHint) {}
}
