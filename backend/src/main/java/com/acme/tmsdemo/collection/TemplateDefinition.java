package com.acme.tmsdemo.collection;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record TemplateDefinition(List<TemplateAction> actions, CollectionLimits limits,
                                 Map<String, String> mapping) {
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
        "NAVIGATE", "WAIT_VISIBLE", "CLICK", "READ_TABLE", "READ_GRID", "READ_LIST", "NEXT_PAGE", "SCROLL");

    public void validate() {
        if (actions == null || actions.isEmpty()) {
            throw new IllegalArgumentException("采集动作不能为空");
        }
        for (TemplateAction action : actions) {
            if (action == null || !ALLOWED_ACTIONS.contains(action.type())) {
                throw new IllegalArgumentException("不允许的采集动作: " + (action == null ? "null" : action.type()));
            }
        }
        if (limits == null || limits.maxPages() < 1 || limits.maxPages() > 100
            || limits.maxRecords() < 1 || limits.maxRecords() > 10_000
            || limits.timeoutSeconds() < 1 || limits.timeoutSeconds() > 1800) {
            throw new IllegalArgumentException("采集上限超出允许范围");
        }
    }
}
