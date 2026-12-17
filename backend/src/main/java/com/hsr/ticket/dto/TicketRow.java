package com.hsr.ticket.dto;

import com.hsr.ticket.domain.Ticket;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 车票展示行：车票 + 车次/车站/席别名称。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TicketRow extends Ticket {
    private String trainNo;
    private String fromStationName;
    private String toStationName;
    private String seatTypeName;
    private Integer carriageNo;
    private String seatNo;
}