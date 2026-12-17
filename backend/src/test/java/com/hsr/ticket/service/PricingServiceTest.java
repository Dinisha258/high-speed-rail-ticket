package com.hsr.ticket.service;

import com.hsr.ticket.config.HsrProperties;
import com.hsr.ticket.domain.PricingRule;
import com.hsr.ticket.domain.SeatType;
import com.hsr.ticket.dto.PriceDetail;
import com.hsr.ticket.mapper.PricingRuleMapper;
import com.hsr.ticket.mapper.SeatTypeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * 动态定价与里程计价测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("票价计算")
class PricingServiceTest {

    @Mock
    private PricingRuleMapper ruleMapper;

    @Mock
    private SeatTypeMapper seatTypeMapper;

    private PricingService service;

    @BeforeEach
    void setUp() {
        HsrProperties props = new HsrProperties();
        props.getPricing().setBasePricePerKm(0.46);
        props.getPricing().setMinFactor(0.70);
        props.getPricing().setMaxFactor(1.30);
        service = new PricingService(props, seatTypeMapper, ruleMapper);
    }

    private PricingRule rule(String name, int dMin, int dMax, Integer hMin, Integer hMax,
                             String discount, int priority) {
        PricingRule r = new PricingRule();
        r.setRuleName(name);
        r.setDaysMin(dMin);
        r.setDaysMax(dMax);
        r.setHourMin(hMin);
        r.setHourMax(hMax);
        r.setDiscount(new BigDecimal(discount));
        r.setPriority(priority);
        r.setEnabled(1);
        return r;
    }

    private List<PricingRule> standardRules() {
        return List.of(
                rule("早鸟特惠", 16, 365, null, null, "0.900", 10),
                rule("提前购票", 8, 15, null, null, "0.950", 10),
                rule("标准票价", 3, 7, null, null, "1.000", 10),
                rule("临近发车", 0, 2, null, null, "1.100", 10),
                rule("深夜冷门", 0, 365, 21, 23, "0.950", 5)
        );
    }

    @Test
    @DisplayName("里程计价：1318 公里二等座 = 1318 × 0.46 × 1.0")
    void basePriceByDistance() {
        BigDecimal price = service.basePrice(1318, BigDecimal.ONE);
        assertEquals(0, new BigDecimal("606.3").compareTo(price));
    }

    @Test
    @DisplayName("席别系数：一等座 1.6 倍、商务座 3 倍")
    void seatTypeFactorApplied() {
        assertEquals(0, new BigDecimal("970.0").compareTo(service.basePrice(1318, new BigDecimal("1.60"))));
        assertEquals(0, new BigDecimal("1818.8").compareTo(service.basePrice(1318, new BigDecimal("3.00"))));
    }

    @Test
    @DisplayName("按距发车天数分档：早鸟 0.9 / 提前 0.95 / 标准 1.0 / 临近 1.1")
    void factorByDaysBeforeDeparture() {
        when(ruleMapper.findEnabled()).thenReturn(standardRules());
        LocalDate today = LocalDate.now();

        assertEquals(0, new BigDecimal("0.900").compareTo(
                service.dynamicFactor(today.plusDays(20), LocalTime.of(10, 0)).factor()));
        assertEquals(0, new BigDecimal("0.950").compareTo(
                service.dynamicFactor(today.plusDays(10), LocalTime.of(10, 0)).factor()));
        assertEquals(0, new BigDecimal("1.000").compareTo(
                service.dynamicFactor(today.plusDays(5), LocalTime.of(10, 0)).factor()));
        assertEquals(0, new BigDecimal("1.100").compareTo(
                service.dynamicFactor(today.plusDays(1), LocalTime.of(10, 0)).factor()));
    }

    @Test
    @DisplayName("天数规则与时段规则相乘：标准 1.0 × 深夜 0.95 = 0.95")
    void dayRuleTimesHourRule() {
        when(ruleMapper.findEnabled()).thenReturn(standardRules());
        LocalDate date = LocalDate.now().plusDays(5);

        var result = service.dynamicFactor(date, LocalTime.of(22, 0));
        assertEquals(0, new BigDecimal("0.950").compareTo(result.factor()));
        assertEquals(2, result.rules().size());

        // 同一日期但白天发车，不命中时段规则
        var daytime = service.dynamicFactor(date, LocalTime.of(10, 0));
        assertEquals(0, new BigDecimal("1.000").compareTo(daytime.factor()));
        assertEquals(1, daytime.rules().size());
    }

    @Test
    @DisplayName("系数被夹在配置上下限内，防止规则配错")
    void factorIsClamped() {
        when(ruleMapper.findEnabled()).thenReturn(List.of(
                rule("疯狂折扣", 0, 365, null, null, "0.500", 10)
        ));
        var result = service.dynamicFactor(LocalDate.now().plusDays(3), LocalTime.of(10, 0));
        assertEquals(0, new BigDecimal("0.700").compareTo(result.factor()));
    }

    @Test
    @DisplayName("完整报价 = 里程价 × 动态系数")
    void quoteCombinesDistanceAndFactor() {
        when(ruleMapper.findEnabled()).thenReturn(standardRules());
        SeatType second = new SeatType();
        second.setId(1L);
        second.setCode("SECOND");
        second.setName("二等座");
        second.setPriceFactor(new BigDecimal("1.00"));
        when(seatTypeMapper.findById(1L)).thenReturn(second);

        PriceDetail detail = service.quote(1318, 1L, LocalDate.now().plusDays(5), LocalTime.of(10, 0));

        assertEquals(0, new BigDecimal("606.3").compareTo(detail.getBasePrice()));
        assertEquals(0, new BigDecimal("1.000").compareTo(detail.getFactor()));
        assertEquals(0, new BigDecimal("606.3").compareTo(detail.getFinalPrice()));
    }
}