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
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.mapper.FileMapper;
import com.campusbridge.support.ContentMySqlSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.jdbc.Sql;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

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
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'Owner'),(?,?,'Reader')",
                newId(), uid(1), newId(), uid(2));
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
        transaction.executeWithoutResult(status -> profiles.updateAvatar(uid(1), png("file", "test.png")));
        UUID original = jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=?", UUID.class,
                uid(1));
        jdbc.execute("CREATE TRIGGER reject_avatar BEFORE UPDATE ON user_profiles FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test profile write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    profiles.updateAvatar(uid(1), png("file", "test.png"))))
                    .hasRootCauseMessage("test profile write failure");
        } finally {
            jdbc.execute("DROP TRIGGER reject_avatar");
        }
        assertThat(jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=?", UUID.class, uid(1)))
                .isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
        assertThat(profiles.readAvatar(uid(1)).resource().contentLength()).isPositive();
    }

    @Test
    void verificationDatabaseFailureRollsBackMetadataAndActualImage() {
        jdbc.execute("CREATE TRIGGER reject_verification BEFORE INSERT ON campus_verifications FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test verification write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    verification.submitImage(uid(1), request(), png("file", "test.png"))))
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
        var submitted = transaction.execute(status -> verification.submitImage(uid(1), request(), png("file",
                "test.png")));
        assertThat(verification.readImage(uid(1), UserRole.USER, submitted.id())
                .resource().contentLength()).isPositive();
        assertThat(verification.readImage(uid(2), UserRole.ADMIN, submitted.id())
                .resource().contentLength()).isPositive();
        assertRejected(ErrorCode.ACCESS_DENIED, () -> verification.readImage(uid(2), UserRole.USER, submitted.id()));
        assertRejected(ErrorCode.VERIFICATION_SUBMISSION_NOT_ALLOWED,
                () -> transaction.executeWithoutResult(status ->
                        verification.submitImage(uid(1), request(), png("file", "test.png"))));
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
