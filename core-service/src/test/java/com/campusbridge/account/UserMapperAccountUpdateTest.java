package com.campusbridge.account;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.mapper.UserMapper;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.sql.DriverManager;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperAccountUpdateTest {
    @Test
    void accountUpdatesPreserveAnInterveningDisableAndRoleChange() throws Exception {
        String mysqlUrl = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
        boolean mysql = mysqlUrl != null && !mysqlUrl.isBlank();
        try (var connection = mysql
                ? DriverManager.getConnection(mysqlUrl,
                        System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_USER", "root"),
                        System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD", ""))
                : DriverManager.getConnection("jdbc:h2:mem:user_account_updates;MODE=MySQL", "sa", "")) {
            var dataSource = new SingleConnectionDataSource(connection, true);
            var db = new JdbcTemplate(dataSource);
            if (mysql) {
                assertThat(connection.getCatalog()).endsWith("_test");
            } else {
                db.execute("""
                        CREATE TABLE users (
                          id BIGINT AUTO_INCREMENT PRIMARY KEY, password_hash VARCHAR(255) NOT NULL,
                          email VARCHAR(120) NOT NULL, role VARCHAR(20), enabled INT,
                          disabled_until TIMESTAMP, disabled_reason VARCHAR(200),
                          created_at TIMESTAMP, updated_at TIMESTAMP)
                        """);
            }

            var configuration = new MybatisConfiguration(
                    new Environment("test", new JdbcTransactionFactory(), dataSource));
            configuration.setMapUnderscoreToCamelCase(true);
            configuration.addMapper(UserMapper.class);
            try (var session = new MybatisSqlSessionFactoryBuilder().build(configuration).openSession(false)) {
                UserMapper users = session.getMapper(UserMapper.class);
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
                assertThat(db.queryForObject("SELECT role FROM users WHERE id=?", String.class, id))
                        .isEqualTo("ADMIN");
                assertThat(users.selectById(id).getEnabled()).isOne();

                LocalDateTime disabledUntil = now.plusDays(1);
                db.update("""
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
    }
}
