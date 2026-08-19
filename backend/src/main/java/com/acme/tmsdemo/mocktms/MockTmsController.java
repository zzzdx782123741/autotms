package com.acme.tmsdemo.mocktms;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mock-tms")
public class MockTmsController {
    private final MockTmsService service;

    public MockTmsController(MockTmsService service) { this.service = service; }

    @PostMapping("/waybills:batch")
    MockTmsBatchResult receive(@RequestBody List<MockTmsWaybillInput> items) { return service.receive(items); }

    @GetMapping("/received")
    List<MockTmsWaybillInput> received() { return service.received(); }
}
