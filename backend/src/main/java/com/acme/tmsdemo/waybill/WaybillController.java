package com.acme.tmsdemo.waybill;

import com.acme.tmsdemo.mocktms.MockTmsService;
import com.acme.tmsdemo.mocktms.MockTmsWaybillInput;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class WaybillController {
    private final WaybillService service;
    private final WaybillRepository repository;
    private final MockTmsService mockTms;
    private final WaybillPushService pushService;

    public WaybillController(WaybillService service, WaybillRepository repository, MockTmsService mockTms,
                             WaybillPushService pushService) {
        this.service = service;
        this.repository = repository;
        this.mockTms = mockTms;
        this.pushService = pushService;
    }

    @GetMapping("/api/waybills")
    List<Waybill> list() { return service.list(); }

    @PostMapping("/api/waybills/push")
    @Transactional
    PushResult push() {
        List<Waybill> pending = repository.findByPushStatusIn(List.of(PushStatus.PENDING, PushStatus.FAILED));
        if (pending.isEmpty()) return new PushResult(0, 0);
        pending.forEach(Waybill::markPushing);
        var inputs = pending.stream().map(item -> new MockTmsWaybillInput(
            String.valueOf(item.getSourceSystemId()), item.getWaybillNo(), item.getStatus())).toList();
        try {
            mockTms.receive(inputs);
            pending.forEach(Waybill::markSuccess);
            repository.saveAll(pending);
            return new PushResult(pending.size(), 0);
        } catch (RuntimeException exception) {
            pending.forEach(Waybill::markFailed);
            repository.saveAll(pending);
            return new PushResult(0, pending.size());
        }
    }

    record PushResult(int successCount, int failedCount) {}

    @PostMapping("/api/waybills/{id}/push")
    Waybill pushOne(@PathVariable long id) {
        return pushService.pushNow(id);
    }
}
