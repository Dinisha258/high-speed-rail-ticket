package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.common.PageResult;
import com.hsr.ticket.common.SeatConflictException;
import com.hsr.ticket.config.HsrProperties;
import com.hsr.ticket.domain.*;
import com.hsr.ticket.dto.*;
import com.hsr.ticket.event.SeatReleasedEvent;
import com.hsr.ticket.mapper.*;
import com.hsr.ticket.util.BizNoUtil;
import com.hsr.ticket.util.MaskUtil;
import com.hsr.ticket.util.SegmentMath;
import com.hsr.ticket.util.TravelTimeUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 订单服务：下单、支付、取消、查询。
 *
 * <h3>防超卖与区间复用</h3>
 * <ol>
 *   <li>先按区间冲突判定挑选座位（区间级准入）；</li>
 *   <li>再对「座位 × 日期」库存锚点行执行 {@code INSERT IGNORE} + {@code SELECT ... FOR UPDATE}，
 *       保证该座位当天的下单被串行化；</li>
 *   <li>加锁后<b>复查</b>区间冲突（double check），有冲突则整单回滚并按新数据重试。</li>
 * </ol>
 *
 * <p>多个座位按 seatId 升序加锁，避免两个事务交叉加锁造成死锁。
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final int MAX_PASSENGERS = 5;
    private static final int MAX_RETRY = 3;

    private final TransactionTemplate txTemplate;
    private final ApplicationEventPublisher eventPublisher;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final SeatMapper seatMapper;
    private final SeatSegmentMapper segmentMapper;
    private final SeatInventoryMapper inventoryMapper;
    private final SeatTypeMapper seatTypeMapper;
    private final TrainMapper trainMapper;
    private final TicketMapper ticketMapper;
    private final PaymentMapper paymentMapper;
    private final RefundMapper refundMapper;
    private final PassengerMapper passengerMapper;

    private final PricingService pricingService;
    private final SeatQueryService seatQueryService;
    private final AntiBrushService antiBrushService;
    private final TicketService ticketService;
    private final LogService logService;
    private final HsrProperties props;

    public OrderService(PlatformTransactionManager txManager,
                        ApplicationEventPublisher eventPublisher,
                        OrderMapper orderMapper, OrderItemMapper orderItemMapper,
                        SeatMapper seatMapper, SeatSegmentMapper segmentMapper,
                        SeatInventoryMapper inventoryMapper, SeatTypeMapper seatTypeMapper,
                        TrainMapper trainMapper, TicketMapper ticketMapper,
                        PaymentMapper paymentMapper, RefundMapper refundMapper,
                        PassengerMapper passengerMapper, PricingService pricingService,
                        SeatQueryService seatQueryService, AntiBrushService antiBrushService,
                        TicketService ticketService, LogService logService, HsrProperties props) {
        this.txTemplate = new TransactionTemplate(txManager);
        this.eventPublisher = eventPublisher;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.seatMapper = seatMapper;
        this.segmentMapper = segmentMapper;
        this.inventoryMapper = inventoryMapper;
        this.seatTypeMapper = seatTypeMapper;
        this.trainMapper = trainMapper;
        this.ticketMapper = ticketMapper;
        this.paymentMapper = paymentMapper;
        this.refundMapper = refundMapper;
        this.passengerMapper = passengerMapper;
        this.pricingService = pricingService;
        this.seatQueryService = seatQueryService;
        this.antiBrushService = antiBrushService;
        this.ticketService = ticketService;
        this.logService = logService;
        this.props = props;
    }

    // ==================================================================
    //  下单
    // ==================================================================

    /**
     * 创建订单（含冲突重试）。
     */
    public OrderDetailResp create(CreateOrderReq req) {
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                return txTemplate.execute(status -> doCreate(req));
            } catch (SeatConflictException | org.springframework.dao.PessimisticLockingFailureException e) {
                // 区间冲突 / 死锁 / 锁等待超时 —— 整单回滚后用新的事务重试
                log.warn("下单冲突，第 {} 次重试：{}", attempt, e.getMessage());
                if (attempt == MAX_RETRY) {
                    throw new BizException("当前抢票人数较多，请稍后重试");
                }
            }
        }
        throw new BizException("下单失败，请重试");
    }

    private OrderDetailResp doCreate(CreateOrderReq req) {
        Long userId = AuthContext.requireUserId();

        // 1. 防刷限流
        antiBrushService.checkOrderAllowed(req.captchaToken());

        // 2. 参数校验
        if (req.fromSeq() >= req.toSeq()) {
            throw new BizException("下车站必须在上车站之后");
        }
        if (req.passengers() == null || req.passengers().isEmpty()) {
            throw new BizException("请至少选择一位乘车人");
        }
        if (req.passengers().size() > MAX_PASSENGERS) {
            throw new BizException("单笔订单最多 " + MAX_PASSENGERS + " 位乘车人");
        }

        TrainScheduleRow schedule = trainMapper.findSchedule(req.trainId(), req.fromSeq(), req.toSeq());
        if (schedule == null) {
            throw new BizException("车次或区间不存在");
        }

        LocalDate travelDate = req.travelDate();
        if (travelDate.isBefore(LocalDate.now())) {
            throw new BizException("乘车日期不能早于今天");
        }
        LocalDateTime departAt = TravelTimeUtil.departAt(travelDate, schedule.getDepartTime(), 0);
        if (departAt.isBefore(LocalDateTime.now())) {
            throw new BizException("该车次已发车，无法购票");
        }

        SeatType seatType = seatTypeMapper.findById(req.seatTypeId());
        if (seatType == null) {
            throw new BizException("席别不存在");
        }

        // 3. 解析乘车人 + 实名制校验（同证件同车次同日期限购一张）
        List<ResolvedPassenger> passengers = new ArrayList<>();
        Set<String> idCards = new HashSet<>();
        for (CreateOrderReq.PassengerSpec spec : req.passengers()) {
            ResolvedPassenger rp = resolvePassenger(spec, userId);
            if (!idCards.add(rp.idCard())) {
                throw new BizException("同一订单中不能重复添加乘车人：" + rp.name());
            }
            int active = orderItemMapper.countActiveByIdCard(rp.idCard(), req.trainId(), travelDate);
            if (active > 0) {
                throw new BizException("乘车人 " + rp.name() + " 在该车次该日期已有有效车票（实名制限购一张）");
            }
            passengers.add(rp);
        }

        // 4. 余票预检（快速失败，减少无谓加锁）
        int available = seatQueryService.countAvailable(req.trainId(), travelDate,
                req.fromSeq(), req.toSeq(), req.seatTypeId());
        if (available < passengers.size()) {
            throw new BizException(available == 0
                    ? "该区间已无余票，可尝试候补购票"
                    : "余票不足，当前仅剩 " + available + " 张");
        }

        // 5. 计价（里程价 × 动态系数，快照写入订单）
        PriceDetail price = pricingService.quote(schedule.getDistanceKm(), req.seatTypeId(),
                travelDate, schedule.getDepartTime());
        int count = passengers.size();
        BigDecimal baseAmount = price.getBasePrice().multiply(BigDecimal.valueOf(count));
        BigDecimal totalAmount = price.getFinalPrice().multiply(BigDecimal.valueOf(count));
        BigDecimal discountAmount = baseAmount.subtract(totalAmount);

        // 6. 建订单
        TicketOrder order = new TicketOrder();
        order.setOrderNo(BizNoUtil.orderNo());
        order.setUserId(userId);
        order.setTrainId(req.trainId());
        order.setTravelDate(travelDate);
        order.setFromStationId(schedule.getFromStationId());
        order.setToStationId(schedule.getToStationId());
        order.setFromSeq(req.fromSeq());
        order.setToSeq(req.toSeq());
        order.setSeatTypeId(req.seatTypeId());
        order.setPassengerCount(count);
        order.setBaseAmount(baseAmount);
        order.setDiscountAmount(discountAmount);
        order.setTotalAmount(totalAmount);
        order.setStatus("PENDING_PAY");
        order.setOrderType("NORMAL");
        order.setExpireAt(LocalDateTime.now().plusMinutes(props.getOrder().getPayTimeoutMinutes()));
        orderMapper.insert(order);

        // 7. 分座：先选座（不锁定），再统一按 seatId 升序加锁
        List<Seat> chosen = new ArrayList<>();
        Set<Long> usedSeatIds = new HashSet<>();
        for (ResolvedPassenger rp : passengers) {
            Seat seat;
            if (rp.seatId() != null) {
                seat = seatMapper.findById(rp.seatId());
                if (seat == null || !seat.getTrainId().equals(req.trainId())
                        || !seat.getSeatTypeId().equals(req.seatTypeId())) {
                    throw new BizException("所选座位无效");
                }
            } else {
                seat = seatQueryService.autoPick(req.trainId(), travelDate, req.fromSeq(), req.toSeq(),
                        req.seatTypeId(), rp.seatPref(), usedSeatIds);
                if (seat == null) {
                    throw new BizException("余票不足，无法自动分配座位");
                }
            }
            if (!usedSeatIds.add(seat.getId())) {
                throw new BizException("同一订单内不能重复占用同一个座位");
            }
            chosen.add(seat);
        }

        // 7.0 内存预检：用 SegmentMath 精确判断区间冲突，给出「该座位某段已被占用」的提示。
        //      显式选座的冲突直接报错（重试也没有意义）；自动分座的冲突交给外层重试换座。
        boolean explicitSeat = passengers.stream().anyMatch(p -> p.seatId() != null);
        for (Seat seat : chosen) {
            List<SeatSegment> existing = segmentMapper.findValidBySeat(seat.getId(), travelDate);
            for (SeatSegment seg : existing) {
                if (SegmentMath.overlaps(req.fromSeq(), req.toSeq(), seg.getStartSeq(), seg.getEndSeq())) {
                    String msg = String.format("座位 %d车%s 在站序 [%d, %d) 上已被占用，与该区间重叠",
                            seat.getCarriageNo(), seat.getSeatNo(), seg.getStartSeq(), seg.getEndSeq());
                    if (explicitSeat) {
                        throw new BizException(msg);
                    }
                    throw new SeatConflictException(msg);
                }
            }
        }

        // 7.1 升序加锁，避免死锁。lockRow 用 INSERT ... ON DUPLICATE KEY UPDATE 直接取排他锁。
        List<Seat> locked = new ArrayList<>(chosen);
        locked.sort(Comparator.comparing(Seat::getId));
        for (Seat seat : locked) {
            inventoryMapper.lockRow(seat.getId(), travelDate);
        }

        // 7.2 加锁后复查区间冲突（double check，必须用锁定读，否则读不到别的已提交事务）
        for (Seat seat : locked) {
            Long conflictId = segmentMapper.findConflictingId(
                    seat.getId(), travelDate, req.fromSeq(), req.toSeq());
            if (conflictId != null) {
                throw new SeatConflictException("座位 " + seat.getCarriageNo() + "车"
                        + seat.getSeatNo() + " 的区间已被占用");
            }
        }

        // 8. 写明细 + 占区间
        for (int i = 0; i < passengers.size(); i++) {
            ResolvedPassenger rp = passengers.get(i);
            Seat seat = chosen.get(i);

            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setPassengerId(rp.passengerId());
            item.setPassengerName(rp.name());
            item.setIdCard(rp.idCard());
            item.setSeatId(seat.getId());
            item.setCarriageNo(seat.getCarriageNo());
            item.setSeatNo(seat.getSeatNo());
            item.setSeatTypeId(req.seatTypeId());
            item.setFromSeq(req.fromSeq());
            item.setToSeq(req.toSeq());
            item.setPrice(price.getFinalPrice());
            orderItemMapper.insert(item);

            SeatSegment segment = new SeatSegment();
            segment.setSeatId(seat.getId());
            segment.setTrainId(req.trainId());
            segment.setTravelDate(travelDate);
            segment.setStartSeq(req.fromSeq());
            segment.setEndSeq(req.toSeq());
            segment.setOrderId(order.getId());
            segment.setPassengerId(rp.passengerId());
            segment.setStatus("VALID");
            segmentMapper.insert(segment);

            // 库存版本号 +1（乐观锁字段，供扩展使用）
            inventoryMapper.increaseVersion(seat.getId(), travelDate);
        }

        logService.record("ORDER_CREATE", order.getOrderNo(),
                String.format("下单成功：%s %s→%s %s ×%d，金额 %s",
                        schedule.getTrainNo(), schedule.getFromStationName(),
                        schedule.getToStationName(), travelDate, count, totalAmount));

        return buildDetail(order.getId());
    }

    private record ResolvedPassenger(Long passengerId, String name, String idCard,
                                     String seatPref, Long seatId) {
    }

    private ResolvedPassenger resolvePassenger(CreateOrderReq.PassengerSpec spec, Long userId) {
        if (spec.passengerId() != null) {
            Passenger p = passengerMapper.findById(spec.passengerId());
            if (p == null || !p.getUserId().equals(userId)) {
                throw new BizException("乘车人不存在或不属于当前用户");
            }
            return new ResolvedPassenger(p.getId(), p.getName(), p.getIdCard(),
                    spec.seatPref() != null ? spec.seatPref() : p.getSeatPref(), spec.seatId());
        }
        if (spec.name() == null || spec.name().isBlank()) {
            throw new BizException("乘车人姓名不能为空");
        }
        if (spec.idCard() == null || spec.idCard().length() < 8) {
            throw new BizException("乘车人证件号不合法");
        }
        return new ResolvedPassenger(null, spec.name(), spec.idCard(), spec.seatPref(), spec.seatId());
    }

    // ==================================================================
    //  支付 / 取消
    // ==================================================================

    /**
     * 支付订单：状态流转 + 出票。
     */
    public OrderDetailResp pay(Long orderId, String method) {
        return txTemplate.execute(status -> {
            TicketOrder order = requireOwnOrder(orderId);
            if (!"PENDING_PAY".equals(order.getStatus())) {
                throw new BizException("订单当前状态为 " + order.getStatus() + "，无法支付");
            }
            if (order.getExpireAt() != null && order.getExpireAt().isBefore(LocalDateTime.now())) {
                throw new BizException("订单已超时，请重新下单");
            }

            int rows = orderMapper.markPaid(order.getId(), LocalDateTime.now());
            if (rows == 0) {
                throw new BizException("订单状态已变更，请刷新后重试");
            }

            Payment payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setPayNo(BizNoUtil.payNo());
            payment.setAmount(order.getTotalAmount());
            payment.setMethod(method == null ? "MOCK" : method);
            payment.setStatus("SUCCESS");
            paymentMapper.insert(payment);

            // 出票
            List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());
            for (OrderItem item : items) {
                ticketService.issue(order.getUserId(), order, item);
            }

            logService.record("PAY", order.getOrderNo(),
                    "支付成功，金额 " + order.getTotalAmount() + "，出票 " + items.size() + " 张");
            return buildDetail(order.getId());
        });
    }

    /**
     * 取消订单（仅待支付）：释放占用的区间并通知候补。
     */
    public void cancel(Long orderId) {
        txTemplate.executeWithoutResult(status -> {
            TicketOrder order = requireOwnOrder(orderId);
            if (!"PENDING_PAY".equals(order.getStatus())) {
                throw new BizException("只有待支付订单可以取消");
            }
            int rows = orderMapper.updateStatus(order.getId(), "PENDING_PAY", "CANCELLED");
            if (rows == 0) {
                throw new BizException("订单状态已变更，请刷新后重试");
            }
            segmentMapper.updateStatusByOrder(order.getId(), "CANCELLED");
            logService.record("ORDER_CANCEL", order.getOrderNo(), "取消订单，释放区间");
            eventPublisher.publishEvent(new SeatReleasedEvent(order.getTrainId(),
                    order.getTravelDate(), order.getSeatTypeId()));
        });
    }

    /** 定时任务：批量取消超时未支付订单。 */
    public int cancelExpiredOrders() {
        List<Long> ids = orderMapper.findExpiredIds(200);
        int count = 0;
        for (Long id : ids) {
            try {
                txTemplate.executeWithoutResult(status -> {
                    TicketOrder order = orderMapper.findById(id);
                    if (order == null || !"PENDING_PAY".equals(order.getStatus())) {
                        return;
                    }
                    if (orderMapper.updateStatus(id, "PENDING_PAY", "CANCELLED") > 0) {
                        segmentMapper.updateStatusByOrder(id, "CANCELLED");
                        eventPublisher.publishEvent(new SeatReleasedEvent(order.getTrainId(),
                                order.getTravelDate(), order.getSeatTypeId()));
                    }
                });
                count++;
            } catch (Exception e) {
                log.warn("取消超时订单 {} 失败：{}", id, e.getMessage());
            }
        }
        return count;
    }

    // ==================================================================
    //  查询
    // ==================================================================

    public PageResult<OrderRow> list(int page, int size, String status,
                                     LocalDate startDate, LocalDate endDate, String keyword) {
        Long userId = AuthContext.isAdmin() ? null : AuthContext.requireUserId();
        long total = orderMapper.countPage(userId, status, startDate, endDate, keyword);
        List<OrderRow> rows = orderMapper.findPage(userId, status, startDate, endDate, keyword,
                (page - 1) * size, size);
        return PageResult.of(total, page, size, rows);
    }

    public OrderDetailResp detail(Long orderId) {
        TicketOrder order = orderMapper.findById(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (!order.getUserId().equals(AuthContext.requireUserId()) && !AuthContext.isAdmin()) {
            throw new BizException(403, "无权查看该订单");
        }
        return buildDetail(orderId);
    }

    public OrderDetailResp buildDetail(Long orderId) {
        OrderRow row = orderMapper.findRowById(orderId);
        OrderDetailResp resp = new OrderDetailResp();
        resp.setOrder(row);
        resp.setItems(orderItemMapper.findByOrderId(orderId));
        resp.setTickets(ticketMapper.findByOrderId(orderId));
        resp.setPayments(paymentMapper.findByOrderId(orderId));
        resp.setRefunds(refundMapper.findByOrderId(orderId));

        resp.getItems().forEach(i -> i.setIdCard(MaskUtil.idCard(i.getIdCard())));
        resp.getTickets().forEach(t -> t.setIdCard(MaskUtil.idCard(t.getIdCard())));

        if (!resp.getTickets().isEmpty() && row != null) {
            Ticket first = resp.getTickets().get(0);
            resp.setQrPayload(ticketService.qrPayload(first,
                    row.getFromStationName(), row.getToStationName()));
        }
        return resp;
    }

    /** 校验订单归属。 */
    public TicketOrder requireOwnOrder(Long orderId) {
        TicketOrder order = orderMapper.findById(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (!order.getUserId().equals(AuthContext.requireUserId()) && !AuthContext.isAdmin()) {
            throw new BizException(403, "无权操作该订单");
        }
        return order;
    }

    // ==================================================================
    //  候补兑现：系统自动建单
    // ==================================================================

    /**
     * 候补兑现：直接生成已支付订单并出票。
     *
     * @return 新订单 id，失败返回 null
     */
    public Long createForWaitlist(Waitlist wl, Seat seat, PriceDetail price) {
        try {
            return txTemplate.execute(status -> {
                TrainScheduleRow schedule = trainMapper.findSchedule(
                        wl.getTrainId(), wl.getFromSeq(), wl.getToSeq());
                if (schedule == null) {
                    return null;
                }

                TicketOrder order = new TicketOrder();
                order.setOrderNo(BizNoUtil.orderNo());
                order.setUserId(wl.getUserId());
                order.setTrainId(wl.getTrainId());
                order.setTravelDate(wl.getTravelDate());
                order.setFromStationId(wl.getFromStationId());
                order.setToStationId(wl.getToStationId());
                order.setFromSeq(wl.getFromSeq());
                order.setToSeq(wl.getToSeq());
                order.setSeatTypeId(wl.getSeatTypeId());
                order.setPassengerCount(1);
                order.setBaseAmount(price.getBasePrice());
                order.setDiscountAmount(price.getBasePrice().subtract(price.getFinalPrice()));
                order.setTotalAmount(price.getFinalPrice());
                order.setStatus("PAID");
                order.setOrderType("WAITLIST");
                order.setPaidAt(LocalDateTime.now());
                orderMapper.insert(order);

                // 加锁并复查（锁定读，保证读到最新已提交数据）
                inventoryMapper.lockRow(seat.getId(), wl.getTravelDate());
                if (segmentMapper.findConflictingId(seat.getId(), wl.getTravelDate(),
                        wl.getFromSeq(), wl.getToSeq()) != null) {
                    throw new SeatConflictException("候补派票座位冲突");
                }

                OrderItem item = new OrderItem();
                item.setOrderId(order.getId());
                item.setPassengerId(wl.getPassengerId());
                item.setPassengerName(wl.getPassengerName());
                item.setIdCard(wl.getIdCard());
                item.setSeatId(seat.getId());
                item.setCarriageNo(seat.getCarriageNo());
                item.setSeatNo(seat.getSeatNo());
                item.setSeatTypeId(wl.getSeatTypeId());
                item.setFromSeq(wl.getFromSeq());
                item.setToSeq(wl.getToSeq());
                item.setPrice(price.getFinalPrice());
                orderItemMapper.insert(item);

                SeatSegment segment = new SeatSegment();
                segment.setSeatId(seat.getId());
                segment.setTrainId(wl.getTrainId());
                segment.setTravelDate(wl.getTravelDate());
                segment.setStartSeq(wl.getFromSeq());
                segment.setEndSeq(wl.getToSeq());
                segment.setOrderId(order.getId());
                segment.setPassengerId(wl.getPassengerId());
                segment.setStatus("VALID");
                segmentMapper.insert(segment);

                Payment payment = new Payment();
                payment.setOrderId(order.getId());
                payment.setPayNo(BizNoUtil.payNo());
                payment.setAmount(order.getTotalAmount());
                payment.setMethod("WAITLIST_AUTO");
                payment.setStatus("SUCCESS");
                paymentMapper.insert(payment);

                ticketService.issue(order.getUserId(), order, item);

                logService.record("WAITLIST_MATCH", order.getOrderNo(),
                        "候补兑现成功：" + wl.getPassengerName() + "，排队号 " + wl.getQueueNo());
                return order.getId();
            });
        } catch (SeatConflictException e) {
            log.debug("候补派票冲突：{}", e.getMessage());
            return null;
        }
    }

    /** 供候补侧读取席别单价。 */
    public PricingService pricing() {
        return pricingService;
    }
}