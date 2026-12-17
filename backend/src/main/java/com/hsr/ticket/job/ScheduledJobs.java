package com.hsr.ticket.job;

import com.hsr.ticket.mapper.TicketMapper;
import com.hsr.ticket.service.AntiBrushService;
import com.hsr.ticket.service.OrderService;
import com.hsr.ticket.service.WaitlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务。
 */
@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final OrderService orderService;
    private final WaitlistService waitlistService;
    private final TicketMapper ticketMapper;
    private final AntiBrushService antiBrushService;

    public ScheduledJobs(OrderService orderService, WaitlistService waitlistService,
                         TicketMapper ticketMapper, AntiBrushService antiBrushService) {
        this.orderService = orderService;
        this.waitlistService = waitlistService;
        this.ticketMapper = ticketMapper;
        this.antiBrushService = antiBrushService;
    }

    /** 每分钟：取消超时未支付订单，释放区间。 */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void cancelExpiredOrders() {
        try {
            int n = orderService.cancelExpiredOrders();
            if (n > 0) {
                log.info("已取消 {} 个超时未支付订单", n);
            }
        } catch (Exception e) {
            log.warn("取消超时订单任务异常：{}", e.getMessage());
        }
    }

    /** 每 2 分钟：候补过期处理 + 兜底匹配。 */
    @Scheduled(fixedDelay = 120_000, initialDelay = 45_000)
    public void waitlistJob() {
        try {
            int matched = waitlistService.scheduledMatch();
            if (matched > 0) {
                log.info("候补定时兑现 {} 张", matched);
            }
        } catch (Exception e) {
            log.warn("候补定时任务异常：{}", e.getMessage());
        }
    }

    /** 每小时：把已过乘车日期的车票置为已使用（模拟行程完成）。 */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 60_000)
    public void completeExpiredTickets() {
        try {
            ticketMapper.completeExpired();
        } catch (Exception e) {
            log.warn("车票状态更新异常：{}", e.getMessage());
        }
    }

    /** 每 5 分钟：清理防刷缓存。 */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void cleanupAntiBrush() {
        antiBrushService.cleanupCaptcha();
    }
}