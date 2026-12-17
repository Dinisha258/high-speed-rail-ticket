package com.hsr.ticket.service;

import com.hsr.ticket.config.HsrProperties;
import com.hsr.ticket.domain.PricingRule;
import com.hsr.ticket.domain.SeatType;
import com.hsr.ticket.dto.PriceDetail;
import com.hsr.ticket.mapper.PricingRuleMapper;
import com.hsr.ticket.mapper.SeatTypeMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 票价服务：里程计价 + 动态定价。
 *
 * <p><b>里程计价</b>：票价 = 实际乘坐区间里程 × 每公里单价 × 席别系数。
 * 北京→上海 与 北京→济南 里程不同，票价自然不同。
 *
 * <p><b>动态定价</b>：天数规则与时段规则各自择优，系数相乘并夹在上下限内。
 * 刚开售打折（早鸟）、临近发车涨价、冷门时段便宜。
 */
@Service
public class PricingService {

    private final HsrProperties props;
    private final SeatTypeMapper seatTypeMapper;
    private final PricingRuleMapper ruleMapper;

    public PricingService(HsrProperties props, SeatTypeMapper seatTypeMapper, PricingRuleMapper ruleMapper) {
        this.props = props;
        this.seatTypeMapper = seatTypeMapper;
        this.ruleMapper = ruleMapper;
    }

    /** 纯里程计价：不含动态定价。 */
    public BigDecimal basePrice(int distanceKm, BigDecimal seatTypeFactor) {
        BigDecimal km = BigDecimal.valueOf(Math.max(0, distanceKm));
        BigDecimal price = km.multiply(BigDecimal.valueOf(props.getPricing().getBasePricePerKm()))
                .multiply(seatTypeFactor);
        return price.setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 计算动态定价系数。
     *
     * @param travelDate 乘车日期
     * @param departTime 发车时刻（用于时段规则）
     * @return 系数与命中规则说明
     */
    public FactorResult dynamicFactor(LocalDate travelDate, LocalTime departTime) {
        long days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), travelDate);
        if (days < 0) {
            days = 0;
        }
        int hour = departTime == null ? 12 : departTime.getHour();

        List<PricingRule> rules = ruleMapper.findEnabled();
        List<String> applied = new ArrayList<>();

        BigDecimal factor = BigDecimal.ONE;

        // 1) 天数规则：hour 区间为 NULL 的规则
        PricingRule bestDays = null;
        for (PricingRule r : rules) {
            if (r.getHourMin() != null || r.getHourMax() != null) {
                continue;
            }
            if (days >= r.getDaysMin() && days <= r.getDaysMax()) {
                if (bestDays == null || r.getPriority() > bestDays.getPriority()) {
                    bestDays = r;
                }
            }
        }
        if (bestDays != null) {
            factor = factor.multiply(bestDays.getDiscount());
            applied.add(bestDays.getRuleName() + " ×" + bestDays.getDiscount().stripTrailingZeros().toPlainString());
        }

        // 2) 时段规则：hour 区间非 NULL 的规则（与天数规则相乘）
        PricingRule bestHour = null;
        for (PricingRule r : rules) {
            if (r.getHourMin() == null || r.getHourMax() == null) {
                continue;
            }
            if (days >= r.getDaysMin() && days <= r.getDaysMax()
                    && hour >= r.getHourMin() && hour <= r.getHourMax()) {
                if (bestHour == null || r.getPriority() > bestHour.getPriority()) {
                    bestHour = r;
                }
            }
        }
        if (bestHour != null) {
            factor = factor.multiply(bestHour.getDiscount());
            applied.add(bestHour.getRuleName() + " ×" + bestHour.getDiscount().stripTrailingZeros().toPlainString());
        }

        // 3) 夹在配置的上下限内，避免规则配错导致票价异常
        BigDecimal min = BigDecimal.valueOf(props.getPricing().getMinFactor());
        BigDecimal max = BigDecimal.valueOf(props.getPricing().getMaxFactor());
        if (factor.compareTo(min) < 0) {
            factor = min;
        }
        if (factor.compareTo(max) > 0) {
            factor = max;
        }
        factor = factor.setScale(3, RoundingMode.HALF_UP);
        return new FactorResult(factor, applied);
    }

    /**
     * 完整报价：里程价 × 动态系数。
     */
    public PriceDetail quote(int distanceKm, Long seatTypeId, LocalDate travelDate, LocalTime departTime) {
        SeatType seatType = seatTypeMapper.findById(seatTypeId);
        if (seatType == null) {
            throw new com.hsr.ticket.common.BizException("席别不存在：" + seatTypeId);
        }
        BigDecimal base = basePrice(distanceKm, seatType.getPriceFactor());
        FactorResult fr = dynamicFactor(travelDate, departTime);
        BigDecimal finalPrice = base.multiply(fr.factor()).setScale(1, RoundingMode.HALF_UP);

        PriceDetail detail = new PriceDetail();
        detail.setBasePrice(base);
        detail.setFactor(fr.factor());
        detail.setFinalPrice(finalPrice);
        detail.setAppliedRules(fr.rules());
        return detail;
    }

    /** 动态定价系数计算结果。 */
    public record FactorResult(BigDecimal factor, List<String> rules) {
    }
}