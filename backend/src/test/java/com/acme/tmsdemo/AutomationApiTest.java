package com.acme.tmsdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AutomationApiTest {
    @Autowired MockMvc mvc;

    @Test
    void 新系统预设每日零点但默认关闭且试运行前不可开启() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "自动调度系统");

        mvc.perform(get("/api/external-systems/{id}/collection-config", systemId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false))
            .andExpect(jsonPath("$.frequency").value("DAILY"))
            .andExpect(jsonPath("$.dailyTime").value("00:00:00"))
            .andExpect(jsonPath("$.timezone").value("Asia/Shanghai"))
            .andExpect(jsonPath("$.nextRunAt").doesNotExist());

        mvc.perform(patch("/api/external-systems/{id}/collection-config", systemId).session(session)
                .contentType("application/json")
                .content("""
                    {"enabled":false,"frequency":"INTERVAL","intervalHours":4}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.frequency").value("INTERVAL"))
            .andExpect(jsonPath("$.intervalHours").value(4));
    }

    @Test
    void 字段映射在检测来源结构前不可激活() throws Exception {
        MockHttpSession session = login();
        long systemId = createSystem(session, "映射版本系统");
        String mapping = """
            {"rules":[
              {"sourceField":"运单号","targetField":"sourceRecordNo","transform":"DIRECT"},
              {"sourceField":"状态","targetField":"status","transform":"DIRECT"}
            ]}
            """;

        mvc.perform(put("/api/external-systems/{id}/mappings", systemId).session(session)
                .contentType("application/json").content(mapping))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("尚未检测来源字段"));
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
}
