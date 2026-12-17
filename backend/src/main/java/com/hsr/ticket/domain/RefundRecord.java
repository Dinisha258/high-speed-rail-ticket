package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class RefundRecord {
    private Long id;
    private Long orderId;
    private Long userId;
    private BigDecimal amount;
    private BigDecimal fee;
    private BigDecimal refundAmount;
    private BigDecimal feeRate;
    private Integer hoursBefore;
    private Integer ticketCount;
    private LocalDateTime createdAt;
}