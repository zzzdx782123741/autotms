package com.acme.tmsdemo;

import com.acme.tmsdemo.browser.BrowserRuntime;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(CollectionPipelineApiTest.TestBrowserConfiguration.class)
class CollectionPipelineApiTest {
    @Autowired MockMvc mvc;

    @Test
    void 单行映射失败不会拖垮批次且进入异常中心() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session);
        mvc.perform(patch("/api/external-systems/{id}/waybill-url", systemId).session(session)
                .contentType("application/json")
                .content("{\"waybillUrl\":\"https://1.1.1.1/waybills\"}"))
            .andExpect(status().isOk());

        mvc.perform(post("/api/external-systems/{id}/mapping-preview", systemId).session(session)
                .contentType("application/json").content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.samples.length()").value(2))
            .andExpect(jsonPath("$.samples[0].canonical.sourceRecordNo").value("010788703"))
            .andExpect(jsonPath("$.samples[1].error").value(org.hamcrest.Matchers.containsString("sourceRecordNo")));

        mvc.perform(post("/api/external-systems/{id}/collection-runs", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PARTIAL_SUCCESS"))
            .andExpect(jsonPath("$.collectedCount").value(2))
            .andExpect(jsonPath("$.successCount").value(1))
            .andExpect(jsonPath("$.exceptionCount").value(1));

        mvc.perform(get("/api/waybills").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].sourceRecordNo").value("010788703"))
            .andExpect(jsonPath("$[0].origin").value("371WH"))
            .andExpect(jsonPath("$[0].destination").value("021WW"))
            .andExpect(jsonPath("$[0].pushStatus").value("SUCCESS"));

        mvc.perform(get("/api/mock-tms/received").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].waybillNo").value("010788703"));

        mvc.perform(get("/api/exceptions").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].status").value("OPEN"))
            .andExpect(jsonPath("$[0].rawPayload").value(org.hamcrest.Matchers.containsString("没有任务号")));

        String exceptionBody = mvc.perform(get("/api/exceptions").session(session))
            .andReturn().getResponse().getContentAsString();
        long exceptionId = ((Number) com.jayway.jsonpath.JsonPath.read(exceptionBody, "$[0].id")).longValue();
        mvc.perform(patch("/api/exceptions/{id}", exceptionId).session(session)
                .contentType("application/json")
                .content("""
                    {"sourceRecordNo":"MANUAL-2","status":"已完成","origin":"371WH","destination":"021WW"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OPEN"));

        mvc.perform(post("/api/exceptions/{id}/resolve", exceptionId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"));

        mvc.perform(get("/api/waybills").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[?(@.sourceRecordNo == 'MANUAL-2')].pushStatus").value("SUCCESS"));
    }

    private MockHttpSession login() throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content("{\"username\":\"demo\",\"password\":\"demo123\"}"))
            .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private long createSystem(MockHttpSession session) throws Exception {
        String body = mvc.perform(post("/api/external-systems").session(session)
                .contentType("application/json")
                .content("{\"name\":\"真实批次系统\",\"loginUrl\":\"https://1.1.1.1/login\",\"browserMode\":\"ON_DEMAND\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
    }

    @TestConfiguration
    static class TestBrowserConfiguration {
        @Bean @Primary
        BrowserRuntime testBrowserRuntime() {
            return new BrowserRuntime() {
                @Override public RuntimeHandle start(long systemId, String loginUrl) {
                    return new RuntimeHandle("test", "http://test");
                }
                @Override public void stop(RuntimeHandle handle) {}
                @Override public TableData readTable(String pageUrl) {
                    return new TableData(
                        List.of("任务信息", "线路", "运输方式", "运行模式", "计划靠车时间", "承运商名称", "外部订单号", "审批状态"),
                        List.of(
                            Map.of(
                                "任务信息", "状态: 已完成\nID: 010788703",
                                "线路", "地区: 371WH / 021WW",
                                "运输方式", "陆运", "运行模式", "干线",
                                "计划靠车时间", "2026-08-19 00:00",
                                "承运商名称", "真实承运商", "外部订单号", "OUT-1", "审批状态", "通过"),
                            Map.of("任务信息", "状态: 已完成\n没有任务号", "线路", "371WH / 021WW")
                        ));
                }
            };
        }
    }
}
