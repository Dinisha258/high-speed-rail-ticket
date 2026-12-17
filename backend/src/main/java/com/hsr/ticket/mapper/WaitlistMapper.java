package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Waitlist;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface WaitlistMapper {

    @Insert("""
            INSERT INTO waitlist (user_id, train_id, travel_date, from_seq, to_seq, from_station_id,
                                  to_station_id, seat_type_id, passenger_id, passenger_name, id_card,
                                  queue_no, status, expire_at)
            VALUES (#{userId}, #{trainId}, #{travelDate}, #{fromSeq}, #{toSeq}, #{fromStationId},
                    #{toStationId}, #{seatTypeId}, #{passengerId}, #{passengerName}, #{idCard},
                    #{queueNo}, #{status}, #{expireAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Waitlist w);

    /**
     * 取下一个排队号（同一车次+日期+席别内单调递增）。
     */
    @Select("""
            SELECT IFNULL(MAX(queue_no), 0) + 1 FROM waitlist
            WHERE train_id = #{trainId} AND travel_date = #{travelDate} AND seat_type_id = #{seatTypeId}
            """)
    long nextQueueNo(@Param("trainId") Long trainId,
                     @Param("travelDate") LocalDate travelDate,
                     @Param("seatTypeId") Long seatTypeId);

    /**
     * 按排队号顺序取候补中记录（派票时按序匹配）。
     */
    @Select("""
            SELECT * FROM waitlist
            WHERE train_id = #{trainId} AND travel_date = #{travelDate}
              AND seat_type_id = #{seatTypeId} AND status = 'WAITING'
              AND expire_at > NOW()
            ORDER BY queue_no
            """)
    List<Waitlist> findWaiting(@Param("trainId") Long trainId,
                               @Param("travelDate") LocalDate travelDate,
                               @Param("seatTypeId") Long seatTypeId);

    @Select("SELECT * FROM waitlist WHERE id = #{id}")
    Waitlist findById(Long id);

    @Select("""
            SELECT w.*, t.train_no AS trainNo, sf.name AS fromStationName, st.name AS toStationName,
                   stp.name AS seatTypeName
            FROM waitlist w
            JOIN train t ON t.id = w.train_id
            JOIN station sf ON sf.id = w.from_station_id
            JOIN station st ON st.id = w.to_station_id
            JOIN seat_type stp ON stp.id = w.seat_type_id
            WHERE w.user_id = #{userId}
            ORDER BY w.created_at DESC
            LIMIT #{offset}, #{size}
            """)
    List<com.hsr.ticket.dto.WaitlistRow> findRowsByUser(@Param("userId") Long userId,
                                                        @Param("offset") int offset,
                                                        @Param("size") int size);

    @Select("SELECT COUNT(*) FROM waitlist WHERE user_id = #{userId}")
    long countByUser(Long userId);

    /**
     * 带守卫的状态流转（WAITING → MATCHED / CANCELLED / EXPIRED）。
     */
    @Update("""
            UPDATE waitlist SET status = #{to}, matched_order_id = #{orderId}
            WHERE id = #{id} AND status = #{expect}
            """)
    int updateStatus(@Param("id") Long id, @Param("expect") String expect,
                     @Param("to") String to, @Param("orderId") Long orderId);

    @Update("""
            UPDATE waitlist SET status = 'EXPIRED'
            WHERE status = 'WAITING' AND expire_at < NOW()
            """)
    int expireOverdue();

    @Select("SELECT COUNT(*) FROM waitlist WHERE status = 'WAITING'")
    int countWaiting();

    /** 存在有效候补的车次+日期+席别，供退票后触发匹配。 */
    @Select("""
            SELECT DISTINCT train_id AS trainId, travel_date AS travelDate, seat_type_id AS seatTypeId
            FROM waitlist WHERE status = 'WAITING' AND expire_at > NOW()
            """)
    List<java.util.Map<String, Object>> findDistinctWaitingKeys();
}