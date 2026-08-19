package com.acme.tmsdemo.mocktms;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MockTmsService {
    private final Map<String, MockTmsWaybillInput> received = new LinkedHashMap<>();

    public synchronized MockTmsBatchResult receive(List<MockTmsWaybillInput> items) {
        if (items == null || items.isEmpty() || items.size() > 50) {
            throw new IllegalArgumentException("单批运单数量必须在 1 到 50 之间");
        }
        List<MockTmsItemResult> results = items.stream().map(item -> {
            if (item.sourceSystemId() == null || item.waybillNo() == null || item.waybillNo().isBlank()) {
                throw new IllegalArgumentException("来源系统和运单号必填");
            }
            String key = item.sourceSystemId() + "\u0000" + item.waybillNo();
            boolean duplicate = received.containsKey(key);
            received.putIfAbsent(key, item);
            return new MockTmsItemResult(item.sourceSystemId(), item.waybillNo(), duplicate);
        }).toList();
        return new MockTmsBatchResult(results);
    }

    public synchronized List<MockTmsWaybillInput> received() {
        return List.copyOf(received.values());
    }
}
