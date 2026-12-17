package com.hsr.ticket.domain;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 候补购票队列。
 */
@Data
public class Waitlist {
    private Long id;
    private Long userId;
    private Long trainId;
    private LocalDate travelDate;
    private Integer fromSeq;
    private Integer toSeq;
    private Long fromStationId;
    private Long toStationId;
    private Long seatTypeId;
    private Long passengerId;
    private String passengerName;
    private String idCard;
    private Long queueNo;
    private String status;
    private LocalDateTime expireAt;
    private Long matchedOrderId;
    private LocalDateTime createdAt;
}