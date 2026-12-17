package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.OrderItem;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrderItemMapper {

    @Insert("""
            INSERT INTO order_item (order_id, passenger_id, passenger_name, id_card, seat_id, carriage_no,
                                    seat_no, seat_type_id, from_seq, to_seq, price)
            VALUES (#{orderId}, #{passengerId}, #{passengerName}, #{idCard}, #{seatId}, #{carriageNo},
                    #{seatNo}, #{seatTypeId}, #{fromSeq}, #{toSeq}, #{price})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OrderItem item);

    @Select("SELECT * FROM order_item WHERE order_id = #{orderId} ORDER BY id")
    List<OrderItem> findByOrderId(Long orderId);

    @Select("SELECT * FROM order_item WHERE id = #{id}")
    OrderItem findById(Long id);

    /**
     * 实名制校验：同证件 + 同车次 + 同日期 是否已有有效票（含待支付占座）。
     */
    @Select("""
            SELECT COUNT(*)
            FROM order_item i
            JOIN ticket_order o ON o.id = i.order_id
            WHERE i.id_card = #{idCard}
              AND o.train_id = #{trainId}
              AND o.travel_date = #{travelDate}
              AND o.status IN ('PENDING_PAY', 'PAID', 'COMPLETED')
            """)
    int countActiveByIdCard(@Param("idCard") String idCard,
                            @Param("trainId") Long trainId,
                            @Param("travelDate") java.time.LocalDate travelDate);
}