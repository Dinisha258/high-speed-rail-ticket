package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 动态定价规则。
 *
 * <p>daysMin/daysMax：距发车天数区间；hourMin/hourMax：发车小时区间（NULL 表示不限）。
 * <p>判定时「天数规则」和「时段规则」各自择优，再相乘得到最终系数。
 */
@Data
public class PricingRule {
    private Long id;
    private String ruleName;
    private Integer daysMin;
    private Integer daysMax;
    private Integer hourMin;
    private Integer hourMax;
    private BigDecimal discount;
    private Integer priority;
    private Integer enabled;
    private LocalDateTime createdAt;
}