package com.hsr.ticket.event;

/**
 * 座位区间被释放事件（取消订单 / 退票 / 改签）。
 *
 * <p>用于解耦：订单侧只负责发布事件，候补侧监听并在事务提交后按序派票。
 */
public record SeatReleasedEvent(Long trainId, java.time.LocalDate travelDate, Long seatTypeId) {
}