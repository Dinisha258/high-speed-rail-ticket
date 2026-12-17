package com.hsr.ticket.dto;

import com.hsr.ticket.domain.Waitlist;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 候补展示行。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WaitlistRow extends Waitlist {
    private String trainNo;
    private String fromStationName;
    private String toStationName;
    private String seatTypeName;
}