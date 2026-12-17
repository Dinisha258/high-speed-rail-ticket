package com.hsr.ticket.bootstrap;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.dto.CreateOrderReq;
import com.hsr.ticket.dto.OrderDetailResp;
import com.hsr.ticket.mapper.OrderMapper;
import com.hsr.ticket.mapper.SeatTypeMapper;
import com.hsr.ticket.mapper.TrainMapper;
import com.hsr.ticket.service.AntiBrushService;
import com.hsr.ticket.service.OrderService;
import com.hsr.ticket.service.PricingService;
import com.hsr.ticket.service.SeatQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 演示数据播种器。
 *
 * <p>只在订单表为空时执行，用于生成一批「有说服力」的演示数据：
 * <ol>
 *   <li><b>区间复用</b>：京沪高铁 G1 上，同一个座位先后卖给北京南→济南西、
 *       济南西→南京南、南京南→上海虹桥 三位乘客；</li>
 *   <li><b>售罄场景</b>：把某天的商务座（仅 15 席）全部卖光，
 *       方便演示候补购票与退票自动派票；</li>
 *   <li><b>看板数据</b>：若干其他车次的订单，让运营看板有内容。</li>
 * </ol>
 */
@Component
@ConditionalOnProperty(name = "hsr.demo.seed", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final OrderMapper orderMapper;
    private final TrainMapper trainMapper;
    private final SeatTypeMapper seatTypeMapper;
    private final OrderService orderService;
    private final SeatQueryService seatQueryService;
    private final PricingService pricingService;

    public DemoDataSeeder(OrderMapper orderMapper, TrainMapper trainMapper,
                          SeatTypeMapper seatTypeMapper, OrderService orderService,
                          SeatQueryService seatQueryService, PricingService pricingService) {
        this.orderMapper = orderMapper;
        this.trainMapper = trainMapper;
        this.seatTypeMapper = seatTypeMapper;
        this.orderService = orderService;
        this.seatQueryService = seatQueryService;
        this.pricingService = pricingService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (orderMapper.countAll() > 0) {
                log.info("订单表已有数据，跳过演示数据播种");
                return;
            }
            seed();
        } catch (Exception e) {
            log.warn("演示数据播种失败（不影响系统使用）：{}", e.getMessage());
        } finally {
            AuthContext.clear();
            AntiBrushService.clearBypass();
        }
    }

    private void seed() {
        AntiBrushService.setBypass(true);
        AuthContext.set(new AuthContext.CurrentUser(2L, "zhangsan", "PASSENGER"));

        List<com.hsr.ticket.domain.SeatType> seatTypes = seatTypeMapper.findAll();
        Long second = seatTypes.stream().filter(s -> "SECOND".equals(s.getCode())).findFirst().orElseThrow().getId();
        Long first = seatTypes.stream().filter(s -> "FIRST".equals(s.getCode())).findFirst().orElseThrow().getId();
        Long business = seatTypes.stream().filter(s -> "BUSINESS".equals(s.getCode())).findFirst().orElseThrow().getId();

        int created = 0;

        // ---------- 场景一：同一座位三区间复用（G1 京沪高铁） ----------
        LocalDate d3 = LocalDate.now().plusDays(3);
        created += book(1L, d3, 0, 2, second, "张三", "330101199203041234", "区间复用演示 [北京南→济南西]");
        created += book(1L, d3, 2, 3, second, "李四", "330101199505061234", "区间复用演示 [济南西→南京南]");
        created += book(1L, d3, 3, 4, second, "王五", "330101199808081234", "区间复用演示 [南京南→上海虹桥]");
        created += book(1L, d3, 0, 4, first, "赵六", "330101199112121234", "全程一等座");

        // ---------- 场景二：某天商务座售罄（15 席） ----------
        LocalDate d5 = LocalDate.now().plusDays(5);
        for (int i = 0; i < 15; i++) {
            created += book(1L, d5, 0, 4, business,
                    "商务旅客" + (i + 1), String.format("33010119%02d%02d%04d", 80 + i, 1 + i % 12, 1000 + i),
                    "商务座售罄演示 #" + (i + 1));
        }

        // ---------- 场景三：其他车次，填充看板 ----------
        LocalDate d2 = LocalDate.now().plusDays(2);
        LocalDate d6 = LocalDate.now().plusDays(6);
        created += book(5L, d2, 0, 2, second, "孙七", "330101199303031234", "京广高铁中段");
        created += book(5L, d2, 2, 5, second, "周八", "330101199404041234", "京广高铁后段");
        created += book(8L, d6, 0, 3, second, "吴九", "330101199606061234", "沪昆高铁中段");
        created += book(14L, d2, 0, 3, second, "郑十", "330101199707071234", "沿海高铁");
        created += book(20L, d6, 0, 1, first, "钱十一", "330101199909091234", "西兰高铁");

        log.info("演示数据播种完成，共创建 {} 个订单", created);
    }

    private int book(Long trainId, LocalDate date, int fromSeq, int toSeq, Long seatTypeId,
                     String name, String idCard, String note) {
        try {
            CreateOrderReq req = new CreateOrderReq(
                    trainId, date, fromSeq, toSeq, seatTypeId,
                    List.of(new CreateOrderReq.PassengerSpec(null, name, idCard, null, null)),
                    null);
            OrderDetailResp resp = orderService.create(req);
            // 直接置为已支付，让演示数据更真实
            orderService.pay(resp.getOrder().getId(), "MOCK");
            return 1;
        } catch (Exception e) {
            log.debug("播种订单失败 [{}]：{}", note, e.getMessage());
            return 0;
        }
    }
}