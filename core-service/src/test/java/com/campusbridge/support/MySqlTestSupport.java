package com.campusbridge.support;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.file.enums.FilePurpose;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@Requires.MySql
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

    protected String newEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    protected long insertUser() {
        return insertUser(UserRole.USER);
    }

    protected long insertUser(UserRole role) {
        String email = newEmail();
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

    protected long insertImage(long uploader, FilePurpose purpose) {
        String path = UUID.randomUUID() + ".png";
        jdbc.update("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size)"
                + " VALUES(?,?,?,'test.png','image/png',1)", uploader, purpose.name(), path);
        return jdbc.queryForObject("SELECT id FROM files WHERE relative_path=?", Long.class, path);
    }

    protected void insertVerification(long userId) {
        long evidence = insertImage(userId, FilePurpose.VERIFICATION);
        jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                + "student_number_hash,school,evidence_file_id,status)"
                + " VALUES(?,'fixture','fixture',SHA2(?,256),'测试学校',?,'VERIFIED')",
                userId, "fixture-" + userId, evidence);
    }
}
