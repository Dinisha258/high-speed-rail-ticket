package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Payment;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PaymentMapper {

    @Insert("""
            INSERT INTO payment (order_id, pay_no, amount, method, status)
            VALUES (#{orderId}, #{payNo}, #{amount}, #{method}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Payment payment);

    @Select("SELECT * FROM payment WHERE order_id = #{orderId} ORDER BY id DESC")
    List<Payment> findByOrderId(Long orderId);
}