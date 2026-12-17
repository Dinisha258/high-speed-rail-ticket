package com.hsr.ticket.domain;

import lombok.Data;

@Data
public class Train {
    private Long id;
    private String trainNo;
    private String trainType;
    private Long startStationId;
    private Long endStationId;
    private Integer status;
}