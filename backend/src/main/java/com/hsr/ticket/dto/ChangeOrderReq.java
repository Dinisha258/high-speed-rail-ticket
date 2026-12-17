package com.hsr.ticket.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * 改签请求：改到另一车次/日期/区间/席别。
 */
public record ChangeOrderReq(
        @NotNull(message = "订单号不能为空") Long orderId,
        @NotNull(message = "新车次不能为空") Long newTrainId,
        @NotNull(message = "新乘车日期不能为空") LocalDate newTravelDate,
        @NotNull(message = "新上车站序不能为空") Integer newFromSeq,
        @NotNull(message = "新下车站序不能为空") Integer newToSeq,
        @NotNull(message = "新席别不能为空") Long newSeatTypeId
) {
}