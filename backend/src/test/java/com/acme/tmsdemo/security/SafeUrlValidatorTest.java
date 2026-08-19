package com.acme.tmsdemo.security;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafeUrlValidatorTest {
    private SafeUrlValidator validatorFor(String address, boolean allowHttp) {
        return new SafeUrlValidator(host -> List.of(InetAddress.getByName(address)), allowHttp);
    }

    @Test
    void 允许解析到公网地址的https网址() {
        assertThatCode(() -> validatorFor("93.184.216.34", false).validate("https://waybill.example.com/login"))
            .doesNotThrowAnyException();
    }

    @Test
    void 拒绝私网和云元数据地址() {
        assertThatThrownBy(() -> validatorFor("10.2.3.4", false).validate("https://internal.example.com"))
            .hasMessageContaining("非公网地址");
        assertThatThrownBy(() -> validatorFor("169.254.169.254", false).validate("https://metadata.example.com"))
            .hasMessageContaining("非公网地址");
    }

    @Test
    void 默认拒绝http但演示开关可以放行() {
        assertThatThrownBy(() -> validatorFor("93.184.216.34", false).validate("http://waybill.example.com"))
            .hasMessageContaining("HTTPS");
        assertThatCode(() -> validatorFor("93.184.216.34", true).validate("http://waybill.example.com"))
            .doesNotThrowAnyException();
    }

    @Test
    void 拒绝本机域名和非网页协议() {
        assertThatThrownBy(() -> validatorFor("93.184.216.34", false).validate("https://localhost/login"))
            .hasMessageContaining("内部域名");
        assertThatThrownBy(() -> validatorFor("93.184.216.34", false).validate("file:///etc/passwd"))
            .hasMessageContaining("HTTPS");
    }
}
