package com.acme.tmsdemo.browser;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.Optional;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;

/**
 * 单用户 MVP 使用的共享浏览器运行时。
 *
 * <p>这里有意不创建动态 Pod/Ingress：当前目标只是让客户真实登录一次，固定一个浏览器 Pod
 * 能显著减少域名、TLS 和集群编排依赖。多用户隔离应在正式产品阶段恢复为每账号独立运行时。</p>
 */
@Component
@ConditionalOnProperty(name = "tms-demo.browser-runtime", havingValue = "shared")
public class SharedBrowserRuntime implements BrowserRuntime {
    private static final String READ_TABLE_EXPRESSION = """
        (() => {
          const documents = [document, ...[...document.querySelectorAll('iframe')]
            .map(frame => frame.contentDocument).filter(Boolean)];
          const candidates = [];
          for (const doc of documents) {
            for (const table of doc.querySelectorAll('.el-table')) {
              const headerRows = [...table.querySelectorAll(
                ':scope > .el-table__header-wrapper table.el-table__header thead tr')];
              const headerRow = headerRows.at(-1);
              const body = table.querySelector(
                ':scope > .el-table__body-wrapper table.el-table__body > tbody');
              if (!headerRow || !body) continue;

              const seen = new Set();
              const columns = [...headerRow.children].map((cell, index) => ({
                index,
                name: (cell.innerText ?? cell.textContent ?? '').trim()
              })).filter(column => column.name && column.name !== '操作' && !seen.has(column.name)
                && seen.add(column.name));
              if (!columns.length) continue;

              const bodyRows = [...body.children].filter(row => row.matches('tr.el-table__row'));
              const rows = bodyRows.slice(0, 100).map(row => {
                const cells = [...row.children];
                const result = {};
                for (const column of columns) {
                  result[column.name] = (cells[column.index]?.innerText ??
                    cells[column.index]?.textContent ?? '').trim().slice(0, 2000);
                }
                return result;
              });
              candidates.push({
                columns: columns.map(column => column.name),
                rows,
                score: columns.length * 1000 + bodyRows.length
              });
            }
          }
          if (!candidates.length) return {error: '未找到受支持的真实运单表格'};
          // 页面可能同时存在普通表、固定列副本或弹窗表；优先业务列最多的主表。
          candidates.sort((left, right) => right.score - left.score);
          return {columns: candidates[0].columns, rows: candidates[0].rows};
        })()
        """;

    private final String cdpBaseUrl;
    private final String remoteUrl;
    private final HttpClient httpClient;
    private final Function<String, String> hostResolver;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CdpEvaluator cdpEvaluator;

    @Autowired
    public SharedBrowserRuntime(
        @Value("${tms-demo.browser.shared-cdp-url:http://tms-browser:9222}") String cdpBaseUrl,
        @Value("${tms-demo.browser.shared-remote-url:/browser/vnc.html?autoconnect=true&resize=scale&path=browser/websockify}") String remoteUrl) {
        this(cdpBaseUrl, remoteUrl, HttpClient.newHttpClient());
    }

    SharedBrowserRuntime(String cdpBaseUrl, String remoteUrl, HttpClient httpClient) {
        this(cdpBaseUrl, remoteUrl, httpClient, SharedBrowserRuntime::resolveHost);
    }

    SharedBrowserRuntime(
        String cdpBaseUrl,
        String remoteUrl,
        HttpClient httpClient,
        Function<String, String> hostResolver) {
        this(cdpBaseUrl, remoteUrl, httpClient, hostResolver, null);
    }

    SharedBrowserRuntime(
        String cdpBaseUrl,
        String remoteUrl,
        HttpClient httpClient,
        Function<String, String> hostResolver,
        CdpEvaluator cdpEvaluator) {
        this.cdpBaseUrl = cdpBaseUrl.replaceFirst("/+$", "");
        this.remoteUrl = remoteUrl;
        this.httpClient = httpClient;
        this.hostResolver = hostResolver;
        this.cdpEvaluator = cdpEvaluator == null ? new HttpCdpEvaluator(httpClient, objectMapper) : cdpEvaluator;
    }

    @Override
    public RuntimeHandle start(long systemId, String loginUrl) {
        String encodedUrl = URLEncoder.encode(loginUrl, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(buildCdpRequestUri(encodedUrl))
            .PUT(HttpRequest.BodyPublishers.noBody())
            .build();
        try {
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("真实浏览器打开登录页失败，CDP 状态码：" + response.statusCode());
            }
        } catch (IOException e) {
            throw new IllegalStateException("无法连接共享 Chromium，请确认 tms-browser Pod 已就绪", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("打开真实登录页时操作被中断", e);
        }
        return new RuntimeHandle("shared-browser", remoteUrl);
    }

    private URI buildCdpRequestUri(String encodedLoginUrl) {
        return buildCdpUri("/json/new?" + encodedLoginUrl);
    }

    private URI buildCdpUri(String suffix) {
        URI configured = URI.create(cdpBaseUrl);
        String resolvedHost = hostResolver.apply(configured.getHost());
        // Chromium 会拒绝服务名形式的 Host，以防止 DNS 重绑定攻击；连接到可信配置端点的解析后 IP。
        String hostForUri = resolvedHost.contains(":") ? "[" + resolvedHost + "]" : resolvedHost;
        String port = configured.getPort() < 0 ? "" : ":" + configured.getPort();
        String basePath = configured.getRawPath() == null ? "" : configured.getRawPath();
        return URI.create(configured.getScheme() + "://" + hostForUri + port + basePath + suffix);
    }

    @Override
    public Optional<String> currentUrl(RuntimeHandle handle) {
        HttpRequest request = HttpRequest.newBuilder(buildCdpUri("/json/list")).GET().build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) return Optional.empty();
            JsonNode targets = objectMapper.readTree(response.body());
            for (JsonNode target : targets) {
                String url = target.path("url").asText();
                if ("page".equals(target.path("type").asText())
                    && (url.startsWith("https://") || url.startsWith("http://"))) {
                    return Optional.of(url);
                }
            }
            return Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @Override
    public TableData readTable(String pageUrl) {
        if (pageUrl == null || pageUrl.isBlank()) throw new IllegalArgumentException("真实运单页 URL 不能为空");
        JsonNode target = findPageTarget(pageUrl);
        String webSocketUrl = target.path("webSocketDebuggerUrl").asText();
        if (webSocketUrl.isBlank()) throw new IllegalArgumentException("Chromium 未提供运单页调试通道");

        URI endpoint = resolveWebSocketUri(webSocketUrl);
        JsonNode value = null;
        for (int attempt = 0; attempt < 10; attempt++) {
            try {
                value = cdpEvaluator.evaluate(endpoint, READ_TABLE_EXPRESSION);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("读取真实运单页时操作被中断", exception);
            } catch (Exception exception) {
                throw new IllegalStateException("无法通过 Chromium 读取真实运单页", exception);
            }
            if (!value.hasNonNull("error")) break;
            if (attempt < 9) {
                try { Thread.sleep(300); }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("等待真实运单表格时操作被中断", exception);
                }
            }
        }
        if (value == null || value.hasNonNull("error")) {
            String error = value == null ? "真实运单表格读取失败" : value.path("error").asText();
            throw new IllegalArgumentException(error);
        }

        List<String> columns = objectMapper.convertValue(value.path("columns"), new TypeReference<>() {});
        List<Map<String, Object>> rows = objectMapper.convertValue(value.path("rows"), new TypeReference<>() {});
        return new TableData(List.copyOf(columns), List.copyOf(rows));
    }

    private JsonNode findPageTarget(String pageUrl) {
        HttpRequest request = HttpRequest.newBuilder(buildCdpUri("/json/list")).GET().build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("读取 Chromium 标签页失败，CDP 状态码：" + response.statusCode());
            }
            for (JsonNode target : objectMapper.readTree(response.body())) {
                if ("page".equals(target.path("type").asText()) && pageUrl.equals(target.path("url").asText())) {
                    return target;
                }
            }
            throw new IllegalArgumentException("请先在远程浏览器打开已配置的真实运单页");
        } catch (IOException exception) {
            throw new IllegalStateException("无法连接共享 Chromium", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("读取 Chromium 标签页时操作被中断", exception);
        }
    }

    private URI resolveWebSocketUri(String rawUrl) {
        URI raw = URI.create(rawUrl);
        URI configured = URI.create(cdpBaseUrl);
        String resolvedHost = hostResolver.apply(configured.getHost());
        String hostForUri = resolvedHost.contains(":") ? "[" + resolvedHost + "]" : resolvedHost;
        String port = raw.getPort() < 0 ? "" : ":" + raw.getPort();
        String query = raw.getRawQuery() == null ? "" : "?" + raw.getRawQuery();
        return URI.create(raw.getScheme() + "://" + hostForUri + port + raw.getRawPath() + query);
    }

    private static String resolveHost(String host) {
        try {
            return InetAddress.getByName(host).getHostAddress();
        } catch (UnknownHostException e) {
            throw new IllegalStateException("无法解析共享 Chromium 服务地址：" + host, e);
        }
    }

    @Override
    public void stop(RuntimeHandle handle) {
        // 单用户 MVP 保持共享浏览器常驻，以便客户完成登录后继续复用同一个 Profile。
    }

    @FunctionalInterface
    interface CdpEvaluator {
        JsonNode evaluate(URI endpoint, String expression) throws Exception;
    }

    private static final class HttpCdpEvaluator implements CdpEvaluator {
        private final HttpClient client;
        private final ObjectMapper mapper;

        private HttpCdpEvaluator(HttpClient client, ObjectMapper mapper) {
            this.client = client;
            this.mapper = mapper;
        }

        @Override
        public JsonNode evaluate(URI endpoint, String expression) throws Exception {
            CompletableFuture<String> response = new CompletableFuture<>();
            WebSocket.Listener listener = new WebSocket.Listener() {
                private final StringBuilder fragments = new StringBuilder();

                @Override
                public void onOpen(WebSocket webSocket) {
                    webSocket.request(1);
                }

                @Override
                public java.util.concurrent.CompletionStage<?> onText(
                    WebSocket webSocket, CharSequence data, boolean last) {
                    fragments.append(data);
                    if (last) {
                        String message = fragments.toString();
                        fragments.setLength(0);
                        try {
                            JsonNode parsed = mapper.readTree(message);
                            if (parsed.path("id").asInt() == 1) response.complete(message);
                        } catch (IOException exception) {
                            response.completeExceptionally(exception);
                        }
                    }
                    webSocket.request(1);
                    return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    response.completeExceptionally(error);
                }
            };

            WebSocket socket = null;
            try {
                socket = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(endpoint, listener).join();
                var command = mapper.createObjectNode();
                command.put("id", 1);
                command.put("method", "Runtime.evaluate");
                var params = command.putObject("params");
                params.put("expression", expression);
                params.put("returnByValue", true);
                params.put("awaitPromise", true);
                socket.sendText(command.toString(), true).join();
                String rawResponse = response.get(10, TimeUnit.SECONDS);
                JsonNode envelope = mapper.readTree(rawResponse);
                if (envelope.has("error")) {
                    throw new IllegalStateException("CDP 执行失败：" + envelope.path("error").path("message").asText());
                }
                JsonNode result = envelope.path("result").path("result");
                if (result.has("exceptionDetails") || result.path("value").isMissingNode()) {
                    throw new IllegalStateException("CDP 未返回真实表格结果");
                }
                return result.path("value");
            } catch (CompletionException exception) {
                throw new IllegalStateException("连接 Chromium 调试通道失败", exception.getCause());
            } finally {
                // CDP 每次读取只使用一个短连接，避免采集后残留调试会话。
                if (socket != null) socket.sendClose(WebSocket.NORMAL_CLOSURE, "done");
            }
        }
    }
}
