package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Station;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface StationMapper {

    @Select("SELECT * FROM station ORDER BY id")
    List<Station> findAll();

    @Select("SELECT * FROM station WHERE id = #{id}")
    Station findById(Long id);

    @Select("""
            <script>
            SELECT * FROM station
            <where>
              <if test="keyword != null and keyword != ''">
                name LIKE CONCAT('%', #{keyword}, '%')
                OR city LIKE CONCAT('%', #{keyword}, '%')
                OR pinyin LIKE CONCAT('%', #{keyword}, '%')
              </if>
            </where>
            ORDER BY id
            </script>
            """)
    List<Station> search(String keyword);
}