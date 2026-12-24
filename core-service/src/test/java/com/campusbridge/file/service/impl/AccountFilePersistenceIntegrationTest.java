package com.campusbridge.file.service.impl;

import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.impl.UserProfileServiceImpl;
import com.campusbridge.account.service.impl.VerificationServiceImpl;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.mapper.FileMapper;
import com.campusbridge.support.ContentMySqlSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.jdbc.Sql;

import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
@Sql(executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD, statements = {
    "DELETE FROM campus_verifications", "DELETE FROM user_profiles", "DELETE FROM files", "DELETE FROM users"
})
class AccountFilePersistenceIntegrationTest extends ContentMySqlSupport {
    @TempDir
    Path root;
    private UserProfileServiceImpl profiles;
    private VerificationServiceImpl verification;
    private FileServiceImpl files;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Owner'),(2,'Reader')");
        files = new FileServiceImpl(session.getMapper(FileMapper.class), root.toString());
        files.initialize();
        profiles = new UserProfileServiceImpl(session.getMapper(UserMapper.class),
                session.getMapper(UserProfileMapper.class),
                new ContentChecker(), new IdentityCipher("test-only"),
                mock(ApplicationEventPublisher.class), session.getMapper(CampusVerificationMapper.class),
                files, new ApiPaths("/api/v1"));
        verification = new VerificationServiceImpl(session.getMapper(CampusVerificationMapper.class),
                session.getMapper(UserMapper.class), files, new IdentityCipher("test-only"),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
    }

    @Test
    void avatarDatabaseFailureKeepsPreviousReferenceAndRemovesNewFile() throws Exception {
        transaction.executeWithoutResult(status -> profiles.updateAvatar(1L, png("file", "test.png")));
        Long original = jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=1", Long.class);
        jdbc.execute("CREATE TRIGGER reject_avatar BEFORE UPDATE ON user_profiles FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test profile write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    profiles.updateAvatar(1L, png("file", "test.png"))))
                    .hasRootCauseMessage("test profile write failure");
        } finally {
            jdbc.execute("DROP TRIGGER reject_avatar");
        }
        assertThat(jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=1", Long.class))
                .isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
        assertThat(profiles.readAvatar(1L).resource().contentLength()).isPositive();
    }

    @Test
    void verificationDatabaseFailureRollsBackMetadataAndActualImage() {
        jdbc.execute("CREATE TRIGGER reject_verification BEFORE INSERT ON campus_verifications FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test verification write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    verification.submitImage(1L, request(), png("file", "test.png"))))
                    .hasRootCauseMessage("test verification write failure");
        } finally {
            jdbc.execute("DROP TRIGGER reject_verification");
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM campus_verifications", Integer.class)).isZero();
        assertThat(fileCount()).isZero();
    }

    @Test
    void committedVerificationIsPrivateAndDuplicateSubmissionDoesNotCreateFiles() throws Exception {
        var submitted = transaction.execute(status -> verification.submitImage(1L, request(), png("file", "test.png")));
        assertThat(verification.readImage(1L, UserRole.USER, submitted.id()).resource().contentLength()).isPositive();
        assertThat(verification.readImage(2L, UserRole.ADMIN, submitted.id()).resource().contentLength()).isPositive();
        assertThatThrownBy(() -> verification.readImage(2L, UserRole.USER, submitted.id()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                verification.submitImage(1L, request(), png("file", "test.png"))))
                .isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
    }

    private CreateVerificationRequest request() {
        return new CreateVerificationRequest("Test Student", "12345678", "Test Campus", null);
    }

    private long fileCount() {
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).count();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
