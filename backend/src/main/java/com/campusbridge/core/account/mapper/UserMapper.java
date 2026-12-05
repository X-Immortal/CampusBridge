package com.campusbridge.core.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.account.entity.User;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Select("SELECT id, role, enabled FROM users WHERE id = #{id}")
    User selectSessionIdentity(Long id);

    @Select("SELECT * FROM users WHERE id = #{userId} FOR UPDATE")
    User selectByIdForUpdate(Long userId);

    @Select("SELECT * FROM users WHERE email = #{email}")
    User byEmail(String email);

    @Select("SELECT * FROM users WHERE email = #{email} FOR UPDATE")
    User byEmailLocked(String email);

    @Update("UPDATE users SET password_hash=#{passwordHash}, updated_at=#{updatedAt} WHERE id=#{id}")
    int updatePassword(long id, String passwordHash, LocalDateTime updatedAt);

    @Update("UPDATE users SET email=#{email}, updated_at=#{updatedAt} WHERE id=#{id}")
    int updateEmail(long id, String email, LocalDateTime updatedAt);

    @Update("UPDATE users SET enabled=0 WHERE id=#{id} AND enabled=1")
    int disable(long id);
}
