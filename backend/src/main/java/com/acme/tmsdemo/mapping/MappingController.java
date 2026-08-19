package com.acme.tmsdemo.mapping;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/external-systems/{systemId}/mappings")
public class MappingController {
    private final MappingVersionService service;

    public MappingController(MappingVersionService service) { this.service = service; }

    @GetMapping
    MappingVersionService.MappingSnapshot get(@PathVariable long systemId) {
        return service.active(systemId);
    }

    @PutMapping
    MappingVersionService.MappingSnapshot put(@PathVariable long systemId, @RequestBody MappingRequest request) {
        return service.activate(systemId, request.sourceSchemaFingerprint(), request.rules());
    }

    record MappingRequest(String sourceSchemaFingerprint, List<MappingRule> rules) {}
}
