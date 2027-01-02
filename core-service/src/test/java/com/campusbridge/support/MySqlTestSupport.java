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

import static com.campusbridge.support.TestIds.newId;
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
        jdbc = new UuidJdbcTemplate(database.getDataSource());
    }

    protected String newEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    protected UUID insertUser() {
        return insertUser(UserRole.USER);
    }

    protected UUID insertUser(UserRole role) {
        UUID id = newId();
        jdbc.update("INSERT INTO users(id,email,password_hash,role) VALUES(?,?,'unused',?)",
                id, newEmail(), role.name());
        return id;
    }

    protected UUID insertUserWithProfile(String nickname) {
        return insertUserWithProfile(nickname, UserRole.USER);
    }

    protected UUID insertUserWithProfile(String nickname, UserRole role) {
        UUID id = insertUser(role);
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,?)", newId(), id, nickname);
        return id;
    }

    protected UUID insertImage(UUID uploader, FilePurpose purpose) {
        UUID id = newId();
        String path = id + ".png";
        jdbc.update("""
                INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)
                VALUES(?,?,?,?,'test.png','image/png',1)
                """, id, uploader, purpose.name(), path);
        return id;
    }

    protected void insertVerification(UUID userId) {
        UUID evidence = insertImage(userId, FilePurpose.VERIFICATION);
        jdbc.update("""
                INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,
                        student_number_hash,school,evidence_file_id,status)
                VALUES(?,?,'fixture','fixture',SHA2(?,256),'测试学校',?,'VERIFIED')
                """, newId(), userId, "fixture-" + userId, evidence);
    }
}
