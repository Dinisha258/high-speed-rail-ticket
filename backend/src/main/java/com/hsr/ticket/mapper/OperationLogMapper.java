package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.OperationLog;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface OperationLogMapper {

    @Insert("""
            INSERT INTO operation_log (user_id, username, action, target, detail, ip, success)
            VALUES (#{userId}, #{username}, #{action}, #{target}, #{detail}, #{ip}, #{success})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OperationLog log);

    @Select("""
            <script>
            SELECT * FROM operation_log
            <where>
              <if test="action != null and action != ''">AND action = #{action}</if>
              <if test="userId != null">AND user_id = #{userId}</if>
            </where>
            ORDER BY created_at DESC, id DESC
            LIMIT #{offset}, #{size}
            </script>
            """)
    List<OperationLog> findPage(@Param("action") String action,
                                @Param("userId") Long userId,
                                @Param("offset") int offset,
                                @Param("size") int size);

    @Select("""
            <script>
            SELECT COUNT(*) FROM operation_log
            <where>
              <if test="action != null and action != ''">AND action = #{action}</if>
              <if test="userId != null">AND user_id = #{userId}</if>
            </where>
            </script>
            """)
    long countPage(@Param("action") String action, @Param("userId") Long userId);

    /** 统计某用户在某动作上的近期次数（防刷检测）。 */
    @Select("""
            SELECT COUNT(*) FROM operation_log
            WHERE user_id = #{userId} AND action = #{action}
              AND created_at &gt;= DATE_SUB(NOW(), INTERVAL #{seconds} SECOND)
            """)
    int countRecent(@Param("userId") Long userId,
                    @Param("action") String action,
                    @Param("seconds") int seconds);
}