package com.hsr.ticket.dto;

import com.hsr.ticket.domain.TicketOrder;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 订单列表行：订单主体 + 车次/车站/席别名称。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OrderRow extends TicketOrder {
    private String trainNo;
    private String fromStationName;
    private String toStationName;
    private String seatTypeName;
    private String fromDepartTime;
    private String toArriveTime;
}