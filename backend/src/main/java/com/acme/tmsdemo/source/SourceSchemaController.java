package com.acme.tmsdemo.source;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SourceSchemaController {
    private final SourceSchemaService service;

    public SourceSchemaController(SourceSchemaService service) {
        this.service = service;
    }

    @PostMapping("/api/external-systems/{systemId}/source-schema-detections")
    SourceSchemaService.DetectionResponse detect(@PathVariable long systemId) {
        return service.detect(systemId);
    }

    @GetMapping("/api/external-systems/{systemId}/source-schema")
    SourceSchemaService.SourceSchemaSnapshot get(@PathVariable long systemId) {
        return service.get(systemId);
    }
}
