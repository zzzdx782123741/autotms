package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.mapping.MappingEngine;
import com.acme.tmsdemo.mapping.MappingVersionService;
import com.acme.tmsdemo.system.ExternalSystemService;
import com.acme.tmsdemo.waybill.WaybillPushService;
import com.acme.tmsdemo.waybill.WaybillService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CollectionPipelineServiceTest {
    @Test
    void 同一外部系统存在运行中批次时跳过新触发() {
        CollectionRunRepository runs = mock(CollectionRunRepository.class);
        BrowserCollectionRuntime runtime = mock(BrowserCollectionRuntime.class);
        when(runs.existsBySourceSystemIdAndStatus(9L, CollectionRunStatus.RUNNING)).thenReturn(true);
        var service = new CollectionPipelineService(
            mock(ExternalSystemService.class), runtime, mock(MappingVersionService.class),
            new MappingEngine(), new ObjectMapper(), runs, mock(RawRecordRepository.class),
            mock(CollectionExceptionRepository.class), mock(WaybillService.class), mock(WaybillPushService.class));

        assertThatThrownBy(() -> service.execute(9L, CollectionTrigger.SCHEDULED))
            .hasMessageContaining("正在执行");
        verifyNoInteractions(runtime);
    }
}
