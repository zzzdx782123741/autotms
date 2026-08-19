package com.acme.tmsdemo.mapping;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class StandardFieldCatalog {
    private final List<StandardField> fields = List.of(
        field("sourceRecordNo", "来源记录号", "STRING", true, "来源系统内用于防重复的稳定记录标识"),
        field("waybillNo", "正式运单号", "STRING", false, "第三方系统已生成的正式运单号"),
        field("externalOrderNo", "外部订单号", "STRING", false, "来源系统中的订单或任务关联号"),
        field("status", "业务状态", "STRING", false, "来源系统展示的运单业务状态"),
        field("origin", "起点", "STRING", false, "标准化后的运输起点"),
        field("destination", "终点", "STRING", false, "标准化后的运输终点"),
        field("routeText", "线路原文", "STRING", false, "来源页面中的完整线路文本"),
        field("transportMode", "运输方式", "STRING", false, "陆运、空运等运输方式"),
        field("operationMode", "运行模式", "STRING", false, "干线、支线等运行模式"),
        field("plannedVehicleArrivalAt", "计划靠车时间", "DATETIME", false, "来源系统计划的靠车时间"),
        field("carrier", "承运商", "STRING", false, "承接运输任务的企业名称"),
        field("approvalStatus", "审批状态", "STRING", false, "来源系统中的审批结果"),
        field("weight", "重量", "NUMBER", false, "标准化重量数值"),
        field("codAmount", "代收金额", "NUMBER", false, "标准化代收款金额")
    );
    private final Map<String, StandardField> byCode = fields.stream()
        .collect(Collectors.toUnmodifiableMap(StandardField::code, Function.identity()));

    public List<StandardField> fields() { return fields; }
    public StandardField require(String code) {
        StandardField field = byCode.get(code);
        if (field == null) throw new IllegalArgumentException("不支持的标准字段：" + code);
        return field;
    }

    private static StandardField field(String code, String name, String type, boolean required, String description) {
        List<MappingTransform> transforms = switch (type) {
            case "NUMBER" -> List.of(MappingTransform.DIRECT, MappingTransform.NUMBER_CLEAN);
            case "DATETIME" -> List.of(MappingTransform.DIRECT, MappingTransform.DATETIME_PARSE);
            default -> List.of(MappingTransform.DIRECT, MappingTransform.REGEX_EXTRACT, MappingTransform.ENUM_MAP);
        };
        return new StandardField(code, name, type, required, description, transforms);
    }

    public record StandardField(String code, String name, String type, boolean required,
                                String description, List<MappingTransform> allowedTransforms) {}
}
