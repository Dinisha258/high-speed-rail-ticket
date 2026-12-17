package com.hsr.ticket.dto;

import lombok.Data;

import java.util.List;

/**
 * 车票搜索结果的单条车次。
 */
@Data
public class TrainSearchItem {
    private Long trainId;
    private String trainNo;
    private String trainType;
    private Long fromStationId;
    private String fromStationName;
    private Integer fromSeq;
    private String departTime;
    private Long toStationId;
    private String toStationName;
    private Integer toSeq;
    private String arriveTime;
    /** 历时，如 5小时26分 */
    private String duration;
    private Integer distanceKm;
    /** 是否跨天到达 */
    private Boolean crossDay;
    private List<SeatOffer> seats;
}