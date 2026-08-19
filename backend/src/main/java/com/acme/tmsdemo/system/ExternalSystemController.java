package com.acme.tmsdemo.system;

import com.acme.tmsdemo.browser.BrowserMode;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/external-systems")
public class ExternalSystemController {
    private final ExternalSystemService service;

    public ExternalSystemController(ExternalSystemService service) { this.service = service; }

    @PostMapping
    ExternalSystem create(@RequestBody CreateRequest request) {
        return service.create(request.name(), request.loginUrl(), request.waybillUrl(), request.browserMode());
    }

    @GetMapping
    List<ExternalSystem> list() { return service.list(); }

    @PatchMapping("/{id}/waybill-url")
    ExternalSystem updateWaybillUrl(@PathVariable long id, @RequestBody WaybillUrlRequest request) {
        return service.updateWaybillUrl(id, request.waybillUrl());
    }

    record CreateRequest(String name, String loginUrl, String waybillUrl, BrowserMode browserMode) {}
    record WaybillUrlRequest(String waybillUrl) {}
}
