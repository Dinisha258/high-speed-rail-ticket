package com.hsr.ticket.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 行车时刻计算工具。
 */
public final class TravelTimeUtil {

    private TravelTimeUtil() {
    }

    /** 乘车日期 + 发车时刻 + 跨天偏移 → 绝对发车时间。 */
    public static LocalDateTime departAt(LocalDate travelDate, LocalTime departTime, int dayOffset) {
        return LocalDateTime.of(travelDate, departTime == null ? LocalTime.MIDNIGHT : departTime)
                .plusDays(dayOffset);
    }

    /** 距发车的天数（向上取整为自然日差，按日历天计算）。 */
    public static long daysBefore(LocalDate travelDate, LocalDate today) {
        return java.time.temporal.ChronoUnit.DAYS.between(today, travelDate);
    }

    /** 距发车的小时数，可为负数（已发车）。 */
    public static long hoursUntil(LocalDateTime departAt, LocalDateTime now) {
        return java.time.temporal.ChronoUnit.HOURS.between(now, departAt);
    }
}