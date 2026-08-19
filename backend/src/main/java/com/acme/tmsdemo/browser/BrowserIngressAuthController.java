package com.acme.tmsdemo.browser;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class BrowserIngressAuthController {
    private final BrowserConnectionTokenService tokens;

    public BrowserIngressAuthController(BrowserConnectionTokenService tokens) { this.tokens = tokens; }

    @GetMapping("/api/internal/browser-auth")
    void authorize(@RequestParam String session, @RequestParam String token) {
        if (!tokens.consume(session, token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "浏览器连接令牌无效或已过期");
        }
    }
}
