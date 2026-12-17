package com.hsr.ticket.domain;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 座位区间占用记录 —— 区间复用的核心表。
 *
 * <p>同一座位同一天可以有多条，只要 [startSeq, endSeq) 互不重叠。
 */
@Data
public class SeatSegment {
    private Long id;
    private Long seatId;
    private Long trainId;
    private LocalDate travelDate;
    private Integer startSeq;
    private Integer endSeq;
    private Long orderId;
    private Long ticketId;
    private Long passengerId;
    private String status;
    private LocalDateTime createdAt;
}