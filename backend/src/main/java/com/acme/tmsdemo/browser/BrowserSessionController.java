package com.acme.tmsdemo.browser;

import org.springframework.web.bind.annotation.*;

@RestController
public class BrowserSessionController {
    private final BrowserSessionService service;

    public BrowserSessionController(BrowserSessionService service) { this.service = service; }

    @PostMapping("/api/external-systems/{systemId}/browser-sessions")
    BrowserSessionService.SessionView start(@PathVariable long systemId) { return service.start(systemId); }

    @GetMapping("/api/browser-sessions/{id}")
    BrowserSessionService.SessionView get(@PathVariable String id) { return service.get(id); }

    @PostMapping("/api/browser-sessions/{id}/complete-login")
    BrowserSessionService.SessionView complete(@PathVariable String id) { return service.complete(id); }

    @PostMapping("/api/browser-sessions/{id}/capture-current-page")
    BrowserSessionService.CurrentPageView captureCurrentPage(@PathVariable String id) {
        return service.captureCurrentPage(id);
    }
}
