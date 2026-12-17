package com.hsr.ticket.dto;

import com.hsr.ticket.domain.OrderItem;
import com.hsr.ticket.domain.Payment;
import com.hsr.ticket.domain.RefundRecord;
import com.hsr.ticket.domain.Ticket;
import lombok.Data;

import java.util.List;

/**
 * 订单详情。
 */
@Data
public class OrderDetailResp {
    private OrderRow order;
    private List<OrderItem> items;
    private List<Ticket> tickets;
    private List<Payment> payments;
    private List<RefundRecord> refunds;
    /** 电子客票二维码载荷（仅取第一张票，便于前端直接展示） */
    private String qrPayload;
}