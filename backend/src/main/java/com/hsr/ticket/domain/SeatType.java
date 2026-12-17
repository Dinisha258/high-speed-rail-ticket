package com.hsr.ticket.domain;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SeatType {
    private Long id;
    private String code;
    private String name;
    private BigDecimal priceFactor;
    private Integer sortNo;
}