package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Payment {
    private Long id;
    private Long orderId;
    private String payNo;
    private BigDecimal amount;
    private String method;
    private String status;
    private LocalDateTime paidAt;
}