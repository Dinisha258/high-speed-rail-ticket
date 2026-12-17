package com.hsr.ticket.dto;

import lombok.Data;

/**
 * 车次某席别的座位总数。
 */
@Data
public class SeatCount {
    private Long trainId;
    private Long seatTypeId;
    private Integer cnt;
}