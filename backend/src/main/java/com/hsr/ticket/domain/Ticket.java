package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class Ticket {
    private Long id;
    private String ticketNo;
    private Long orderId;
    private Long orderItemId;
    private Long userId;
    private Long trainId;
    private LocalDate travelDate;
    private Long seatId;
    private Integer startSeq;
    private Integer endSeq;
    private String passengerName;
    private String idCard;
    private BigDecimal amount;
    private String status;
    private String qrSign;
    private LocalDateTime checkedAt;
    private LocalDateTime createdAt;
}