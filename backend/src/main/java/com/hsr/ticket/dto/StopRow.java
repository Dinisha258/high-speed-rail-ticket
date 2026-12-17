package com.hsr.ticket.dto;

import lombok.Data;

import java.time.LocalTime;

/**
 * 途经站展示行（含车站名）。
 */
@Data
public class StopRow {
    private Integer seq;
    private Long stationId;
    private String stationName;
    private String city;
    private LocalTime arriveTime;
    private LocalTime departTime;
    private Integer distanceKm;
    private Integer dayOffset;
}