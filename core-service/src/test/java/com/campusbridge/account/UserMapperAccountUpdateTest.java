package com.campusbridge.account;

import com.campusbridge.account.entity.User;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.support.MapperTestSupport;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperAccountUpdateTest extends MapperTestSupport {
    @Test
    void accountUpdatesPreserveAnInterveningDisableAndRoleChange() throws Exception {
        var users = openMapper(UserMapper.class);
        var created = new User();
        String emailPrefix = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        created.setEmail(emailPrefix + "@example.test");
        created.setPasswordHash("original-password-hash");
        created.setRole(UserRole.ADMIN);
        created.setEnabled(1);
        created.setCreatedAt(now);
        created.setUpdatedAt(now);
        assertThat(users.insert(created)).isOne();
        long id = created.getId();
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id=?", String.class, id))
                .isEqualTo("ADMIN");
        assertThat(users.selectById(id).getEnabled()).isOne();

        LocalDateTime disabledUntil = now.plusDays(1);
        jdbc.update("""
                UPDATE users SET role='USER', enabled=0, disabled_until=?, disabled_reason='test ban'
                WHERE id=?
                """, disabledUntil, id);
        String updatedEmail = emailPrefix + "-new@example.test";
        assertThat(users.updatePassword(id, "new-password-hash", now)).isOne();
        assertThat(users.updateEmail(id, updatedEmail, now)).isOne();

        User current = users.selectById(id);
        assertThat(current.getEnabled()).isZero();
        assertThat(current.getRole()).isEqualTo(UserRole.USER);
        assertThat(current.getDisabledUntil()).isEqualTo(disabledUntil);
        assertThat(current.getDisabledReason()).isEqualTo("test ban");
        assertThat(current.getPasswordHash()).isEqualTo("new-password-hash");
        assertThat(current.getEmail()).isEqualTo(updatedEmail);
    }
}
