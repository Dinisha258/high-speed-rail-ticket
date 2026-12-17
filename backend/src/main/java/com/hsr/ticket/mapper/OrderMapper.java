package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.TicketOrder;
import com.hsr.ticket.dto.OrderRow;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderMapper {

    @Insert("""
            INSERT INTO ticket_order (order_no, user_id, train_id, travel_date, from_station_id, to_station_id,
                                      from_seq, to_seq, seat_type_id, passenger_count, base_amount, discount_amount,
                                      total_amount, status, order_type, origin_order_id, expire_at)
            VALUES (#{orderNo}, #{userId}, #{trainId}, #{travelDate}, #{fromStationId}, #{toStationId},
                    #{fromSeq}, #{toSeq}, #{seatTypeId}, #{passengerCount}, #{baseAmount}, #{discountAmount},
                    #{totalAmount}, #{status}, #{orderType}, #{originOrderId}, #{expireAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketOrder order);

    @Select("SELECT * FROM ticket_order WHERE id = #{id}")
    TicketOrder findById(Long id);

    @Select("SELECT * FROM ticket_order WHERE order_no = #{orderNo}")
    TicketOrder findByOrderNo(String orderNo);

    @Select("""
            SELECT o.*, t.train_no AS trainNo,
                   sf.name AS fromStationName, st.name AS toStationName,
                   stp.name AS seatTypeName,
                   TIME_FORMAT(s1.depart_time,'%H:%i') AS fromDepartTime,
                   TIME_FORMAT(s2.arrive_time,'%H:%i') AS toArriveTime
            FROM ticket_order o
            JOIN train t ON t.id = o.train_id
            JOIN station sf ON sf.id = o.from_station_id
            JOIN station st ON st.id = o.to_station_id
            JOIN seat_type stp ON stp.id = o.seat_type_id
            LEFT JOIN train_stop s1 ON s1.train_id = o.train_id AND s1.seq = o.from_seq
            LEFT JOIN train_stop s2 ON s2.train_id = o.train_id AND s2.seq = o.to_seq
            WHERE o.id = #{id}
            """)
    OrderRow findRowById(Long id);

    /**
     * 带守卫的状态流转：只有当前状态等于 expect 才更新，返回 0 表示并发下已被别人改过。
     */
    @Update("""
            UPDATE ticket_order SET status = #{to}
            WHERE id = #{id} AND status = #{expect}
            """)
    int updateStatus(@Param("id") Long id, @Param("expect") String expect, @Param("to") String to);

    @Update("""
            UPDATE ticket_order SET status = 'PAID', paid_at = #{paidAt}
            WHERE id = #{id} AND status = 'PENDING_PAY'
            """)
    int markPaid(@Param("id") Long id, @Param("paidAt") LocalDateTime paidAt);

    @Update("""
            <script>
            UPDATE ticket_order
            <set>
              <if test="travelDate != null">travel_date = #{travelDate},</if>
              <if test="trainId != null">train_id = #{trainId},</if>
              <if test="fromStationId != null">from_station_id = #{fromStationId},</if>
              <if test="toStationId != null">to_station_id = #{toStationId},</if>
              <if test="fromSeq != null">from_seq = #{fromSeq},</if>
              <if test="toSeq != null">to_seq = #{toSeq},</if>
              <if test="baseAmount != null">base_amount = #{baseAmount},</if>
              <if test="discountAmount != null">discount_amount = #{discountAmount},</if>
              <if test="totalAmount != null">total_amount = #{totalAmount},</if>
              <if test="status != null">status = #{status},</if>
            </set>
            WHERE id = #{id}
            </script>
            """)
    int updateForChange(TicketOrder order);

    @Select("""
            <script>
            SELECT o.*, t.train_no AS trainNo,
                   sf.name AS fromStationName, st.name AS toStationName,
                   stp.name AS seatTypeName,
                   TIME_FORMAT(s1.depart_time,'%H:%i') AS fromDepartTime,
                   TIME_FORMAT(s2.arrive_time,'%H:%i') AS toArriveTime
            FROM ticket_order o
            JOIN train t ON t.id = o.train_id
            JOIN station sf ON sf.id = o.from_station_id
            JOIN station st ON st.id = o.to_station_id
            JOIN seat_type stp ON stp.id = o.seat_type_id
            LEFT JOIN train_stop s1 ON s1.train_id = o.train_id AND s1.seq = o.from_seq
            LEFT JOIN train_stop s2 ON s2.train_id = o.train_id AND s2.seq = o.to_seq
            <where>
              <if test="userId != null">AND o.user_id = #{userId}</if>
              <if test="status != null and status != ''">AND o.status = #{status}</if>
              <if test="startDate != null">AND o.travel_date &gt;= #{startDate}</if>
              <if test="endDate != null">AND o.travel_date &lt;= #{endDate}</if>
              <if test="keyword != null and keyword != ''">
                AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') OR t.train_no LIKE CONCAT('%', #{keyword}, '%'))
              </if>
            </where>
            ORDER BY o.created_at DESC, o.id DESC
            LIMIT #{offset}, #{size}
            </script>
            """)
    List<OrderRow> findPage(@Param("userId") Long userId,
                            @Param("status") String status,
                            @Param("startDate") LocalDate startDate,
                            @Param("endDate") LocalDate endDate,
                            @Param("keyword") String keyword,
                            @Param("offset") int offset,
                            @Param("size") int size);

    @Select("""
            <script>
            SELECT COUNT(*) FROM ticket_order o JOIN train t ON t.id = o.train_id
            <where>
              <if test="userId != null">AND o.user_id = #{userId}</if>
              <if test="status != null and status != ''">AND o.status = #{status}</if>
              <if test="startDate != null">AND o.travel_date &gt;= #{startDate}</if>
              <if test="endDate != null">AND o.travel_date &lt;= #{endDate}</if>
              <if test="keyword != null and keyword != ''">
                AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') OR t.train_no LIKE CONCAT('%', #{keyword}, '%'))
              </if>
            </where>
            </script>
            """)
    long countPage(@Param("userId") Long userId,
                   @Param("status") String status,
                   @Param("startDate") LocalDate startDate,
                   @Param("endDate") LocalDate endDate,
                   @Param("keyword") String keyword);

    @Select("SELECT COUNT(*) FROM ticket_order")
    long countAll();

    /** 超时未支付订单自动取消。 */
    @Update("""
            UPDATE ticket_order SET status = 'CANCELLED'
            WHERE status = 'PENDING_PAY' AND expire_at IS NOT NULL AND expire_at < NOW()
            """)
    int cancelExpired();

    @Select("""
            <script>
            SELECT id FROM ticket_order
            WHERE status = 'PENDING_PAY' AND expire_at IS NOT NULL AND expire_at &lt; NOW()
            LIMIT #{limit}
            </script>
            """)
    List<Long> findExpiredIds(@Param("limit") int limit);
}