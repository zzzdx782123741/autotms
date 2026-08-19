package com.acme.tmsdemo.browser;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "tms-demo.browser-runtime", havingValue = "demo", matchIfMissing = true)
public class DemoBrowserRuntime implements BrowserRuntime {
    @Override
    public RuntimeHandle start(long systemId, String loginUrl) {
        String runtimeId = "demo-" + UUID.randomUUID();
        String remoteUrl = "/demo-browser.html?systemId=" + systemId + "&target="
            + URLEncoder.encode(loginUrl, StandardCharsets.UTF_8);
        return new RuntimeHandle(runtimeId, remoteUrl);
    }

    @Override
    public void stop(RuntimeHandle handle) {
        // Demo 运行时没有真实 Pod；正式环境由 KubernetesBrowserRuntime 删除工作负载。
    }
}
