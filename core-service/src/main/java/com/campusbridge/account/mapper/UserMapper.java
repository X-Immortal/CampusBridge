package com.campusbridge.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.AdminUserView;
import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.account.entity.User;
import java.time.LocalDateTime;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @org.apache.ibatis.annotations.Select("SELECT id, enabled FROM users WHERE id=#{id} FOR SHARE")
    User lockAvailability(UUID id);

    default User selectSessionIdentity(UUID id) {
        return selectOne(Wrappers.<User>lambdaQuery()
                .select(User::getId, User::getRole, User::getEnabled, User::getDisabledUntil).eq(User::getId, id));
    }

    @Select("SELECT enabled FROM users WHERE id = #{userId} /*!80000 FOR SHARE */")
    Integer enabledForShare(UUID userId);

    @Select("SELECT * FROM users WHERE id = #{userId} FOR UPDATE")
    User selectByIdForUpdate(UUID userId);

    default User byEmail(String email) {
        return selectOne(Wrappers.<User>lambdaQuery().eq(User::getEmail, email));
    }

    @Select("SELECT * FROM users WHERE email = #{email} FOR UPDATE")
    User byEmailLocked(String email);

    default int updatePassword(UUID id, String passwordHash, LocalDateTime updatedAt) {
        return update(Wrappers.<User>lambdaUpdate().eq(User::getId, id)
                .set(User::getPasswordHash, passwordHash).set(User::getUpdatedAt, updatedAt));
    }

    default int updateEmail(UUID id, String email, LocalDateTime updatedAt) {
        return update(Wrappers.<User>lambdaUpdate().eq(User::getId, id)
                .set(User::getEmail, email).set(User::getUpdatedAt, updatedAt));
    }

    @Update("""
            UPDATE users
            SET enabled = 0, disabled_until = TIMESTAMPADD(DAY, #{days}, NOW()), disabled_reason = #{reason}
            WHERE id = #{id} AND role <> 'ADMIN'
              AND (enabled = 1 OR (disabled_until IS NOT NULL
                   AND (#{days} IS NULL OR disabled_until < TIMESTAMPADD(DAY, #{days}, NOW()))))
            """)
    int disableOrExtend(UUID id, Integer days, String reason);

    @Update("""
            UPDATE users SET enabled = 1, disabled_until = NULL, disabled_reason = NULL
            WHERE id = #{id} AND enabled = 0
            """)
    int enable(UUID id);

    @Update("""
            UPDATE users SET enabled = 1, disabled_until = NULL, disabled_reason = NULL
            WHERE id = #{id} AND enabled = 0 AND disabled_until <= NOW()
            """)
    int restoreExpired(UUID id);

    @Update("""
            UPDATE users SET enabled = 1, disabled_until = NULL, disabled_reason = NULL
            WHERE enabled = 0 AND disabled_until <= NOW()
            """)
    int restoreExpiredAccounts();

    Page<AdminUserView.Row> adminList(Page<AdminUserView.Row> page, String keyword, Boolean enabled, Boolean verified);

    Page<UserSearchView.Row> search(Page<UserSearchView.Row> page, UUID viewer, String keyword);
}
