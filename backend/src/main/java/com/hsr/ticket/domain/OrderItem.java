package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class OrderItem {
    private Long id;
    private Long orderId;
    private Long passengerId;
    private String passengerName;
    private String idCard;
    private Long seatId;
    private Integer carriageNo;
    private String seatNo;
    private Long seatTypeId;
    private Integer fromSeq;
    private Integer toSeq;
    private BigDecimal price;
}