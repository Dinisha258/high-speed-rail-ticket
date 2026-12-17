package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Train;
import com.hsr.ticket.dto.TrainScheduleRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TrainMapper {

    @Select("SELECT * FROM train WHERE id = #{id}")
    Train findById(Long id);

    @Select("SELECT * FROM train WHERE status = 1 ORDER BY train_no")
    List<Train> findAll();

    /**
     * 查询「从 fromStation 到 toStation」且站序递增的车次。
     *
     * <p>核心思路：同一车次在 train_stop 中取两行，前一行是上车站，
     * 后一行是下车站，且 seq 必须严格递增（保证方向正确）。
     */
    @Select("""
            SELECT t.id               AS trainId,
                   t.train_no         AS trainNo,
                   t.train_type       AS trainType,
                   s1.station_id      AS fromStationId,
                   st1.name           AS fromStationName,
                   s1.seq             AS fromSeq,
                   s1.depart_time     AS departTime,
                   s2.station_id      AS toStationId,
                   st2.name           AS toStationName,
                   s2.seq             AS toSeq,
                   s2.arrive_time     AS arriveTime,
                   s2.distance_km - s1.distance_km AS distanceKm
            FROM train t
            JOIN train_stop s1 ON s1.train_id = t.id AND s1.station_id = #{fromStationId}
            JOIN train_stop s2 ON s2.train_id = t.id AND s2.station_id = #{toStationId} AND s2.seq > s1.seq
            JOIN station st1 ON st1.id = s1.station_id
            JOIN station st2 ON st2.id = s2.station_id
            WHERE t.status = 1
            ORDER BY s1.depart_time, t.train_no
            """)
    List<TrainScheduleRow> searchSchedules(@Param("fromStationId") Long fromStationId,
                                           @Param("toStationId") Long toStationId);

    /** 单个车次在指定站序区间上的班次信息。 */
    @Select("""
            SELECT t.id               AS trainId,
                   t.train_no         AS trainNo,
                   t.train_type       AS trainType,
                   s1.station_id      AS fromStationId,
                   st1.name           AS fromStationName,
                   s1.seq             AS fromSeq,
                   s1.depart_time     AS departTime,
                   s2.station_id      AS toStationId,
                   st2.name           AS toStationName,
                   s2.seq             AS toSeq,
                   s2.arrive_time     AS arriveTime,
                   s2.distance_km - s1.distance_km AS distanceKm
            FROM train t
            JOIN train_stop s1 ON s1.train_id = t.id AND s1.seq = #{fromSeq}
            JOIN train_stop s2 ON s2.train_id = t.id AND s2.seq = #{toSeq}
            JOIN station st1 ON st1.id = s1.station_id
            JOIN station st2 ON st2.id = s2.station_id
            WHERE t.id = #{trainId}
            """)
    TrainScheduleRow findSchedule(@Param("trainId") Long trainId,
                                  @Param("fromSeq") Integer fromSeq,
                                  @Param("toSeq") Integer toSeq);

    /** 车次所有可行区间（用于票价表展示）。 */
    @Select("""
            SELECT t.id AS trainId, t.train_no AS trainNo, t.train_type AS trainType,
                   s1.station_id AS fromStationId, st1.name AS fromStationName, s1.seq AS fromSeq,
                   s1.depart_time AS departTime, s2.station_id AS toStationId, st2.name AS toStationName,
                   s2.seq AS toSeq, s2.arrive_time AS arriveTime,
                   s2.distance_km - s1.distance_km AS distanceKm
            FROM train t
            JOIN train_stop s1 ON s1.train_id = t.id
            JOIN train_stop s2 ON s2.train_id = t.id AND s2.seq > s1.seq
            JOIN station st1 ON st1.id = s1.station_id
            JOIN station st2 ON st2.id = s2.station_id
            WHERE t.id = #{trainId}
            ORDER BY s1.seq, s2.seq
            """)
    List<TrainScheduleRow> findAllIntervals(Long trainId);
}