package com.hsr.ticket.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 退票手续费规则（纯函数，便于单元测试）。
 *
 * <pre>
 *   开车前 8 天（192 小时）以上      免费      0%
 *   48 小时（含） ~ 8 天             5%
 *   24 小时（含） ~ 48 小时          10%
 *   24 小时以内                      20%
 * </pre>
 *
 * <p>已发车（hours &lt; 0）不允许退票。
 */
public final class RefundPolicy {

    private static final long HOURS_8_DAYS = 8 * 24L;

    private RefundPolicy() {
    }

    /** 是否可退票（未发车即可退）。 */
    public static boolean canRefund(long hoursBeforeDeparture) {
        return hoursBeforeDeparture >= 0;
    }

    /**
     * 手续费率。
     *
     * @param hoursBeforeDeparture 距发车小时数
     */
    public static BigDecimal feeRate(long hoursBeforeDeparture) {
        if (hoursBeforeDeparture < 0) {
            throw new IllegalArgumentException("已发车，不可退票");
        }
        if (hoursBeforeDeparture >= HOURS_8_DAYS) {
            return new BigDecimal("0.00");
        }
        if (hoursBeforeDeparture >= 48) {
            return new BigDecimal("0.05");
        }
        if (hoursBeforeDeparture >= 24) {
            return new BigDecimal("0.10");
        }
        return new BigDecimal("0.20");
    }

    /** 手续费金额（保留 2 位，四舍五入）。 */
    public static BigDecimal fee(BigDecimal amount, long hoursBeforeDeparture) {
        return amount.multiply(feeRate(hoursBeforeDeparture)).setScale(2, RoundingMode.HALF_UP);
    }

    /** 实际退款金额。 */
    public static BigDecimal refundAmount(BigDecimal amount, long hoursBeforeDeparture) {
        return amount.subtract(fee(amount, hoursBeforeDeparture)).setScale(2, RoundingMode.HALF_UP);
    }
}