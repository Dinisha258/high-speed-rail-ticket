package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.Passenger;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface PassengerMapper {

    @Select("SELECT * FROM passenger WHERE user_id = #{userId} ORDER BY id")
    List<Passenger> findByUserId(Long userId);

    @Select("SELECT * FROM passenger WHERE id = #{id}")
    Passenger findById(Long id);

    @Select("SELECT * FROM passenger WHERE user_id = #{userId} AND id_card = #{idCard}")
    Passenger findByUserAndIdCard(@Param("userId") Long userId, @Param("idCard") String idCard);

    @Insert("""
            INSERT INTO passenger (user_id, name, id_card, phone, passenger_type, seat_pref)
            VALUES (#{userId}, #{name}, #{idCard}, #{phone}, #{passengerType}, #{seatPref})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Passenger p);

    @Update("""
            UPDATE passenger SET name=#{name}, id_card=#{idCard}, phone=#{phone},
                   passenger_type=#{passengerType}, seat_pref=#{seatPref}
            WHERE id=#{id} AND user_id=#{userId}
            """)
    int update(Passenger p);

    @Delete("DELETE FROM passenger WHERE id=#{id} AND user_id=#{userId}")
    int delete(@Param("id") Long id, @Param("userId") Long userId);
}