package com.campusbridge.core.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.account.entity.User;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    default User selectSessionIdentity(Long id) {
        return selectOne(Wrappers.<User>lambdaQuery().select(User::getId, User::getRole, User::getEnabled)
                .eq(User::getId, id));
    }

    @Select("SELECT * FROM users WHERE id = #{userId} FOR UPDATE")
    User selectByIdForUpdate(Long userId);

    default User byEmail(String email) {
        return selectOne(Wrappers.<User>lambdaQuery().eq(User::getEmail, email));
    }

    @Select("SELECT * FROM users WHERE email = #{email} FOR UPDATE")
    User byEmailLocked(String email);

    default int updatePassword(long id, String passwordHash, LocalDateTime updatedAt) {
        return update(Wrappers.<User>lambdaUpdate().eq(User::getId, id)
                .set(User::getPasswordHash, passwordHash).set(User::getUpdatedAt, updatedAt));
    }

    default int updateEmail(long id, String email, LocalDateTime updatedAt) {
        return update(Wrappers.<User>lambdaUpdate().eq(User::getId, id)
                .set(User::getEmail, email).set(User::getUpdatedAt, updatedAt));
    }

    default int disable(long id) {
        return update(Wrappers.<User>lambdaUpdate().eq(User::getId, id).eq(User::getEnabled, 1)
                .set(User::getEnabled, 0));
    }
}
