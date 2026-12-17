package com.hsr.ticket.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 业务单号生成。
 */
public final class BizNoUtil {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private BizNoUtil() {
    }

    private static String random4() {
        return String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    /** 订单号：OD + yyyyMMddHHmmss + 4 位随机。 */
    public static String orderNo() {
        return "OD" + LocalDateTime.now().format(FULL) + random4();
    }

    /** 票号：T + yyyyMMddHHmmss + 4 位随机。 */
    public static String ticketNo() {
        return "T" + LocalDateTime.now().format(FULL) + random4();
    }

    /** 支付流水号。 */
    public static String payNo() {
        return "P" + LocalDateTime.now().format(FULL) + random4();
    }
}