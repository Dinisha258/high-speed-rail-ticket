package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.TrainStop;
import com.hsr.ticket.dto.StopRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TrainStopMapper {

    @Select("SELECT * FROM train_stop WHERE train_id = #{trainId} ORDER BY seq")
    List<TrainStop> findByTrainId(Long trainId);

    @Select("""
            SELECT s.seq, s.station_id AS stationId, st.name AS stationName, st.city,
                   s.arrive_time AS arriveTime, s.depart_time AS departTime,
                   s.distance_km AS distanceKm, s.day_offset AS dayOffset
            FROM train_stop s
            JOIN station st ON st.id = s.station_id
            WHERE s.train_id = #{trainId}
            ORDER BY s.seq
            """)
    List<StopRow> findRowsByTrainId(Long trainId);

    @Select("SELECT COUNT(*) FROM train_stop WHERE train_id = #{trainId}")
    int countByTrainId(Long trainId);
}