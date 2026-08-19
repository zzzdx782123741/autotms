package com.acme.tmsdemo;

import com.acme.tmsdemo.browser.BrowserRuntime;
import com.acme.tmsdemo.system.ExternalSystemRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(ExternalSystemOnboardingApiTest.TestBrowserConfiguration.class)
class ExternalSystemOnboardingApiTest {
    @Autowired MockMvc mvc;
    @Autowired ExternalSystemRepository systems;

    @Test
    void 新连接默认关闭自动归集且接入状态按前置条件计算() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "接入状态系统");

        mvc.perform(get("/api/external-systems/{id}/collection-config", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false))
            .andExpect(jsonPath("$.dailyTime").value("00:00:00"))
            .andExpect(jsonPath("$.nextRunAt").doesNotExist());

        mvc.perform(get("/api/external-systems/{id}/setup-status", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completed").value(false))
            .andExpect(jsonPath("$.steps[0].code").value("LOGIN"))
            .andExpect(jsonPath("$.steps[0].status").value("CURRENT"))
            .andExpect(jsonPath("$.steps[1].status").value("LOCKED"));
    }

    @Test
    void 当前页面读取与字段检测返回临时样例但持久快照不包含业务值() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "字段检测系统");

        String browser = mvc.perform(post("/api/external-systems/{id}/browser-sessions", systemId).session(session))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String sessionId = com.jayway.jsonpath.JsonPath.read(browser, "$.id");

        mvc.perform(post("/api/browser-sessions/{id}/capture-current-page", sessionId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentUrl").value("https://example.com/waybills"));

        saveWaybillUrl(session, systemId);
        mvc.perform(post("/api/external-systems/{id}/source-schema-detections", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.snapshot.fingerprint").isNotEmpty())
            .andExpect(jsonPath("$.snapshot.fields[0].name").value("任务信息"))
            .andExpect(jsonPath("$.sampleRows.length()").value(2))
            .andExpect(jsonPath("$.recommendedRules[?(@.targetField == 'sourceRecordNo')].sourceField")
                .value("运单号"));

        mvc.perform(get("/api/external-systems/{id}/source-schema", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fingerprint").isNotEmpty())
            .andExpect(jsonPath("$.fields[?(@.name == '承运商')].derived").value(true))
            .andExpect(jsonPath("$.sampleRows").doesNotExist());
    }

    @Test
    void 两条外部系统连接的来源结构和接入状态互不串用() throws Exception {
        MockHttpSession session = login();
        long firstId = createSystem(session, "隔离系统一");
        long secondId = createSystem(session, "隔离系统二");
        saveWaybillUrl(session, firstId);

        mvc.perform(post("/api/external-systems/{id}/source-schema-detections", firstId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.snapshot.fingerprint").isNotEmpty());

        mvc.perform(get("/api/external-systems/{id}/source-schema", secondId).session(session))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/external-systems/{id}/setup-status", secondId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sourceSchemaFingerprint").doesNotExist())
            .andExpect(jsonPath("$.mappingVersion").value(0))
            .andExpect(jsonPath("$.scheduleEnabled").value(false));
    }

    @Test
    void 映射必须绑定当前结构且试运行成功前禁止开启调度() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "映射门禁系统");
        saveWaybillUrl(session, systemId);

        String detection = mvc.perform(post("/api/external-systems/{id}/source-schema-detections", systemId).session(session))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String fingerprint = com.jayway.jsonpath.JsonPath.read(detection, "$.snapshot.fingerprint");

        mvc.perform(get("/api/mapping-metadata").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.standardFields[?(@.code == 'sourceRecordNo')].required").value(true))
            .andExpect(jsonPath("$.transforms[?(@.code == 'DIRECT')].name").value("直接映射"));

        mvc.perform(post("/api/external-systems/{id}/mapping-preview", systemId).session(session)
                .contentType("application/json")
                .content(mapping(fingerprint)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.validation.valid").value(true))
            .andExpect(jsonPath("$.samples[0].ruleResults[0].targetField").value("sourceRecordNo"))
            .andExpect(jsonPath("$.samples[0].ruleResults[0].output").value("WB-001"));

        mvc.perform(put("/api/external-systems/{id}/mappings", systemId).session(session)
                .contentType("application/json")
                .content(mapping(fingerprint)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sourceSchemaFingerprint").value(fingerprint));

        mvc.perform(patch("/api/external-systems/{id}/collection-config", systemId).session(session)
                .contentType("application/json")
                .content("{\"enabled\":true,\"frequency\":\"DAILY\",\"dailyTime\":\"00:00:00\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("首次归集")));

        mvc.perform(post("/api/external-systems/{id}/collection-runs", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.successCount").value(2));

        mvc.perform(patch("/api/external-systems/{id}/collection-config", systemId).session(session)
                .contentType("application/json")
                .content("{\"enabled\":true,\"frequency\":\"DAILY\",\"dailyTime\":\"00:00:00\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(true))
            .andExpect(jsonPath("$.nextRunAt").isNotEmpty());
    }

    @Test
    void 映射拒绝未知来源字段重复目标和过期结构指纹() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "映射校验系统");
        saveWaybillUrl(session, systemId);
        String detection = mvc.perform(post("/api/external-systems/{id}/source-schema-detections", systemId).session(session))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String fingerprint = com.jayway.jsonpath.JsonPath.read(detection, "$.snapshot.fingerprint");

        mvc.perform(put("/api/external-systems/{id}/mappings", systemId).session(session)
                .contentType("application/json")
                .content(mapping("stale-fingerprint")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("结构已变化")));

        mvc.perform(put("/api/external-systems/{id}/mappings", systemId).session(session)
                .contentType("application/json")
                .content("""
                    {"sourceSchemaFingerprint":"%s","rules":[
                      {"sourceField":"不存在字段","targetField":"sourceRecordNo","transform":"DIRECT"},
                      {"sourceField":"状态","targetField":"status","transform":"DIRECT"},
                      {"sourceField":"审批状态","targetField":"status","transform":"DIRECT"}
                    ]}
                    """.formatted(fingerprint)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 来源结构变化只使映射步骤进入错误状态() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "结构变化系统");
        String browser = mvc.perform(post("/api/external-systems/{id}/browser-sessions", systemId).session(session))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String sessionId = com.jayway.jsonpath.JsonPath.read(browser, "$.id");
        mvc.perform(post("/api/browser-sessions/{id}/complete-login", sessionId).session(session))
            .andExpect(status().isOk());
        saveWaybillUrl(session, systemId);

        String detection = mvc.perform(post("/api/external-systems/{id}/source-schema-detections", systemId).session(session))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String fingerprint = com.jayway.jsonpath.JsonPath.read(detection, "$.snapshot.fingerprint");
        mvc.perform(put("/api/external-systems/{id}/mappings", systemId).session(session)
                .contentType("application/json").content(mapping(fingerprint)))
            .andExpect(status().isOk());

        var system = systems.findById(systemId).orElseThrow();
        system.updateSourceSchema(system.getSourceSchemaJson(), "changed-schema-fingerprint",
            system.getSourceSchemaUrl(), system.getSourceSchemaDetectedAt());
        systems.saveAndFlush(system);

        mvc.perform(get("/api/external-systems/{id}/setup-status", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.steps[0].status").value("COMPLETE"))
            .andExpect(jsonPath("$.steps[1].status").value("COMPLETE"))
            .andExpect(jsonPath("$.steps[2].status").value("COMPLETE"))
            .andExpect(jsonPath("$.steps[3].status").value("ERROR"))
            .andExpect(jsonPath("$.steps[3].message").value(org.hamcrest.Matchers.containsString("结构已变化")));
    }

    private String mapping(String fingerprint) {
        return """
            {"sourceSchemaFingerprint":"%s","rules":[
              {"sourceField":"运单号","targetField":"sourceRecordNo","transform":"DIRECT"},
              {"sourceField":"状态","targetField":"status","transform":"DIRECT"},
              {"sourceField":"承运商","targetField":"carrier","transform":"DIRECT"}
            ]}
            """.formatted(fingerprint);
    }

    private MockHttpSession login() throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content("{\"username\":\"demo\",\"password\":\"demo123\"}"))
            .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private long createSystem(MockHttpSession session, String name) throws Exception {
        String body = mvc.perform(post("/api/external-systems").session(session)
                .contentType("application/json")
                .content("{\"name\":\"" + name + "\",\"loginUrl\":\"https://1.1.1.1/login\",\"browserMode\":\"ON_DEMAND\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
    }

    private void saveWaybillUrl(MockHttpSession session, long systemId) throws Exception {
        mvc.perform(patch("/api/external-systems/{id}/waybill-url", systemId).session(session)
                .contentType("application/json")
                .content("{\"waybillUrl\":\"https://1.1.1.1/waybills\"}"))
            .andExpect(status().isOk());
    }

    @TestConfiguration
    static class TestBrowserConfiguration {
        @Bean @Primary
        BrowserRuntime onboardingBrowserRuntime() {
            return new BrowserRuntime() {
                @Override public RuntimeHandle start(long systemId, String loginUrl) {
                    return new RuntimeHandle("onboarding-runtime", "/browser/");
                }
                @Override public void stop(RuntimeHandle handle) {}
                @Override public java.util.Optional<String> currentUrl(RuntimeHandle handle) {
                    return java.util.Optional.of("https://example.com/waybills");
                }
                @Override public TableData readTable(String pageUrl) {
                    return new TableData(
                        List.of("任务信息", "线路", "运输方式", "运行模式", "计划靠车时间", "承运商名称", "外部订单号", "审批状态"),
                        List.of(
                            Map.of("任务信息", "状态: 已完成\nID: WB-001", "线路", "上海 / 北京", "承运商名称", "甲承运商"),
                            Map.of("任务信息", "状态: 运输中\nID: WB-002", "线路", "广州 / 深圳", "承运商名称", "乙承运商")
                        ));
                }
            };
        }
    }
}
