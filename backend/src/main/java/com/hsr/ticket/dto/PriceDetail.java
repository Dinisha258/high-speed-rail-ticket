package com.hsr.ticket.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 票价报价明细。
 */
@Data
public class PriceDetail {
    /** 里程计价 × 席别系数得到的票面原价 */
    private BigDecimal basePrice;
    /** 动态定价系数 */
    private BigDecimal factor;
    /** 最终单价 */
    private BigDecimal finalPrice;
    /** 命中的定价规则说明，便于前端展示与答辩讲解 */
    private List<String> appliedRules = new ArrayList<>();
}