package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.browser.BrowserRuntime;
import com.acme.tmsdemo.system.ExternalSystem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BrowserCollectionRuntimeTest {
    @Test
    void 京东来源字段应全部进入结构检测且只排除明确敏感字段() {
        BrowserRuntime browser = new BrowserRuntime() {
            @Override
            public RuntimeHandle start(long systemId, String loginUrl) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void stop(RuntimeHandle handle) {}

            @Override
            public TableData readTable(String pageUrl) {
                return new TableData(
                    List.of("运输任务号", "运输方式", "始发网点", "目的网点", "预计重量", "车型", "车/司机"),
                    List.of(Map.of(
                        "运输任务号", "RZ20260819001",
                        "运输方式", "整车",
                        "始发网点", "上海分拨中心",
                        "目的网点", "北京分拨中心",
                        "预计重量", "1200 kg",
                        "车型", "9.6米厢车",
                        "车/司机", "沪A00000 / 张三")));
            }
        };
        var system = new ExternalSystem("京东 TMS", "https://c-tms.jdl.com/login",
            "https://c-tms.jdl.com/#/transport/taskManagement", null);

        var result = new BrowserCollectionRuntime(browser).probe(system);

        assertThat(result.columns()).containsExactly(
            "运输任务号", "运输方式", "始发网点", "目的网点", "预计重量", "车型");
        assertThat(result.sampleRows()).singleElement().satisfies(row -> assertThat(row)
            .containsEntry("运输任务号", "RZ20260819001")
            .containsEntry("车型", "9.6米厢车")
            .doesNotContainKey("车/司机"));
    }

    @Test
    void 把页面真实任务ID和状态归一化且保留原始字段() {
        BrowserRuntime browser = new BrowserRuntime() {
            @Override
            public RuntimeHandle start(long systemId, String loginUrl) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void stop(RuntimeHandle handle) {}

            @Override
            public TableData readTable(String pageUrl) {
                return new TableData(
                    List.of("任务信息", "线路", "承运商名称", "车/司机"),
                    List.of(Map.of(
                        "任务信息", "状态: 已完成\nID: 010788703",
                        "线路", "371WH - 021WW",
                        "承运商名称", "真实承运商",
                        "车/司机", "不应归集的个人信息")));
            }
        };
        var system = new ExternalSystem("顺丰任务", "https://carrier.example/login",
            "https://carrier.example/waybills", null);

        var rows = new BrowserCollectionRuntime(browser).collect(system);

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("运单号", "010788703")
                .containsEntry("状态", "已完成")
                .containsEntry("承运商", "真实承运商")
                .containsEntry("线路", "371WH - 021WW")
                .doesNotContainKey("车/司机");
        });
    }
}
