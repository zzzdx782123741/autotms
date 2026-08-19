package com.acme.tmsdemo.common;

import com.acme.tmsdemo.security.SafeUrlValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;

@Configuration
public class AppConfiguration {
    @Bean
    SafeUrlValidator safeUrlValidator(@Value("${tms-demo.allow-http-test-url:false}") boolean allowHttp) {
        return new SafeUrlValidator(allowHttp);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "tms-demo.browser-runtime", havingValue = "kubernetes")
    KubernetesClient kubernetesClient() {
        // 在集群内自动读取 ServiceAccount；本地不会创建该客户端，避免无意义地探测集群。
        return new KubernetesClientBuilder().build();
    }
}
