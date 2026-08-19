package com.acme.tmsdemo.browser;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SharedBrowserRuntimeTest {
    @Test
    void sharedProfile能够由Spring正确装配() {
        try (var context = new AnnotationConfigApplicationContext()) {
            TestPropertyValues.of(
                "tms-demo.browser-runtime=shared",
                "tms-demo.browser.shared-cdp-url=http://tms-browser:9222",
                "tms-demo.browser.shared-remote-url=/browser/vnc.html")
                .applyTo(context);
            context.register(SharedBrowserRuntime.class);

            context.refresh();

            assertThat(context.getBean(BrowserRuntime.class)).isInstanceOf(SharedBrowserRuntime.class);
        }
    }

    @Test
    void 启动会话会让真实Chromium打开登录地址并返回同源NoVnc入口() throws Exception {
        AtomicReference<String> requestMethod = new AtomicReference<>();
        AtomicReference<String> openedUrl = new AtomicReference<>();
        AtomicReference<String> requestHost = new AtomicReference<>();
        HttpServer cdp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        cdp.createContext("/json/new", exchange -> {
            requestMethod.set(exchange.getRequestMethod());
            requestHost.set(exchange.getRequestHeaders().getFirst("Host"));
            openedUrl.set(URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().close();
        });
        cdp.start();

        try {
            var runtime = new SharedBrowserRuntime(
                "http://tms-browser:" + cdp.getAddress().getPort(),
                "/browser/vnc.html?autoconnect=true&resize=scale&path=browser/websockify",
                java.net.http.HttpClient.newHttpClient(),
                ignored -> "127.0.0.1");

            var handle = runtime.start(7L, "https://carrier.example/login?from=tms");

            assertThat(requestMethod.get()).isEqualTo("PUT");
            assertThat(requestHost.get()).isEqualTo("127.0.0.1:" + cdp.getAddress().getPort());
            assertThat(openedUrl.get()).isEqualTo("https://carrier.example/login?from=tms");
            assertThat(handle.runtimeId()).isEqualTo("shared-browser");
            assertThat(handle.remoteUrl()).isEqualTo(
                "/browser/vnc.html?autoconnect=true&resize=scale&path=browser/websockify");
        } finally {
            cdp.stop(0);
        }
    }

    @Test
    void 完成登录时读取当前活动的Http页面地址() throws Exception {
        HttpServer cdp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        cdp.createContext("/json/list", exchange -> {
            byte[] body = """
                [
                  {"type":"page","title":"运单列表","url":"https://carrier.example/waybills?page=2"},
                  {"type":"browser_ui","title":"Omnibox","url":"chrome://omnibox-popup/"}
                ]
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.getResponseBody().close();
        });
        cdp.start();

        try {
            var runtime = new SharedBrowserRuntime(
                "http://tms-browser:" + cdp.getAddress().getPort(),
                "/browser/vnc.html",
                java.net.http.HttpClient.newHttpClient(),
                ignored -> "127.0.0.1");

            var currentUrl = runtime.currentUrl(new BrowserRuntime.RuntimeHandle("shared-browser", "/browser/vnc.html"));

            assertThat(currentUrl).contains("https://carrier.example/waybills?page=2");
        } finally {
            cdp.stop(0);
        }
    }

    @Test
    void 从配置网址对应的Chromium标签页读取真实表格() throws Exception {
        String waybillUrl = "https://carrier.example/waybills?page=1";
        HttpServer cdp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        cdp.createContext("/json/list", exchange -> {
            byte[] body = ("""
                [{"type":"page","url":"%s","webSocketDebuggerUrl":"ws://127.0.0.1:9222/devtools/page/real"}]
                """).formatted(waybillUrl).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.getResponseBody().close();
        });
        cdp.start();

        try {
            SharedBrowserRuntime.CdpEvaluator evaluator = (uri, expression) -> new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
                {
                  "columns":["任务信息","承运商名称"],
                  "rows":[{"任务信息":"状态: 已完成 ID: 010788703","承运商名称":"真实承运商"}]
                }
                """);
            var runtime = new SharedBrowserRuntime(
                "http://tms-browser:" + cdp.getAddress().getPort(),
                "/browser/vnc.html",
                java.net.http.HttpClient.newHttpClient(),
                ignored -> "127.0.0.1",
                evaluator);

            var table = runtime.readTable(waybillUrl);

            assertThat(table.columns()).containsExactly("任务信息", "承运商名称");
            assertThat(table.rows()).containsExactly(Map.of(
                "任务信息", "状态: 已完成 ID: 010788703",
                "承运商名称", "真实承运商"));
        } finally {
            cdp.stop(0);
        }
    }
}
