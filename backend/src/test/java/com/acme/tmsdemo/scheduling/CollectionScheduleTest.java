package com.acme.tmsdemo.scheduling;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CollectionScheduleTest {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Test
    void 默认计划预设中国时区每日零点但首次试运行前关闭() {
        var schedule = CollectionSchedule.defaultSchedule();
        Instant now = LocalDateTime.of(2026, 8, 18, 9, 30).atZone(SHANGHAI).toInstant();

        assertThat(schedule.enabled()).isFalse();
        assertThat(schedule.frequency()).isEqualTo(ScheduleFrequency.DAILY);
        assertThat(schedule.nextAfter(now))
            .isEqualTo(LocalDateTime.of(2026, 8, 19, 0, 0).atZone(SHANGHAI).toInstant());
    }

    @Test
    void 仅允许产品约定的小时频率() {
        assertThatThrownBy(() -> CollectionSchedule.interval(true, 3))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("1、2、4、6、12");

        Instant now = Instant.parse("2026-08-18T01:00:00Z");
        assertThat(CollectionSchedule.interval(true, 4).nextAfter(now))
            .isEqualTo(Instant.parse("2026-08-18T05:00:00Z"));
    }
}
