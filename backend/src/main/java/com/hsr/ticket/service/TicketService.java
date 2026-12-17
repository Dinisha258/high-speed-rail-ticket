package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.config.HsrProperties;
import com.hsr.ticket.domain.OrderItem;
import com.hsr.ticket.domain.Ticket;
import com.hsr.ticket.domain.TicketOrder;
import com.hsr.ticket.dto.TicketRow;
import com.hsr.ticket.mapper.TicketMapper;
import com.hsr.ticket.util.BizNoUtil;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 车票服务：出票、电子客票签名、闸机核销。
 *
 * <p>电子客票防伪：用 HMAC-SHA256 对「票号 + 日期 + 座位 + 区间」签名，
 * 二维码里携带票号与签名。闸机端重新计算签名比对，签名不符即伪造。
 */
@Service
public class TicketService {

    private final TicketMapper ticketMapper;
    private final HsrProperties props;
    private final LogService logService;

    public TicketService(TicketMapper ticketMapper, HsrProperties props, LogService logService) {
        this.ticketMapper = ticketMapper;
        this.props = props;
        this.logService = logService;
    }

    /**
     * 出票：为一条订单明细生成车票并写入签名。
     */
    public Ticket issue(Long userId, TicketOrder order, OrderItem item) {
        Ticket ticket = new Ticket();
        ticket.setTicketNo(BizNoUtil.ticketNo());
        ticket.setOrderId(order.getId());
        ticket.setOrderItemId(item.getId());
        ticket.setUserId(userId);
        ticket.setTrainId(order.getTrainId());
        ticket.setTravelDate(order.getTravelDate());
        ticket.setSeatId(item.getSeatId());
        ticket.setStartSeq(item.getFromSeq());
        ticket.setEndSeq(item.getToSeq());
        ticket.setPassengerName(item.getPassengerName());
        ticket.setIdCard(item.getIdCard());
        ticket.setAmount(item.getPrice());
        ticket.setStatus("VALID");
        ticket.setQrSign(sign(ticket.getTicketNo(), order.getTravelDate(),
                item.getSeatId(), item.getFromSeq(), item.getToSeq()));
        ticketMapper.insert(ticket);
        return ticket;
    }

    /** 生成二维码载荷（JSON 字符串）。 */
    public String qrPayload(Ticket ticket, String fromStation, String toStation) {
        return String.format(
                "{\"t\":\"%s\",\"s\":\"%s\",\"d\":\"%s\",\"seat\":\"%s\",\"from\":\"%s\",\"to\":\"%s\"}",
                ticket.getTicketNo(), ticket.getQrSign(), ticket.getTravelDate(),
                ticket.getSeatId(), fromStation, toStation);
    }

    /** HMAC-SHA256 签名。 */
    public String sign(String ticketNo, LocalDate travelDate, Long seatId, Integer startSeq, Integer endSeq) {
        String payload = ticketNo + "|" + travelDate + "|" + seatId + "|" + startSeq + "|" + endSeq;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    props.getTicket().getSignSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("签名失败", e);
        }
    }

    /**
     * 闸机核销：验签 → 校验状态与日期 → 标记已检票。
     */
    public Map<String, Object> verifyAndCheckin(String ticketNo, String sign) {
        Ticket ticket = ticketMapper.findByNo(ticketNo);
        if (ticket == null) {
            throw new BizException("车票不存在");
        }
        // 1. 验签：用数据库中的票面信息重新计算，客户端必须提交与之匹配的签名
        String expected = sign(ticket.getTicketNo(), ticket.getTravelDate(),
                ticket.getSeatId(), ticket.getStartSeq(), ticket.getEndSeq());
        if (sign == null || sign.isBlank() || !expected.equals(sign)) {
            logService.record("GATE_VERIFY", ticketNo, "签名校验失败，疑似伪造车票", false);
            throw new BizException("车票签名无效，疑似伪造");
        }

        // 2. 状态校验
        if ("USED".equals(ticket.getStatus())) {
            throw new BizException("该车票已检票，请勿重复进站");
        }
        if (!"VALID".equals(ticket.getStatus())) {
            throw new BizException("车票状态异常：" + ticket.getStatus());
        }

        // 3. 日期校验：当天有效
        if (!LocalDate.now().equals(ticket.getTravelDate())) {
            throw new BizException("非乘车日期，无法检票（车票日期 "
                    + ticket.getTravelDate() + "）");
        }

        // 4. 核销（带守卫，防并发重复核销）
        int rows = ticketMapper.checkin(ticket.getId(), LocalDateTime.now());
        if (rows == 0) {
            throw new BizException("核销失败，车票可能已被使用");
        }
        logService.record("CHECKIN", ticketNo, "闸机核销成功：" + ticket.getPassengerName());
        return Map.of(
                "ticketNo", ticket.getTicketNo(),
                "passengerName", ticket.getPassengerName(),
                "seatId", ticket.getSeatId(),
                "travelDate", ticket.getTravelDate().toString(),
                "status", "USED",
                "message", "核销成功，祝您旅途愉快"
        );
    }

    public List<TicketRow> myTickets(int page, int size) {
        Long userId = AuthContext.requireUserId();
        List<TicketRow> rows = ticketMapper.findRowsByUser(userId, (page - 1) * size, size);
        rows.forEach(r -> r.setIdCard(com.hsr.ticket.util.MaskUtil.idCard(r.getIdCard())));
        return rows;
    }

    public long countMyTickets() {
        return ticketMapper.countByUser(AuthContext.requireUserId());
    }

    public TicketRow detail(Long id) {
        TicketRow row = ticketMapper.findRowById(id);
        if (row == null) {
            throw new BizException("车票不存在");
        }
        if (!row.getUserId().equals(AuthContext.requireUserId()) && !AuthContext.isAdmin()) {
            throw new BizException(403, "无权查看该车票");
        }
        return row;
    }

    public Ticket findById(Long id) {
        return ticketMapper.findById(id);
    }
}