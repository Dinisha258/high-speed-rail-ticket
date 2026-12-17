package com.hsr.ticket.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 候补购票请求。
 */
public record WaitlistReq(
        @NotNull(message = "车次不能为空") Long trainId,
        @NotNull(message = "乘车日期不能为空") LocalDate travelDate,
        @NotNull(message = "上车站序不能为空") Integer fromSeq,
        @NotNull(message = "下车站序不能为空") Integer toSeq,
        @NotNull(message = "席别不能为空") Long seatTypeId,
        @NotNull(message = "乘车人不能为空") Long passengerId,
        LocalDateTime expireAt
) {
}