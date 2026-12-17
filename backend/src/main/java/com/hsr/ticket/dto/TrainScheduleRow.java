package com.hsr.ticket.dto;

import lombok.Data;

import java.time.LocalTime;

/**
 * 车次查询结果行（车次 + 上下车站序 + 时刻 + 里程）。
 */
@Data
public class TrainScheduleRow {
    private Long trainId;
    private String trainNo;
    private String trainType;
    private Long fromStationId;
    private String fromStationName;
    private Integer fromSeq;
    private LocalTime departTime;
    private Long toStationId;
    private String toStationName;
    private Integer toSeq;
    private LocalTime arriveTime;
    private Integer distanceKm;
}