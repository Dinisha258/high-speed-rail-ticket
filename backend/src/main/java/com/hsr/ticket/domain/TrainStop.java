package com.hsr.ticket.domain;

import lombok.Data;

import java.time.LocalTime;

/**
 * 车次途经站。seq 是站序，区间运算的基础。
 */
@Data
public class TrainStop {
    private Long id;
    private Long trainId;
    private Integer seq;
    private Long stationId;
    private LocalTime arriveTime;
    private LocalTime departTime;
    private Integer distanceKm;
    private Integer dayOffset;
}