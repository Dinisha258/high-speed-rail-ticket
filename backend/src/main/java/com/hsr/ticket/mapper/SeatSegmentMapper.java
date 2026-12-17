package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.SeatSegment;
import com.hsr.ticket.dto.GanttRow;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SeatSegmentMapper {

    @Select("""
            SELECT * FROM seat_segment
            WHERE seat_id = #{seatId} AND travel_date = #{travelDate} AND status = 'VALID'
            ORDER BY start_seq
            """)
    List<SeatSegment> findValidBySeat(@Param("seatId") Long seatId,
                                      @Param("travelDate") LocalDate travelDate);

    /**
     * 统计与目标区间重叠的 VALID 记录数（普通一致性读，仅用于展示/统计）。
     *
     * <p>重叠判定（左闭右开）：g.start &lt; toSeq AND g.end &gt; fromSeq
     *
     * <p><b>注意：不要在并发决策路径上使用本方法。</b>
     * MySQL 默认 REPEATABLE READ，普通 SELECT 读的是事务开始时的快照，
     * 即使已经拿到行锁，也看不到别的已提交事务刚插入的区间 —— 会导致超卖。
     * 决策路径请用 {@link #findConflictingId}（锁定读）。
     */
    @Select("""
            SELECT COUNT(*) FROM seat_segment
            WHERE seat_id = #{seatId}
              AND travel_date = #{travelDate}
              AND status = 'VALID'
              AND start_seq < #{toSeq}
              AND end_seq > #{fromSeq}
            """)
    int countOverlap(@Param("seatId") Long seatId,
                     @Param("travelDate") LocalDate travelDate,
                     @Param("fromSeq") Integer fromSeq,
                     @Param("toSeq") Integer toSeq);

    /**
     * 【并发关键】锁定读检查区间冲突。
     *
     * <p>{@code SELECT ... FOR UPDATE} 属于锁定读，总是读取最新已提交数据，
     * 不受 REPEATABLE READ 快照影响；同时对命中行加排他锁，
     * 保证「检查 + 插入」之间不会被别的事务插入重叠区间。
     *
     * @return 冲突的区间 id；无冲突返回 null
     */
    @Select("""
            SELECT id FROM seat_segment
            WHERE seat_id = #{seatId}
              AND travel_date = #{travelDate}
              AND status = 'VALID'
              AND start_seq < #{toSeq}
              AND end_seq > #{fromSeq}
            LIMIT 1
            FOR UPDATE
            """)
    Long findConflictingId(@Param("seatId") Long seatId,
                           @Param("travelDate") LocalDate travelDate,
                           @Param("fromSeq") Integer fromSeq,
                           @Param("toSeq") Integer toSeq);

    @Insert("""
            INSERT INTO seat_segment (seat_id, train_id, travel_date, start_seq, end_seq,
                                      order_id, ticket_id, passenger_id, status)
            VALUES (#{seatId}, #{trainId}, #{travelDate}, #{startSeq}, #{endSeq},
                    #{orderId}, #{ticketId}, #{passengerId}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SeatSegment segment);

    @Update("""
            UPDATE seat_segment SET status = #{status}
            WHERE order_id = #{orderId} AND status = 'VALID'
            """)
    int updateStatusByOrder(@Param("orderId") Long orderId, @Param("status") String status);

    @Update("""
            UPDATE seat_segment SET status = #{status}
            WHERE ticket_id = #{ticketId} AND status = 'VALID'
            """)
    int updateStatusByTicket(@Param("ticketId") Long ticketId, @Param("status") String status);

    @Select("SELECT * FROM seat_segment WHERE order_id = #{orderId} ORDER BY start_seq")
    List<SeatSegment> findByOrder(Long orderId);

    /** 某座位某天的全部有效区间（含订单/乘客信息，用于占用详情）。 */
    @Select("""
            SELECT g.seat_id AS seatId, s.carriage_no AS carriageNo, s.seat_no AS seatNo,
                   s.seat_type_id AS seatTypeId, g.start_seq AS startSeq, g.end_seq AS endSeq,
                   o.order_no AS orderNo, i.passenger_name AS passengerName, g.status AS status
            FROM seat_segment g
            JOIN seat s ON s.id = g.seat_id
            LEFT JOIN ticket_order o ON o.id = g.order_id
            LEFT JOIN order_item i ON i.order_id = g.order_id AND i.seat_id = g.seat_id
                                   AND i.from_seq = g.start_seq AND i.to_seq = g.end_seq
            WHERE g.train_id = #{trainId} AND g.travel_date = #{travelDate}
            ORDER BY s.carriage_no, s.seat_no, g.start_seq
            """)
    List<GanttRow> findGanttData(@Param("trainId") Long trainId,
                                 @Param("travelDate") LocalDate travelDate);

    /** 某车次某日的销量（有效区间数）。 */
    @Select("""
            SELECT COUNT(*) FROM seat_segment
            WHERE train_id = #{trainId} AND travel_date = #{travelDate} AND status = 'VALID'
            """)
    int countValidByTrainDate(@Param("trainId") Long trainId, @Param("travelDate") LocalDate travelDate);
}