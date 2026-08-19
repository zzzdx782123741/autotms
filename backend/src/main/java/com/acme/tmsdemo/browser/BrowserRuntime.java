package com.acme.tmsdemo.browser;

import java.util.Optional;
import java.util.List;
import java.util.Map;

public interface BrowserRuntime {
    RuntimeHandle start(long systemId, String loginUrl);
    void stop(RuntimeHandle handle);
    default Optional<String> currentUrl(RuntimeHandle handle) { return Optional.empty(); }
    default TableData readTable(String pageUrl) {
        throw new IllegalArgumentException("当前浏览器运行时不支持真实归集，禁止使用样例数据代替");
    }

    record RuntimeHandle(String runtimeId, String remoteUrl) {}
    record TableData(List<String> columns, List<Map<String, Object>> rows) {}
}
