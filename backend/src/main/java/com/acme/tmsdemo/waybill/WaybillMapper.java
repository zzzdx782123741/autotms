package com.acme.tmsdemo.waybill;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public class WaybillMapper {
    public StandardWaybill map(Map<String, ?> raw, Map<String, String> mapping) {
        String waybillNo = text(mappedValue(raw, mapping, "waybillNo"));
        if (waybillNo == null || waybillNo.isBlank()) {
            throw new IllegalArgumentException("运单号为必填字段");
        }
        return new StandardWaybill(
            waybillNo,
            text(mappedValue(raw, mapping, "status")),
            text(mappedValue(raw, mapping, "carrier")),
            decimal(mappedValue(raw, mapping, "weight")),
            decimal(mappedValue(raw, mapping, "codAmount")),
            new LinkedHashMap<>(raw));
    }

    private static Object mappedValue(Map<String, ?> raw, Map<String, String> mapping, String standardField) {
        String sourceField = mapping.get(standardField);
        return sourceField == null ? null : raw.get(sourceField);
    }

    private static String text(Object value) {
        return value == null ? null : value.toString().trim();
    }

    private static BigDecimal decimal(Object value) {
        if (value == null) return null;
        String cleaned = value.toString().replace(",", "").replaceAll("[^0-9.\\-]", "");
        return cleaned.isBlank() ? null : new BigDecimal(cleaned);
    }
}
