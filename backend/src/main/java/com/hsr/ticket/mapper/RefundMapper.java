package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.RefundRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface RefundMapper {

    @Insert("""
            INSERT INTO refund_record (order_id, user_id, amount, fee, refund_amount, fee_rate,
                                       hours_before, ticket_count)
            VALUES (#{orderId}, #{userId}, #{amount}, #{fee}, #{refundAmount}, #{feeRate},
                    #{hoursBefore}, #{ticketCount})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RefundRecord record);

    @Select("SELECT * FROM refund_record WHERE order_id = #{orderId} ORDER BY id DESC")
    List<RefundRecord> findByOrderId(Long orderId);

    @Select("SELECT IFNULL(SUM(refund_amount), 0) FROM refund_record WHERE DATE(created_at) = CURDATE()")
    BigDecimal sumTodayRefund();

    @Select("SELECT IFNULL(SUM(fee), 0) FROM refund_record WHERE DATE(created_at) = CURDATE()")
    BigDecimal sumTodayFee();

    @Select("SELECT COUNT(*) FROM refund_record WHERE DATE(created_at) = CURDATE()")
    int countToday();
}