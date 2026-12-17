package com.hsr.ticket.domain;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Passenger {
    private Long id;
    private Long userId;
    private String name;
    private String idCard;
    private String phone;
    private String passengerType;
    private String seatPref;
    private LocalDateTime createdAt;
}