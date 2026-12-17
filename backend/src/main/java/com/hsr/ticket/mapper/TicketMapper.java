package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Ticket;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TicketMapper {

    @Insert("""
            INSERT INTO ticket (ticket_no, order_id, order_item_id, user_id, train_id, travel_date, seat_id,
                                start_seq, end_seq, passenger_name, id_card, amount, status, qr_sign)
            VALUES (#{ticketNo}, #{orderId}, #{orderItemId}, #{userId}, #{trainId}, #{travelDate}, #{seatId},
                    #{startSeq}, #{endSeq}, #{passengerName}, #{idCard}, #{amount}, #{status}, #{qrSign})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Ticket ticket);

    @Select("SELECT * FROM ticket WHERE id = #{id}")
    Ticket findById(Long id);

    @Select("SELECT * FROM ticket WHERE ticket_no = #{ticketNo}")
    Ticket findByNo(String ticketNo);

    @Select("""
            SELECT k.*, t.train_no AS trainNo,
                   sf.name AS fromStationName, st.name AS toStationName,
                   stp.name AS seatTypeName,
                   s.carriage_no AS carriageNo, s.seat_no AS seatNo
            FROM ticket k
            JOIN train t ON t.id = k.train_id
            JOIN seat s ON s.id = k.seat_id
            JOIN seat_type stp ON stp.id = s.seat_type_id
            LEFT JOIN train_stop s1 ON s1.train_id = k.train_id AND s1.seq = k.start_seq
            LEFT JOIN train_stop s2 ON s2.train_id = k.train_id AND s2.seq = k.end_seq
            LEFT JOIN station sf ON sf.id = s1.station_id
            LEFT JOIN station st ON st.id = s2.station_id
            WHERE k.id = #{id}
            """)
    com.hsr.ticket.dto.TicketRow findRowById(Long id);

    @Select("SELECT * FROM ticket WHERE order_id = #{orderId} ORDER BY id")
    List<Ticket> findByOrderId(Long orderId);

    @Select("""
            SELECT k.*, t.train_no AS trainNo,
                   sf.name AS fromStationName, st.name AS toStationName,
                   stp.name AS seatTypeName,
                   s.carriage_no AS carriageNo, s.seat_no AS seatNo
            FROM ticket k
            JOIN train t ON t.id = k.train_id
            JOIN seat s ON s.id = k.seat_id
            JOIN seat_type stp ON stp.id = s.seat_type_id
            LEFT JOIN train_stop s1 ON s1.train_id = k.train_id AND s1.seq = k.start_seq
            LEFT JOIN train_stop s2 ON s2.train_id = k.train_id AND s2.seq = k.end_seq
            LEFT JOIN station sf ON sf.id = s1.station_id
            LEFT JOIN station st ON st.id = s2.station_id
            WHERE k.user_id = #{userId}
            ORDER BY k.created_at DESC
            LIMIT #{offset}, #{size}
            """)
    List<com.hsr.ticket.dto.TicketRow> findRowsByUser(@Param("userId") Long userId,
                                                      @Param("offset") int offset,
                                                      @Param("size") int size);

    @Select("SELECT COUNT(*) FROM ticket WHERE user_id = #{userId}")
    long countByUser(Long userId);

    @Update("""
            UPDATE ticket SET status = #{status} WHERE order_id = #{orderId} AND status = 'VALID'
            """)
    int updateStatusByOrder(@Param("orderId") Long orderId, @Param("status") String status);

    @Update("""
            UPDATE ticket SET status = 'USED', checked_at = #{checkedAt}
            WHERE id = #{id} AND status = 'VALID'
            """)
    int checkin(@Param("id") Long id, @Param("checkedAt") LocalDateTime checkedAt);

    @Update("""
            UPDATE ticket SET status = 'USED'
            WHERE travel_date < CURDATE() AND status = 'VALID'
            """)
    int completeExpired();
}