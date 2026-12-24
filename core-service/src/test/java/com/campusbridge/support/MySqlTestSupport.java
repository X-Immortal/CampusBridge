package com.campusbridge.support;

import com.campusbridge.account.enums.UserRole;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TemporaryUploads.class)
public abstract class MySqlTestSupport {
    protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @Autowired
    final void useTestDatabase(JdbcTemplate database) {
        assertThat(database.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        jdbc = database;
    }

    protected long insertUser() {
        return insertUser(UserRole.USER);
    }

    protected long insertUser(UserRole role) {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash,role) VALUES(?,'unused',?)", email, role.name());
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    protected long insertUserWithProfile(String nickname) {
        return insertUserWithProfile(nickname, UserRole.USER);
    }

    protected long insertUserWithProfile(String nickname, UserRole role) {
        long id = insertUser(role);
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?,?)", id, nickname);
        return id;
    }
}
