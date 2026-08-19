package com.acme.tmsdemo.browser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KubernetesBrowserRuntimeTest {
    @Test
    void 浏览器Pod使用非root专属PVC和资源限额() {
        var runtime = new KubernetesBrowserRuntime(null, "tms-browser", "ghcr.io/acme/tms-browser:demo", "browser.example.com",
            new BrowserConnectionTokenService(60));
        var pod = runtime.buildPod(42L, "session-abc", "profile-42", "https://carrier.example/login");

        assertThat(pod.getMetadata().getLabels()).containsEntry("tms.acme.io/system-id", "42");
        assertThat(pod.getSpec().getSecurityContext().getRunAsNonRoot()).isTrue();
        assertThat(pod.getSpec().getVolumes().getFirst().getPersistentVolumeClaim().getClaimName()).isEqualTo("profile-42");
        var resources = pod.getSpec().getContainers().getFirst().getResources();
        assertThat(resources.getRequests()).containsKeys("cpu", "memory");
        assertThat(resources.getLimits()).containsKeys("cpu", "memory");
        assertThat(pod.getSpec().getContainers().getFirst().getEnv())
            .anySatisfy(item -> {
                assertThat(item.getName()).isEqualTo("START_URL");
                assertThat(item.getValue()).isEqualTo("https://carrier.example/login");
            });
    }
}
