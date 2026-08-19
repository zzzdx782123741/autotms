package com.acme.tmsdemo.scheduling;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;

public record CollectionSchedule(boolean enabled, ScheduleFrequency frequency,
                                 LocalTime dailyTime, Integer intervalHours) {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Set<Integer> ALLOWED_INTERVALS = Set.of(1, 2, 4, 6, 12);

    public CollectionSchedule {
        if (frequency == null) throw new IllegalArgumentException("抓取频率不能为空");
        if (frequency == ScheduleFrequency.DAILY) dailyTime = dailyTime == null ? LocalTime.MIDNIGHT : dailyTime;
        if (frequency == ScheduleFrequency.INTERVAL && !ALLOWED_INTERVALS.contains(intervalHours)) {
            throw new IllegalArgumentException("小时频率仅允许 1、2、4、6、12");
        }
    }

    public static CollectionSchedule defaultSchedule() {
        return new CollectionSchedule(false, ScheduleFrequency.DAILY, LocalTime.MIDNIGHT, null);
    }

    public static CollectionSchedule interval(boolean enabled, int hours) {
        return new CollectionSchedule(enabled, ScheduleFrequency.INTERVAL, null, hours);
    }

    public Instant nextAfter(Instant instant) {
        if (frequency == ScheduleFrequency.INTERVAL) return instant.plusSeconds(intervalHours * 3600L);
        ZonedDateTime now = instant.atZone(ZONE);
        ZonedDateTime candidate = now.toLocalDate().atTime(dailyTime).atZone(ZONE);
        if (!candidate.toInstant().isAfter(instant)) candidate = candidate.plusDays(1);
        return candidate.toInstant();
    }
}
