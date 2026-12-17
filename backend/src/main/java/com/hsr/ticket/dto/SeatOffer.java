package com.hsr.ticket.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 某车次某席别的报价与余票。
 */
@Data
public class SeatOffer {
    private Long seatTypeId;
    private String seatTypeName;
    private String seatTypeCode;
    /** 动态定价后的单价 */
    private BigDecimal price;
    /** 票面原价 */
    private BigDecimal basePrice;
    /** 动态系数 */
    private BigDecimal factor;
    /** 余票数量（封顶 20，超过显示「有」） */
    private Integer available;
    /** 前端展示文案：无 / 有 / 23 */
    private String display;
    /** 区间限售提示，例如「二等座仅剩 3 张」 */
    private String hint;
}