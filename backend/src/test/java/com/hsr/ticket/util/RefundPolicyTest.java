package com.hsr.ticket.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 退票手续费规则测试。
 *
 * <p>规则：8 天以上免费、48 小时以上 5%、24 小时以上 10%、24 小时内 20%。
 */
@DisplayName("退票手续费分档规则")
class RefundPolicyTest {

    private static final BigDecimal AMOUNT = new BigDecimal("1000.00");

    @Test
    @DisplayName("开车前 8 天以上：免费")
    void freeWhenMoreThan8Days() {
        assertEquals(0, new BigDecimal("0.00").compareTo(RefundPolicy.feeRate(192)));
        assertEquals(0, new BigDecimal("0.00").compareTo(RefundPolicy.feeRate(500)));
        assertEquals(0, AMOUNT.compareTo(RefundPolicy.refundAmount(AMOUNT, 192)));
    }

    @Test
    @DisplayName("48 小时（含）~ 8 天：5%")
    void fivePercentBetween48hAnd8Days() {
        assertEquals(0, new BigDecimal("0.05").compareTo(RefundPolicy.feeRate(48)));
        assertEquals(0, new BigDecimal("0.05").compareTo(RefundPolicy.feeRate(191)));
        assertEquals(0, new BigDecimal("50.00").compareTo(RefundPolicy.fee(AMOUNT, 48)));
        assertEquals(0, new BigDecimal("950.00").compareTo(RefundPolicy.refundAmount(AMOUNT, 48)));
    }

    @Test
    @DisplayName("24 小时（含）~ 48 小时：10%")
    void tenPercentBetween24hAnd48h() {
        assertEquals(0, new BigDecimal("0.10").compareTo(RefundPolicy.feeRate(24)));
        assertEquals(0, new BigDecimal("0.10").compareTo(RefundPolicy.feeRate(47)));
        assertEquals(0, new BigDecimal("100.00").compareTo(RefundPolicy.fee(AMOUNT, 24)));
    }

    @Test
    @DisplayName("24 小时以内：20%")
    void twentyPercentWithin24h() {
        assertEquals(0, new BigDecimal("0.20").compareTo(RefundPolicy.feeRate(23)));
        assertEquals(0, new BigDecimal("0.20").compareTo(RefundPolicy.feeRate(0)));
        assertEquals(0, new BigDecimal("200.00").compareTo(RefundPolicy.fee(AMOUNT, 1)));
        assertEquals(0, new BigDecimal("800.00").compareTo(RefundPolicy.refundAmount(AMOUNT, 1)));
    }

    @Test
    @DisplayName("已发车不可退票")
    void cannotRefundAfterDeparture() {
        assertFalse(RefundPolicy.canRefund(-1));
        assertTrue(RefundPolicy.canRefund(0));
        assertThrows(IllegalArgumentException.class, () -> RefundPolicy.feeRate(-1));
    }

    @Test
    @DisplayName("手续费保留两位小数")
    void feeRoundsToTwoDecimals() {
        BigDecimal odd = new BigDecimal("123.45");
        // 123.45 * 5% = 6.1725 → 6.17
        assertEquals(0, new BigDecimal("6.17").compareTo(RefundPolicy.fee(odd, 100)));
    }
}