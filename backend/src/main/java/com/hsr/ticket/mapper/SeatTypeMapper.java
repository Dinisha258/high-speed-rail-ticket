package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.SeatType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SeatTypeMapper {

    @Select("SELECT * FROM seat_type ORDER BY sort_no")
    List<SeatType> findAll();

    @Select("SELECT * FROM seat_type WHERE id = #{id}")
    SeatType findById(Long id);
}