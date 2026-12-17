package com.hsr.ticket.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/**
 * 下单请求。
 *
 * @param trainId      车次
 * @param travelDate   乘车日期
 * @param fromSeq      上车站序
 * @param toSeq        下车站序
 * @param seatTypeId   席别
 * @param passengers   乘车人列表（一个乘车人一条）
 * @param captchaToken 被限流后使用的验证码凭证
 */
public record CreateOrderReq(
        @NotNull(message = "车次不能为空") Long trainId,
        @NotNull(message = "乘车日期不能为空") LocalDate travelDate,
        @NotNull(message = "上车站不能为空") Integer fromSeq,
        @NotNull(message = "下车站不能为空") Integer toSeq,
        @NotNull(message = "席别不能为空") Long seatTypeId,
        @NotEmpty(message = "至少选择一位乘车人") List<PassengerSpec> passengers,
        String captchaToken
) {

    /**
     * 乘车人：要么给 passengerId（从常用乘车人里选），要么直接给姓名+证件号。
     *
     * @param seatId 指定座位；为空则自动分座
     */
    public record PassengerSpec(
            Long passengerId,
            String name,
            String idCard,
            Long seatId,
            String seatPref
    ) {
    }
}