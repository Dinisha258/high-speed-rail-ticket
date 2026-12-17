package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.common.SeatConflictException;
import com.hsr.ticket.domain.*;
import com.hsr.ticket.dto.ChangeOrderReq;
import com.hsr.ticket.dto.OrderDetailResp;
import com.hsr.ticket.dto.PriceDetail;
import com.hsr.ticket.dto.TrainScheduleRow;
import com.hsr.ticket.event.SeatReleasedEvent;
import com.hsr.ticket.mapper.*;
import com.hsr.ticket.util.BizNoUtil;
import com.hsr.ticket.util.RefundPolicy;
import com.hsr.ticket.util.TravelTimeUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 退票与改签服务。
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    private final TransactionTemplate txTemplate;
    private final ApplicationEventPublisher eventPublisher;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final SeatMapper seatMapper;
    private final SeatSegmentMapper segmentMapper;
    private final SeatInventoryMapper inventoryMapper;
    private final TicketMapper ticketMapper;
    private final RefundMapper refundMapper;
    private final PaymentMapper paymentMapper;
    private final TrainMapper trainMapper;
    private final PricingService pricingService;
    private final SeatQueryService seatQueryService;
    private final OrderService orderService;
    private final TicketService ticketService;
    private final LogService logService;

    public RefundService(PlatformTransactionManager txManager,
                         ApplicationEventPublisher eventPublisher,
                         OrderMapper orderMapper, OrderItemMapper orderItemMapper,
                         SeatMapper seatMapper, SeatSegmentMapper segmentMapper,
                         SeatInventoryMapper inventoryMapper, TicketMapper ticketMapper,
                         RefundMapper refundMapper, PaymentMapper paymentMapper,
                         TrainMapper trainMapper, PricingService pricingService,
                         SeatQueryService seatQueryService, OrderService orderService,
                         TicketService ticketService, LogService logService) {
        this.txTemplate = new TransactionTemplate(txManager);
        this.eventPublisher = eventPublisher;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.seatMapper = seatMapper;
        this.segmentMapper = segmentMapper;
        this.inventoryMapper = inventoryMapper;
        this.ticketMapper = ticketMapper;
        this.refundMapper = refundMapper;
        this.paymentMapper = paymentMapper;
        this.trainMapper = trainMapper;
        this.pricingService = pricingService;
        this.seatQueryService = seatQueryService;
        this.orderService = orderService;
        this.ticketService = ticketService;
        this.logService = logService;
    }

    // ==================================================================
    //  退票
    // ==================================================================

    /**
     * 退票：按分档费率扣手续费，释放区间并触发候补。
     */
    public Map<String, Object> refund(Long orderId) {
        return txTemplate.execute(status -> {
            TicketOrder order = orderService.requireOwnOrder(orderId);
            if (!"PAID".equals(order.getStatus())) {
                throw new BizException("只有已支付订单可以退票，当前状态：" + order.getStatus());
            }

            TrainScheduleRow schedule = trainMapper.findSchedule(
                    order.getTrainId(), order.getFromSeq(), order.getToSeq());
            if (schedule == null) {
                throw new BizException("车次信息异常，无法退票");
            }
            LocalDateTime departAt = TravelTimeUtil.departAt(
                    order.getTravelDate(), schedule.getDepartTime(), 0);
            long hours = TravelTimeUtil.hoursUntil(departAt, LocalDateTime.now());
            if (!RefundPolicy.canRefund(hours)) {
                throw new BizException("列车已发车，无法退票");
            }

            BigDecimal amount = order.getTotalAmount();
            BigDecimal fee = RefundPolicy.fee(amount, hours);
            BigDecimal refundAmount = RefundPolicy.refundAmount(amount, hours);
            BigDecimal rate = RefundPolicy.feeRate(hours);

            int rows = orderMapper.updateStatus(order.getId(), "PAID", "REFUNDED");
            if (rows == 0) {
                throw new BizException("订单状态已变更，请刷新后重试");
            }
            segmentMapper.updateStatusByOrder(order.getId(), "REFUNDED");
            ticketMapper.updateStatusByOrder(order.getId(), "REFUNDED");

            RefundRecord record = new RefundRecord();
            record.setOrderId(order.getId());
            record.setUserId(order.getUserId());
            record.setAmount(amount);
            record.setFee(fee);
            record.setRefundAmount(refundAmount);
            record.setFeeRate(rate);
            record.setHoursBefore((int) hours);
            record.setTicketCount(order.getPassengerCount());
            refundMapper.insert(record);

            logService.record("REFUND", order.getOrderNo(),
                    String.format("退票成功：距发车 %d 小时，费率 %s，手续费 %s，退款 %s",
                            hours, rate, fee, refundAmount));

            eventPublisher.publishEvent(new SeatReleasedEvent(order.getTrainId(),
                    order.getTravelDate(), order.getSeatTypeId()));

            return Map.of(
                    "orderNo", order.getOrderNo(),
                    "amount", amount,
                    "feeRate", rate,
                    "fee", fee,
                    "refundAmount", refundAmount,
                    "hoursBefore", hours,
                    "message", "退票成功，退款 " + refundAmount + " 元将于 1-3 个工作日到账"
            );
        });
    }

    // ==================================================================
    //  改签
    // ==================================================================

    /**
     * 改签：生成新订单并占用新区间，原订单标记为已改签，差价多退少补。
     */
    public OrderDetailResp change(ChangeOrderReq req) {
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return txTemplate.execute(status -> doChange(req));
            } catch (SeatConflictException | org.springframework.dao.PessimisticLockingFailureException e) {
                log.warn("改签冲突，第 {} 次重试：{}", attempt, e.getMessage());
                if (attempt == 3) {
                    throw new BizException("目标座位刚被抢占，请刷新后重试");
                }
            }
        }
        throw new BizException("改签失败，请重试");
    }

    private OrderDetailResp doChange(ChangeOrderReq req) {
        Long userId = AuthContext.requireUserId();
        TicketOrder old = orderService.requireOwnOrder(req.orderId());
        if (!"PAID".equals(old.getStatus())) {
            throw new BizException("只有已支付订单可以改签");
        }
        if (req.newFromSeq() >= req.newToSeq()) {
            throw new BizException("下车站必须在上车站之后");
        }

        TrainScheduleRow schedule = trainMapper.findSchedule(
                req.newTrainId(), req.newFromSeq(), req.newToSeq());
        if (schedule == null) {
            throw new BizException("目标车次区间不存在");
        }
        LocalDateTime departAt = TravelTimeUtil.departAt(
                req.newTravelDate(), schedule.getDepartTime(), 0);
        if (departAt.isBefore(LocalDateTime.now())) {
            throw new BizException("目标车次已发车，无法改签");
        }

        List<OrderItem> oldItems = orderItemMapper.findByOrderId(old.getId());
        if (oldItems.isEmpty()) {
            throw new BizException("原订单没有乘车人信息");
        }

        // 1. 分配新座位
        List<Seat> chosen = new ArrayList<>();
        Set<Long> used = new HashSet<>();
        for (OrderItem item : oldItems) {
            Seat seat = seatQueryService.autoPick(req.newTrainId(), req.newTravelDate(),
                    req.newFromSeq(), req.newToSeq(), req.newSeatTypeId(), null, used);
            if (seat == null) {
                throw new BizException("目标车次余票不足，无法改签");
            }
            used.add(seat.getId());
            chosen.add(seat);
        }

        // 2. 升序加锁
        List<Seat> locked = new ArrayList<>(chosen);
        locked.sort(Comparator.comparing(Seat::getId));
        for (Seat seat : locked) {
            inventoryMapper.lockRow(seat.getId(), req.newTravelDate());
        }
        for (Seat seat : locked) {
            if (segmentMapper.findConflictingId(seat.getId(), req.newTravelDate(),
                    req.newFromSeq(), req.newToSeq()) != null) {
                throw new SeatConflictException("座位的目标区间已被占用");
            }
        }

        // 3. 计价
        PriceDetail price = pricingService.quote(schedule.getDistanceKm(), req.newSeatTypeId(),
                req.newTravelDate(), schedule.getDepartTime());
        int count = oldItems.size();
        BigDecimal newBase = price.getBasePrice().multiply(BigDecimal.valueOf(count));
        BigDecimal newTotal = price.getFinalPrice().multiply(BigDecimal.valueOf(count));
        BigDecimal oldTotal = old.getTotalAmount();
        BigDecimal diff = newTotal.subtract(oldTotal);

        // 4. 释放原订单：区间与车票置为 CHANGED
        int rows = orderMapper.updateStatus(old.getId(), "PAID", "CHANGED");
        if (rows == 0) {
            throw new BizException("订单状态已变更，请刷新后重试");
        }
        segmentMapper.updateStatusByOrder(old.getId(), "CHANGED");
        ticketMapper.updateStatusByOrder(old.getId(), "CHANGED");

        // 5. 建新订单
        TicketOrder order = new TicketOrder();
        order.setOrderNo(BizNoUtil.orderNo());
        order.setUserId(userId);
        order.setTrainId(req.newTrainId());
        order.setTravelDate(req.newTravelDate());
        order.setFromStationId(schedule.getFromStationId());
        order.setToStationId(schedule.getToStationId());
        order.setFromSeq(req.newFromSeq());
        order.setToSeq(req.newToSeq());
        order.setSeatTypeId(req.newSeatTypeId());
        order.setPassengerCount(count);
        order.setBaseAmount(newBase);
        order.setDiscountAmount(newBase.subtract(newTotal));
        order.setTotalAmount(newTotal);
        order.setStatus("PAID");
        order.setOrderType("CHANGED");
        order.setOriginOrderId(old.getId());
        order.setPaidAt(LocalDateTime.now());
        orderMapper.insert(order);

        // 6. 新明细 + 新区间 + 新车票
        for (int i = 0; i < oldItems.size(); i++) {
            OrderItem oldItem = oldItems.get(i);
            Seat seat = chosen.get(i);

            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setPassengerId(oldItem.getPassengerId());
            item.setPassengerName(oldItem.getPassengerName());
            item.setIdCard(oldItem.getIdCard());
            item.setSeatId(seat.getId());
            item.setCarriageNo(seat.getCarriageNo());
            item.setSeatNo(seat.getSeatNo());
            item.setSeatTypeId(req.newSeatTypeId());
            item.setFromSeq(req.newFromSeq());
            item.setToSeq(req.newToSeq());
            item.setPrice(price.getFinalPrice());
            orderItemMapper.insert(item);

            SeatSegment segment = new SeatSegment();
            segment.setSeatId(seat.getId());
            segment.setTrainId(req.newTrainId());
            segment.setTravelDate(req.newTravelDate());
            segment.setStartSeq(req.newFromSeq());
            segment.setEndSeq(req.newToSeq());
            segment.setOrderId(order.getId());
            segment.setPassengerId(oldItem.getPassengerId());
            segment.setStatus("VALID");
            segmentMapper.insert(segment);

            inventoryMapper.increaseVersion(seat.getId(), req.newTravelDate());
            ticketService.issue(userId, order, item);
        }

        // 7. 差价多退少补
        if (diff.compareTo(BigDecimal.ZERO) > 0) {
            Payment payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setPayNo(BizNoUtil.payNo());
            payment.setAmount(diff);
            payment.setMethod("CHANGE_SUPPLEMENT");
            payment.setStatus("SUCCESS");
            paymentMapper.insert(payment);
        } else if (diff.compareTo(BigDecimal.ZERO) < 0) {
            RefundRecord record = new RefundRecord();
            record.setOrderId(order.getId());
            record.setUserId(userId);
            record.setAmount(oldTotal);
            record.setFee(BigDecimal.ZERO);
            record.setRefundAmount(diff.negate().setScale(2, java.math.RoundingMode.HALF_UP));
            record.setFeeRate(new BigDecimal("0.00"));
            record.setHoursBefore(0);
            record.setTicketCount(count);
            refundMapper.insert(record);
        }

        logService.record("CHANGE", order.getOrderNo(),
                String.format("改签成功：原订单 %s → 新车次 %s %s，差价 %s",
                        old.getOrderNo(), schedule.getTrainNo(), req.newTravelDate(), diff));

        eventPublisher.publishEvent(new SeatReleasedEvent(old.getTrainId(),
                old.getTravelDate(), old.getSeatTypeId()));

        return orderService.buildDetail(order.getId());
    }
}