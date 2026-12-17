package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Seat;
import com.hsr.ticket.dto.SeatCell;
import com.hsr.ticket.dto.SeatCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SeatMapper {

    @Select("SELECT * FROM seat WHERE id = #{id}")
    Seat findById(Long id);

    @Select("SELECT * FROM seat WHERE train_id = #{trainId} AND seat_type_id = #{seatTypeId} ORDER BY carriage_no, seat_no")
    List<Seat> findByTrainAndType(@Param("trainId") Long trainId, @Param("seatTypeId") Long seatTypeId);

    /** 各车次各席别的座位总数（启动时缓存，座位是静态资产）。 */
    @Select("""
            SELECT train_id AS trainId, seat_type_id AS seatTypeId, COUNT(*) AS cnt
            FROM seat GROUP BY train_id, seat_type_id
            """)
    List<SeatCount> countGroup();

    /**
     * 【核心】查询某区间内可用的座位。
     *
     * <p>可用 ⇔ 该座位在该日期没有任何 VALID 区间与之重叠：
     * <p>NOT EXISTS( g.start_seq &lt; toSeq AND g.end_seq &gt; fromSeq )
     */
    @Select("""
            SELECT s.* FROM seat s
            WHERE s.train_id = #{trainId}
              AND s.seat_type_id = #{seatTypeId}
              AND NOT EXISTS (
                    SELECT 1 FROM seat_segment g
                    WHERE g.seat_id = s.id
                      AND g.travel_date = #{travelDate}
                      AND g.status = 'VALID'
                      AND g.start_seq < #{toSeq}
                      AND g.end_seq > #{fromSeq}
              )
            ORDER BY s.carriage_no, s.seat_no
            LIMIT #{limit}
            """)
    List<Seat> findAvailableSeats(@Param("trainId") Long trainId,
                                  @Param("travelDate") LocalDate travelDate,
                                  @Param("fromSeq") Integer fromSeq,
                                  @Param("toSeq") Integer toSeq,
                                  @Param("seatTypeId") Long seatTypeId,
                                  @Param("limit") int limit);

    /**
     * 【核心】区间余票统计。cap 用于封顶，避免大表 COUNT 拖慢查询。
     */
    @Select("""
            SELECT COUNT(*) FROM (
                SELECT s.id FROM seat s
                WHERE s.train_id = #{trainId}
                  AND s.seat_type_id = #{seatTypeId}
                  AND NOT EXISTS (
                        SELECT 1 FROM seat_segment g
                        WHERE g.seat_id = s.id
                          AND g.travel_date = #{travelDate}
                          AND g.status = 'VALID'
                          AND g.start_seq < #{toSeq}
                          AND g.end_seq > #{fromSeq}
                  )
                LIMIT #{cap}
            ) t
            """)
    int countAvailableSeats(@Param("trainId") Long trainId,
                            @Param("travelDate") LocalDate travelDate,
                            @Param("fromSeq") Integer fromSeq,
                            @Param("toSeq") Integer toSeq,
                            @Param("seatTypeId") Long seatTypeId,
                            @Param("cap") int cap);

    /**
     * 座位图：返回该席别全部座位，并标记在目标区间是否已被占用。
     */
    @Select("""
            SELECT s.id AS id,
                   s.carriage_no AS carriageNo,
                   s.seat_no AS seatNo,
                   s.seat_type_id AS seatTypeId,
                   s.position AS position,
                   EXISTS (
                       SELECT 1 FROM seat_segment g
                       WHERE g.seat_id = s.id
                         AND g.travel_date = #{travelDate}
                         AND g.status = 'VALID'
                         AND g.start_seq < #{toSeq}
                         AND g.end_seq > #{fromSeq}
                   ) AS occupied
            FROM seat s
            WHERE s.train_id = #{trainId}
              AND s.seat_type_id = #{seatTypeId}
            ORDER BY s.carriage_no, s.seat_no
            """)
    List<SeatCell> findSeatMap(@Param("trainId") Long trainId,
                               @Param("travelDate") LocalDate travelDate,
                               @Param("fromSeq") Integer fromSeq,
                               @Param("toSeq") Integer toSeq,
                               @Param("seatTypeId") Long seatTypeId);

    /**
     * 【核心】一次查出某区间各席别的余票数，避免逐个席别查询。
     */
    @Select("""
            SELECT s.seat_type_id AS seatTypeId, COUNT(*) AS cnt
            FROM seat s
            WHERE s.train_id = #{trainId}
              AND NOT EXISTS (
                    SELECT 1 FROM seat_segment g
                    WHERE g.seat_id = s.id
                      AND g.travel_date = #{travelDate}
                      AND g.status = 'VALID'
                      AND g.start_seq < #{toSeq}
                      AND g.end_seq > #{fromSeq}
              )
            GROUP BY s.seat_type_id
            """)
    List<SeatCount> countAvailableGroupByType(@Param("trainId") Long trainId,
                                              @Param("travelDate") LocalDate travelDate,
                                              @Param("fromSeq") Integer fromSeq,
                                              @Param("toSeq") Integer toSeq);

    @Select("SELECT COUNT(*) FROM seat WHERE train_id = #{trainId}")
    int countByTrain(Long trainId);
}