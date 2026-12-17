package com.hsr.ticket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 业务自定义配置（对应 application.yml 中的 hsr.* ）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "hsr")
public class HsrProperties {

    private Jwt jwt = new Jwt();
    private Order order = new Order();
    private Ticket ticket = new Ticket();
    private Pricing pricing = new Pricing();
    private AntiBrush antiBrush = new AntiBrush();

    @Data
    public static class Jwt {
        private String secret = "aVeryLongSecretKeyForHighSpeedRailTicketPlatformCourseDesign2026";
        private int expireHours = 24;
    }

    @Data
    public static class Order {
        /** 待支付订单超时分钟数 */
        private int payTimeoutMinutes = 15;
    }

    @Data
    public static class Ticket {
        /** 电子客票 HMAC 签名密钥 */
        private String signSecret = "GATE-HMAC-SECRET-FOR-RAIL-TICKET-2026";
    }

    @Data
    public static class Pricing {
        /** 基础票价：元 / 公里 */
        private double basePricePerKm = 0.46;
        /** 动态定价系数的上下限，防止规则配置出错 */
        private double minFactor = 0.70;
        private double maxFactor = 1.30;
    }

    @Data
    public static class AntiBrush {
        /** 窗口期内允许的下单次数 */
        private int orderLimit = 10;
        /** 窗口期（秒） */
        private int windowSeconds = 60;
        /** 超过阈值后要求验证码 */
        private boolean captchaEnabled = true;
    }
}