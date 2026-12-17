package com.hsr.ticket.domain;

import lombok.Data;

/**
 * 物理座位：座位是资产，不绑定日期与区间。
 */
@Data
public class Seat {
    private Long id;
    private Long trainId;
    private Integer carriageNo;
    private String seatNo;
    private Long seatTypeId;
    private String position;
    private Integer version;
}