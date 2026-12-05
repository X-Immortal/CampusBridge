package com.campusbridge.core.file;

import com.campusbridge.core.file.service.FileCleanup;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class FileCleanupMySqlTest {
    @TempDir static Path root;
    @Autowired private FileCleanup cleanup;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
        properties.add("campusbridge.files.root", () -> root.toString());
    }

    @Test
    void collectorPreservesReportEvidenceAndRemovesOldUnownedFiles() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'unused')", email);
        long user = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        String relative = "avatar/2026-01-01/" + UUID.randomUUID() + ".png";
        Path avatar = root.resolve(relative);
        Files.createDirectories(avatar.getParent());
        Files.write(avatar, new byte[]{1});
        jdbc.update("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size,created_at)"
                + " VALUES(?,'AVATAR',?,'file.png','image/png',1,NOW() - INTERVAL 2 DAY)", user, relative);
        long file = jdbc.queryForObject("SELECT id FROM files WHERE relative_path=?", Long.class, relative);
        jdbc.update("INSERT INTO reports(reporter_id,target_type,target_id,reason,evidence_snapshot,evidence_file_ids)"
                + " VALUES(?,'USER',?,'验证快照留存',JSON_OBJECT(),JSON_ARRAY(?))", user, user, file);
        Path abandoned = avatar.resolveSibling(UUID.randomUUID() + ".png");
        Files.write(abandoned, new byte[]{1});
        Files.setLastModifiedTime(abandoned, FileTime.from(Instant.now().minus(2, ChronoUnit.DAYS)));
        cleanup.sweep();
        assertThat(avatar).exists();
        assertThat(abandoned).doesNotExist();
        jdbc.update("DELETE FROM reports WHERE reporter_id=?", user);
        cleanup.collect(file);
        assertThat(avatar).doesNotExist();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files WHERE id=?", Integer.class, file)).isZero();
    }
}
