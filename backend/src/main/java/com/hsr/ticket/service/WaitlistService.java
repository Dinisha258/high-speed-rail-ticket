package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.domain.Passenger;
import com.hsr.ticket.domain.Seat;
import com.hsr.ticket.domain.Waitlist;
import com.hsr.ticket.dto.PriceDetail;
import com.hsr.ticket.dto.TrainScheduleRow;
import com.hsr.ticket.dto.WaitlistReq;
import com.hsr.ticket.dto.WaitlistRow;
import com.hsr.ticket.event.SeatReleasedEvent;
import com.hsr.ticket.mapper.PassengerMapper;
import com.hsr.ticket.mapper.TrainMapper;
import com.hsr.ticket.mapper.WaitlistMapper;
import com.hsr.ticket.util.TravelTimeUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 候补购票服务。
 *
 * <h3>工作方式</h3>
 * <ol>
 *   <li>用户登记候补，系统按登记顺序分配排队号；</li>
 *   <li>有人退票 / 取消 / 改签释放区间时，发布 {@link SeatReleasedEvent}；</li>
 *   <li>事件在事务<b>提交之后</b>触发匹配，按排队号顺序为候补人派票；</li>
 *   <li>到截止时间仍未兑现则自动过期。</li>
 * </ol>
 *
 * <p>用事件而不是直接调用，是为了避免「订单服务 → 候补服务 → 订单服务」的循环依赖。
 */
@Service
public class WaitlistService {

    private static final Logger log = LoggerFactory.getLogger(WaitlistService.class);

    private final WaitlistMapper waitlistMapper;
    private final PassengerMapper passengerMapper;
    private final TrainMapper trainMapper;
    private final SeatQueryService seatQueryService;
    private final PricingService pricingService;
    private final OrderService orderService;
    private final LogService logService;
    private final TransactionTemplate txTemplate;

    public WaitlistService(WaitlistMapper waitlistMapper, PassengerMapper passengerMapper,
                           TrainMapper trainMapper, SeatQueryService seatQueryService,
                           PricingService pricingService, OrderService orderService,
                           LogService logService, PlatformTransactionManager txManager) {
        this.waitlistMapper = waitlistMapper;
        this.passengerMapper = passengerMapper;
        this.trainMapper = trainMapper;
        this.seatQueryService = seatQueryService;
        this.pricingService = pricingService;
        this.orderService = orderService;
        this.logService = logService;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    // ==================================================================
    //  登记 / 查询 / 取消
    // ==================================================================

    public WaitlistRow create(WaitlistReq req) {
        Long userId = AuthContext.requireUserId();
        if (req.fromSeq() >= req.toSeq()) {
            throw new BizException("下车站必须在上车站之后");
        }
        if (req.travelDate().isBefore(java.time.LocalDate.now())) {
            throw new BizException("乘车日期不能早于今天");
        }

        TrainScheduleRow schedule = trainMapper.findSchedule(req.trainId(), req.fromSeq(), req.toSeq());
        if (schedule == null) {
            throw new BizException("车次区间不存在");
        }
        LocalDateTime departAt = TravelTimeUtil.departAt(req.travelDate(), schedule.getDepartTime(), 0);
        if (departAt.isBefore(LocalDateTime.now())) {
            throw new BizException("该车次已发车，无法候补");
        }

        Passenger passenger = passengerMapper.findById(req.passengerId());
        if (passenger == null || !passenger.getUserId().equals(userId)) {
            throw new BizException("乘车人不存在或不属于当前用户");
        }

        // 同一乘车人同一车次同一日期只允许一个候补
        List<Waitlist> waiting = waitlistMapper.findWaiting(req.trainId(), req.travelDate(), req.seatTypeId());
        for (Waitlist w : waiting) {
            if (w.getIdCard().equals(passenger.getIdCard())
                    && w.getFromSeq().equals(req.fromSeq())
                    && w.getToSeq().equals(req.toSeq())) {
                throw new BizException("该乘车人已在此区间候补，请勿重复登记");
            }
        }

        int available = seatQueryService.countAvailable(req.trainId(), req.travelDate(),
                req.fromSeq(), req.toSeq(), req.seatTypeId());

        // 截止时间：默认发车前 2 小时
        LocalDateTime expireAt = req.expireAt() != null ? req.expireAt() : departAt.minusHours(2);
        if (expireAt.isAfter(departAt)) {
            expireAt = departAt;
        }
        if (expireAt.isBefore(LocalDateTime.now())) {
            throw new BizException("候补截止时间不能早于当前时间");
        }

        Waitlist w = new Waitlist();
        w.setUserId(userId);
        w.setTrainId(req.trainId());
        w.setTravelDate(req.travelDate());
        w.setFromSeq(req.fromSeq());
        w.setToSeq(req.toSeq());
        w.setFromStationId(schedule.getFromStationId());
        w.setToStationId(schedule.getToStationId());
        w.setSeatTypeId(req.seatTypeId());
        w.setPassengerId(passenger.getId());
        w.setPassengerName(passenger.getName());
        w.setIdCard(passenger.getIdCard());
        w.setQueueNo(waitlistMapper.nextQueueNo(req.trainId(), req.travelDate(), req.seatTypeId()));
        w.setStatus("WAITING");
        w.setExpireAt(expireAt);
        waitlistMapper.insert(w);

        logService.record("WAITLIST_CREATE", String.valueOf(w.getId()),
                String.format("候补登记：%s %s %s→%s，排队号 %d，当前余票 %d",
                        schedule.getTrainNo(), req.travelDate(), schedule.getFromStationName(),
                        schedule.getToStationName(), w.getQueueNo(), available));

        return toRow(w);
    }

    public List<WaitlistRow> myList() {
        Long userId = AuthContext.requireUserId();
        return waitlistMapper.findRowsByUser(userId, 0, 100);
    }

    public void cancel(Long id) {
        Long userId = AuthContext.requireUserId();
        Waitlist w = waitlistMapper.findById(id);
        if (w == null || !w.getUserId().equals(userId)) {
            throw new BizException("候补记录不存在");
        }
        int rows = waitlistMapper.updateStatus(id, "WAITING", "CANCELLED", null);
        if (rows == 0) {
            throw new BizException("该候补已不是「候补中」状态，无法取消");
        }
        logService.record("WAITLIST_CANCEL", String.valueOf(id), "取消候补");
    }

    private WaitlistRow toRow(Waitlist w) {
        WaitlistRow row = new WaitlistRow();
        org.springframework.beans.BeanUtils.copyProperties(w, row);
        TrainScheduleRow s = trainMapper.findSchedule(w.getTrainId(), w.getFromSeq(), w.getToSeq());
        if (s != null) {
            row.setTrainNo(s.getTrainNo());
            row.setFromStationName(s.getFromStationName());
            row.setToStationName(s.getToStationName());
        }
        return row;
    }

    // ==================================================================
    //  派票（核心）
    // ==================================================================

    /**
     * 区间释放后触发候补派票。事务提交后才执行，避免读到未提交数据。
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSeatReleased(SeatReleasedEvent event) {
        try {
            int matched = match(event.trainId(), event.travelDate(), event.seatTypeId());
            if (matched > 0) {
                log.info("候补兑现 {} 张：train={}, date={}", matched, event.trainId(), event.travelDate());
            }
        } catch (Exception e) {
            log.warn("候补派票失败：{}", e.getMessage());
        }
    }

    /**
     * 按排队号顺序为该车次/日期/席别派票。
     *
     * @return 兑现数量
     */
    public int match(Long trainId, java.time.LocalDate travelDate, Long seatTypeId) {
        List<Waitlist> waiting = waitlistMapper.findWaiting(trainId, travelDate, seatTypeId);
        if (waiting.isEmpty()) {
            return 0;
        }
        TrainScheduleRow anySchedule = trainMapper.findSchedule(
                trainId, waiting.get(0).getFromSeq(), waiting.get(0).getToSeq());

        int matched = 0;
        for (Waitlist w : waiting) {
            Integer orderId = txTemplate.execute(status -> {
                // 该候补人的区间还有没有可用座位？
                Set<Long> used = new HashSet<>();
                Seat seat = seatQueryService.autoPick(trainId, travelDate, w.getFromSeq(), w.getToSeq(),
                        w.getSeatTypeId(), null, used);
                if (seat == null) {
                    return null;
                }
                TrainScheduleRow schedule = trainMapper.findSchedule(
                        trainId, w.getFromSeq(), w.getToSeq());
                if (schedule == null) {
                    return null;
                }
                PriceDetail price = pricingService.quote(schedule.getDistanceKm(), w.getSeatTypeId(),
                        travelDate, schedule.getDepartTime());
                Long newOrderId = orderService.createForWaitlist(w, seat, price);
                if (newOrderId == null) {
                    return null;
                }
                waitlistMapper.updateStatus(w.getId(), "WAITING", "MATCHED", newOrderId);
                return newOrderId.intValue();
            });
            if (orderId != null) {
                matched++;
            }
        }
        return matched;
    }

    /** 定期任务：批量过期 + 对所有待候补关键词再尝试一次匹配。 */
    public int scheduledMatch() {
        int expired = waitlistMapper.expireOverdue();
        if (expired > 0) {
            log.info("候补过期 {} 条", expired);
        }
        int matched = 0;
        for (java.util.Map<String, Object> key : waitlistMapper.findDistinctWaitingKeys()) {
            try {
                Long trainId = ((Number) key.get("trainId")).longValue();
                Object dateObj = key.get("travelDate");
                java.time.LocalDate date = dateObj instanceof java.sql.Date d
                        ? d.toLocalDate() : java.time.LocalDate.parse(String.valueOf(dateObj));
                Long seatTypeId = ((Number) key.get("seatTypeId")).longValue();
                matched += match(trainId, date, seatTypeId);
            } catch (Exception e) {
                log.warn("候补定时匹配失败：{}", e.getMessage());
            }
        }
        return matched;
    }

    /** 供管理端查看待候补数量。 */
    public int countWaiting() {
        return waitlistMapper.countWaiting();
    }
}