package com.acme.tmsdemo.waybill;

import java.math.BigDecimal;
import java.util.Map;

public record StandardWaybill(String waybillNo, String status, String carrier, BigDecimal weight,
                              BigDecimal codAmount, Map<String, Object> rawPayload) {
}
