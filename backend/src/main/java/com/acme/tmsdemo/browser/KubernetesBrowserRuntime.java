package com.acme.tmsdemo.browser;

import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.api.model.networking.v1.*;
import io.fabric8.kubernetes.client.KubernetesClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(name = "tms-demo.browser-runtime", havingValue = "kubernetes")
public class KubernetesBrowserRuntime implements BrowserRuntime {
    private final KubernetesClient client;
    private final String namespace;
    private final String image;
    private final String publicBaseDomain;
    private final BrowserConnectionTokenService tokens;

    public KubernetesBrowserRuntime(KubernetesClient client,
                                    @Value("${tms-demo.browser.namespace:tms-browser}") String namespace,
                                    @Value("${tms-demo.browser.image:ghcr.io/acme/tms-browser:demo}") String image,
                                    @Value("${tms-demo.browser.public-base-domain:browser.example.com}") String publicBaseDomain,
                                    BrowserConnectionTokenService tokens) {
        this.client = client;
        this.namespace = namespace;
        this.image = image;
        this.publicBaseDomain = publicBaseDomain;
        this.tokens = tokens;
    }

    @Override
    public RuntimeHandle start(long systemId, String loginUrl) {
        String sessionId = "browser-" + UUID.randomUUID().toString().substring(0, 12);
        String profilePvc = "browser-profile-" + systemId;
        ensureProfilePvc(profilePvc, systemId);
        client.resource(buildPod(systemId, sessionId, profilePvc, loginUrl)).inNamespace(namespace).create();
        client.resource(buildService(sessionId)).inNamespace(namespace).create();
        client.resource(buildNoVncIngress(sessionId)).inNamespace(namespace).create();
        client.resource(buildSocketIngress(sessionId)).inNamespace(namespace).create();
        String token = tokens.issue(sessionId);
        String socketPath = URLEncoder.encode("websockify?token=" + token, StandardCharsets.UTF_8);
        return new RuntimeHandle(sessionId,
            "https://" + sessionId + "." + publicBaseDomain
                + "/vnc.html?autoconnect=true&resize=scale&path=" + socketPath);
    }

    @Override
    public void stop(RuntimeHandle handle) {
        String name = handle.runtimeId();
        client.pods().inNamespace(namespace).withName(name).delete();
        client.services().inNamespace(namespace).withName(name).delete();
        client.network().v1().ingresses().inNamespace(namespace).withName(name).delete();
        client.network().v1().ingresses().inNamespace(namespace).withName(name + "-ws").delete();
    }

    Pod buildPod(long systemId, String sessionId, String profilePvc, String loginUrl) {
        Map<String, String> labels = Map.of("app", "tms-browser", "tms.acme.io/system-id", String.valueOf(systemId),
            "tms.acme.io/session-id", sessionId);
        return new PodBuilder()
            .withNewMetadata().withName(sessionId).withNamespace(namespace).withLabels(labels).endMetadata()
            .withNewSpec()
                .withSecurityContext(new PodSecurityContextBuilder()
                    .withRunAsNonRoot(true).withRunAsUser(10001L).withRunAsGroup(10001L).withFsGroup(10001L).build())
                .addNewContainer()
                    .withName("browser").withImage(image).withImagePullPolicy("IfNotPresent")
                    .addNewPort().withName("novnc").withContainerPort(6080).endPort()
                    .addNewPort().withName("cdp").withContainerPort(9222).endPort()
                    .withEnv(
                        new EnvVarBuilder().withName("PROFILE_DIR").withValue("/browser-profile").build(),
                        // URL 已在业务层完成 HTTPS、DNS 与内网地址校验，Pod 只消费校验后的目标地址。
                        new EnvVarBuilder().withName("START_URL").withValue(loginUrl).build())
                    .withVolumeMounts(new VolumeMountBuilder().withName("profile").withMountPath("/browser-profile").build(),
                        new VolumeMountBuilder().withName("tmp").withMountPath("/tmp").build())
                    .withSecurityContext(new SecurityContextBuilder().withAllowPrivilegeEscalation(false)
                        .withReadOnlyRootFilesystem(true).withCapabilities(new CapabilitiesBuilder().withDrop("ALL").build()).build())
                    .withResources(new ResourceRequirementsBuilder()
                        .withRequests(Map.of("cpu", new Quantity("250m"), "memory", new Quantity("512Mi")))
                        .withLimits(Map.of("cpu", new Quantity("1500m"), "memory", new Quantity("2Gi"))).build())
                    .withReadinessProbe(new ProbeBuilder().withNewTcpSocket().withNewPort("novnc").endTcpSocket()
                        .withInitialDelaySeconds(3).withPeriodSeconds(5).build())
                .endContainer()
                .withVolumes(
                    new VolumeBuilder().withName("profile").withPersistentVolumeClaim(
                        new PersistentVolumeClaimVolumeSourceBuilder().withClaimName(profilePvc).build()).build(),
                    new VolumeBuilder().withName("tmp").withEmptyDir(new EmptyDirVolumeSourceBuilder().withSizeLimit(new Quantity("1Gi")).build()).build())
                .withAutomountServiceAccountToken(false)
            .endSpec().build();
    }

    private Service buildService(String sessionId) {
        return new ServiceBuilder().withNewMetadata().withName(sessionId).withNamespace(namespace).endMetadata()
            .withNewSpec().withSelector(Map.of("tms.acme.io/session-id", sessionId))
            .addNewPort().withName("novnc").withPort(6080).withNewTargetPort("novnc").endPort().endSpec().build();
    }

    private Ingress buildNoVncIngress(String sessionId) {
        String host = sessionId + "." + publicBaseDomain;
        return new IngressBuilder().withNewMetadata().withName(sessionId).withNamespace(namespace)
            .addToAnnotations("nginx.ingress.kubernetes.io/proxy-read-timeout", "3600").endMetadata()
            .withNewSpec()
                .withTls(new IngressTLSBuilder().withHosts(host).withSecretName("browser-wildcard-tls").build())
                .addNewRule().withHost(host).withNewHttp().addNewPath().withPath("/")
                    .withPathType("Prefix").withNewBackend().withNewService().withName(sessionId)
                    .withNewPort().withNumber(6080).endPort().endService().endBackend().endPath().endHttp().endRule()
            .endSpec().build();
    }

    private Ingress buildSocketIngress(String sessionId) {
        String host = sessionId + "." + publicBaseDomain;
        return new IngressBuilder().withNewMetadata().withName(sessionId + "-ws").withNamespace(namespace)
            // 静态 noVNC 文件可访问，但真正承载画面的 WebSocket 必须消费一次性 60 秒令牌。
            .addToAnnotations("nginx.ingress.kubernetes.io/auth-url",
                "http://tms-demo-api:8080/api/internal/browser-auth?session=" + sessionId + "&token=$arg_token")
            .addToAnnotations("nginx.ingress.kubernetes.io/enable-access-log", "false")
            .addToAnnotations("nginx.ingress.kubernetes.io/proxy-read-timeout", "3600").endMetadata()
            .withNewSpec()
                .withTls(new IngressTLSBuilder().withHosts(host).withSecretName("browser-wildcard-tls").build())
                .addNewRule().withHost(host).withNewHttp().addNewPath().withPath("/websockify")
                    .withPathType("Prefix").withNewBackend().withNewService().withName(sessionId)
                    .withNewPort().withNumber(6080).endPort().endService().endBackend().endPath().endHttp().endRule()
            .endSpec().build();
    }

    private void ensureProfilePvc(String name, long systemId) {
        if (client.persistentVolumeClaims().inNamespace(namespace).withName(name).get() != null) return;
        PersistentVolumeClaim pvc = new PersistentVolumeClaimBuilder().withNewMetadata().withName(name).withNamespace(namespace)
            .addToLabels("tms.acme.io/system-id", String.valueOf(systemId)).endMetadata()
            .withNewSpec().withAccessModes("ReadWriteOnce")
            .withResources(new VolumeResourceRequirementsBuilder()
                .withRequests(Map.of("storage", new Quantity("2Gi"))).build()).endSpec().build();
        client.resource(pvc).inNamespace(namespace).create();
    }
}
