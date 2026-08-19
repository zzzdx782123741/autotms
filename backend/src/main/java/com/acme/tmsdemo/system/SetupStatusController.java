package com.acme.tmsdemo.system;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SetupStatusController {
    private final SetupStatusService service;

    public SetupStatusController(SetupStatusService service) {
        this.service = service;
    }

    @GetMapping("/api/external-systems/{systemId}/setup-status")
    SetupStatusService.SetupStatus get(@PathVariable long systemId) {
        return service.get(systemId);
    }
}
