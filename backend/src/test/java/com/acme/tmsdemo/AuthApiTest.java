package com.acme.tmsdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import com.acme.tmsdemo.browser.BrowserConnectionTokenService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {
    @Autowired MockMvc mvc;
    @Autowired BrowserConnectionTokenService browserTokens;

    @Test
    void 正确账号建立会话且错误密码被拒绝() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"username\":\"demo\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());

        var session = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"username\":\"demo\",\"password\":\"demo123\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("demo"))
            .andReturn().getRequest().getSession(false);

        mvc.perform(get("/api/auth/me").session((org.springframework.mock.web.MockHttpSession) session))
            .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("demo"));
    }

    @Test
    void 浏览器Ingress鉴权使用一次性短时令牌() throws Exception {
        mvc.perform(get("/api/internal/browser-auth").param("session", "browser-one").param("token", "bad"))
            .andExpect(status().isUnauthorized());

        String token = browserTokens.issue("browser-one");
        mvc.perform(get("/api/internal/browser-auth").param("session", "browser-one").param("token", token))
            .andExpect(status().isOk());
        mvc.perform(get("/api/internal/browser-auth").param("session", "browser-one").param("token", token))
            .andExpect(status().isUnauthorized());
    }
}
