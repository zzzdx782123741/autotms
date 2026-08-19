package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.browser.BrowserRuntime;
import com.acme.tmsdemo.system.ExternalSystem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class BrowserCollectionRuntime {
    private static final Pattern TASK_ID = Pattern.compile("ID\\s*[:：]\\s*([A-Za-z0-9_-]+)");
    private static final Pattern TASK_STATUS = Pattern.compile("状态\\s*[:：]\\s*([^\\s]+)");
    private final BrowserRuntime browser;

    public BrowserCollectionRuntime(BrowserRuntime browser) {
        this.browser = browser;
    }

    public ProbeResult probe(ExternalSystem system) {
        BrowserRuntime.TableData table = read(system);
        List<Map<String, Object>> samples = table.rows().stream().limit(2).map(BrowserCollectionRuntime::normalize).toList();
        // 来源系统的业务列会持续变化，不能再用顺丰字段白名单丢弃京东等系统的真实字段。
        List<String> columns = new ArrayList<>(table.columns().stream()
            .filter(BrowserCollectionRuntime::isCollectibleSourceField)
            .distinct()
            .toList());
        List<String> derived = new ArrayList<>();
        for (String name : List.of("运单号", "状态", "承运商")) {
            boolean hasValue = samples.stream().anyMatch(row -> row.containsKey(name));
            if (hasValue && !columns.contains(name)) {
                columns.add(name);
                derived.add(name);
            }
        }
        return new ProbeResult(List.copyOf(columns), samples, List.copyOf(derived));
    }

    public List<Map<String, Object>> collect(ExternalSystem system) {
        BrowserRuntime.TableData table = read(system);
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Map<String, Object> row : table.rows()) normalized.add(normalize(row));
        return normalized;
    }

    private BrowserRuntime.TableData read(ExternalSystem system) {
        if (system.getWaybillUrl() == null || system.getWaybillUrl().isBlank()) {
            throw new IllegalArgumentException("请先配置真实运单页 URL");
        }
        return browser.readTable(system.getWaybillUrl());
    }

    private static Map<String, Object> normalize(Map<String, Object> raw) {
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        raw.forEach((key, value) -> {
            if (isCollectibleSourceField(key)) result.put(key, value);
        });
        String taskInfo = text(raw.get("任务信息"));
        String waybillNo = text(raw.get("运单号"));
        if (waybillNo == null && taskInfo != null) {
            var match = TASK_ID.matcher(taskInfo);
            if (match.find()) waybillNo = match.group(1);
        }
        String status = text(raw.get("状态"));
        if (status == null && taskInfo != null) {
            var match = TASK_STATUS.matcher(taskInfo);
            if (match.find()) status = match.group(1);
        }
        String carrier = text(raw.get("承运商"));
        if (carrier == null) carrier = text(raw.get("承运商名称"));

        if (waybillNo != null) result.put("运单号", waybillNo);
        if (status != null) result.put("状态", status);
        if (carrier != null) result.put("承运商", carrier);
        return result;
    }

    private static boolean isCollectibleSourceField(String name) {
        if (name == null || name.isBlank() || "操作".equals(name)) return false;
        // MVP 明确不采集司机、手机号、身份证和车牌等非必要敏感字段；“车型”仍是运输业务字段。
        return !name.contains("司机")
            && !name.contains("手机号")
            && !name.contains("身份证")
            && !name.contains("车牌");
    }

    private static String text(Object value) {
        if (value == null) return null;
        String text = value.toString().trim();
        return text.isBlank() ? null : text;
    }

    public record ProbeResult(List<String> columns, List<Map<String, Object>> sampleRows,
                              List<String> derivedFields) {}
}
