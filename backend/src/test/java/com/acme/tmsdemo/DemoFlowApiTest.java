package com.acme.tmsdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DemoFlowApiTest {
    @Autowired
    MockMvc mvc;

    @Test
    void 演示运行时拒绝用固定样例伪造真实归集() throws Exception {
        var session = (org.springframework.mock.web.MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType("application/json").content("{\"username\":\"demo\",\"password\":\"demo123\"}"))
            .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        String createResponse = mvc.perform(post("/api/external-systems")
                .session(session)
                .contentType("application/json")
                .content("""
                    {"name":"演示承运系统","loginUrl":"https://1.1.1.1/login","browserMode":"ON_DEMAND"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("LOGGED_OUT"))
            .andReturn().getResponse().getContentAsString();
        long systemId = ((Number) com.jayway.jsonpath.JsonPath.read(createResponse, "$.id")).longValue();

        String sessionResponse = mvc.perform(post("/api/external-systems/{id}/browser-sessions", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("AWAITING_LOGIN"))
            .andExpect(jsonPath("$.remoteUrl").isNotEmpty())
            .andReturn().getResponse().getContentAsString();
        String sessionId = com.jayway.jsonpath.JsonPath.read(sessionResponse, "$.id");

        mvc.perform(post("/api/browser-sessions/{id}/complete-login", sessionId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("KEEP_ALIVE"));

        mvc.perform(patch("/api/external-systems/{id}/waybill-url", systemId)
                .session(session)
                .contentType("application/json")
                .content("{\"waybillUrl\":\"https://1.1.1.1/waybills\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.waybillUrl").value("https://1.1.1.1/waybills"));

        mvc.perform(post("/api/external-systems/{id}/probe", systemId).session(session))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("不支持真实归集")));

        mvc.perform(post("/api/external-systems/{id}/collection-runs", systemId).session(session))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("不支持真实归集")));

        mvc.perform(get("/api/collection-runs").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].sourceSystemId").value(systemId))
            .andExpect(jsonPath("$[0].status").value("FAILED"))
            .andExpect(jsonPath("$[0].errorMessage").value(org.hamcrest.Matchers.containsString("不支持真实归集")));

        mvc.perform(get("/api/waybills").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }
}
