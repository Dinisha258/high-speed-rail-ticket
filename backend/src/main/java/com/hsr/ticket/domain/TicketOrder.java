package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class TicketOrder {
    private Long id;
    private String orderNo;
    private Long userId;
    private Long trainId;
    private LocalDate travelDate;
    private Long fromStationId;
    private Long toStationId;
    private Integer fromSeq;
    private Integer toSeq;
    private Long seatTypeId;
    private Integer passengerCount;
    private BigDecimal baseAmount;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private String status;
    private String orderType;
    private Long originOrderId;
    private LocalDateTime expireAt;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}