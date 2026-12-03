package com.campusbridge.core.account;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperAccountUpdateTest {
    @Test
    void accountUpdatesPreserveConcurrentDisableAndRoleChange() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource(
                "org.h2.Driver", "jdbc:h2:mem:user_account_updates;MODE=MySQL", "sa", "");
        try (Connection connection = dataSource.getConnection(); Statement sql = connection.createStatement()) {
            sql.execute("""
                    CREATE TABLE users (
                      id BIGINT PRIMARY KEY, username VARCHAR(50), password_hash VARCHAR(100),
                      phone_cipher VARCHAR(100), phone_hash VARCHAR(64), email VARCHAR(100),
                      role VARCHAR(20), enabled INT, created_at TIMESTAMP, updated_at TIMESTAMP)
                    """);
            MybatisConfiguration configuration = new MybatisConfiguration(
                    new Environment("test", new JdbcTransactionFactory(), dataSource));
            configuration.setMapUnderscoreToCamelCase(true);
            configuration.addMapper(UserMapper.class);
            SqlSessionFactory factory = new MybatisSqlSessionFactoryBuilder().build(configuration);
            try (SqlSession session = factory.openSession(true)) {
                UserMapper users = session.getMapper(UserMapper.class);
                User created = new User();
                created.setId(1L);
                created.setUsername("admin");
                created.setRole(UserRole.ADMIN);
                created.setEnabled(1);
                assertThat(users.insert(created)).isEqualTo(1);
                try (var result = sql.executeQuery("SELECT role FROM users WHERE id = 1")) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getString(1)).isEqualTo("ADMIN");
                }

                assertThat(users.selectById(1L).getEnabled()).isEqualTo(1);
                sql.execute("UPDATE users SET role = 'USER', enabled = 0 WHERE id = 1");
                LocalDateTime now = LocalDateTime.now();
                assertThat(users.updatePassword(1L, "new-password-hash", now)).isEqualTo(1);
                assertThat(users.updateEmail(1L, "new@example.test", now)).isEqualTo(1);
                assertThat(users.updatePhone(1L, "13800000001", "new-phone-hash", now)).isEqualTo(1);
                User current = users.selectById(1L);
                assertThat(current.getEnabled()).isZero();
                assertThat(current.getRole()).isEqualTo(UserRole.USER);
                assertThat(current.getPasswordHash()).isEqualTo("new-password-hash");
                assertThat(current.getEmail()).isEqualTo("new@example.test");
                assertThat(current.getPhoneHash()).isEqualTo("new-phone-hash");
            }
        }
    }
}
