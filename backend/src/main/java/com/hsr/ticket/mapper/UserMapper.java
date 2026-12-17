package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.SysUser;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface UserMapper {

    @Select("SELECT * FROM sys_user WHERE username = #{username}")
    SysUser findByUsername(String username);

    @Select("SELECT * FROM sys_user WHERE id = #{id}")
    SysUser findById(Long id);

    @Insert("""
            INSERT INTO sys_user (username, password_hash, salt, role, real_name, id_card, phone, status)
            VALUES (#{username}, #{passwordHash}, #{salt}, #{role}, #{realName}, #{idCard}, #{phone}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysUser user);

    @Update("UPDATE sys_user SET real_name=#{realName}, id_card=#{idCard}, phone=#{phone} WHERE id=#{id}")
    int updateProfile(SysUser user);

    @Select("SELECT COUNT(*) FROM sys_user WHERE username = #{username}")
    int countByUsername(String username);

    @Select("SELECT id, username, role, real_name, id_card, phone, status, created_at FROM sys_user ORDER BY id")
    List<SysUser> findAll();
}