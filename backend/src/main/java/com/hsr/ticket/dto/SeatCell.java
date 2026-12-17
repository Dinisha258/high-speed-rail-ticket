package com.hsr.ticket.dto;

import lombok.Data;

/**
 * 座位图单元格：某个座位在指定区间是否可用。
 */
@Data
public class SeatCell {
    private Long id;
    private Integer carriageNo;
    private String seatNo;
    private Long seatTypeId;
    private String position;
    private Boolean occupied;
}