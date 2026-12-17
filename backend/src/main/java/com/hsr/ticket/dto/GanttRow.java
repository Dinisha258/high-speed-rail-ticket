package com.hsr.ticket.dto;

import lombok.Data;

/**
 * 甘特图数据行：某座位在某个区间被某订单占用。
 */
@Data
public class GanttRow {
    private Long seatId;
    private Integer carriageNo;
    private String seatNo;
    private Long seatTypeId;
    private Integer startSeq;
    private Integer endSeq;
    private String orderNo;
    private String passengerName;
    private String status;
}