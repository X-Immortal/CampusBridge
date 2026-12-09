package com.campusbridge.core.file;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.file.task.FileCleanup;
import com.campusbridge.core.governance.dto.request.CreateReport;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class FileCleanupMySqlTest {
    @TempDir static Path root;
    @Autowired private FileCleanup cleanup;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PostService posts;
    @Autowired private ReportDecisionService reports;
    @Autowired private ReviewTicketService tickets;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
        properties.add("campusbridge.files.root", () -> root.toString());
    }

    private long createUser() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'unused')", email);
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    @Test
    void editingKeepsImageOrderAndProtectsReportAndReviewSnapshots() throws Exception {
        long owner = createUser();
        long reporter = createUser();
        long post = posts.createPost(owner, new CreatePostRequest("图文公告", "内容", List.of("校园")),
                List.of(image("one.png"), image("two.png"), image("three.png"))).id();
        var original = postImageIds(post, owner);
        posts.updatePost(owner, post, new UpdatePostRequest("图文公告", "修改正文", List.of(), null));
        assertThat(postImageIds(post, owner)).containsExactlyElementsOf(original);
        assertThatThrownBy(() -> posts.updatePost(owner, post,
                new UpdatePostRequest("图文公告", "正文", List.of(), List.of(original.get(0), original.get(0)))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> posts.updatePost(owner, post,
                new UpdatePostRequest("图文公告", "正文", List.of(), List.of(Long.MAX_VALUE))))
                .isInstanceOf(BusinessException.class);

        reports.submit(reporter, new CreateReport(ReportTarget.POST, post, "核对配图", "请核对原始配图"));
        var firstUpdate = posts.updatePost(owner, post,
                new UpdatePostRequest("图文公告", "修改正文", List.of(), List.of(original.get(2), original.get(0))),
                List.of(image("four.png")));
        assertThat(firstUpdate.status()).isEqualTo(PostStatus.PUBLISHED);
        var updated = postImageIds(post, owner);
        assertThat(updated).hasSize(3).startsWith(original.get(2), original.get(0));
        assertThat(updated.get(2)).isNotIn(original);
        cleanup.collect(original.get(1));
        assertThat(fileCount(original.get(1))).isEqualTo(1);

        long existingFiles = storedFileCount(owner);
        var invalidImage = new MockMultipartFile("files", "bad.png", "image/png", new byte[]{1, 2, 3});
        var validImage = image("valid.png");
        var request = new UpdatePostRequest("图文公告", "修改正文", List.of(), List.of());
        assertThatThrownBy(() -> posts.updatePost(owner, post, request, List.of(validImage, invalidImage)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.UNSUPPORTED_MEDIA_TYPE));
        assertThatThrownBy(() -> posts.updatePost(owner, post,
                new UpdatePostRequest("图文公告", "微 信", List.of(), List.of()), List.of(validImage)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTENT_BLOCKED));
        assertThat(storedFileCount(owner)).isEqualTo(existingFiles);
        assertThat(postImageIds(post, owner)).containsExactlyElementsOf(updated);

        var reviewed = posts.updatePost(owner, post,
                new UpdatePostRequest("图文公告", "活动签到", List.of(), List.of(updated.get(1))),
                List.of(image("for-review.png")));
        assertThat(reviewed.status()).isEqualTo(PostStatus.PENDING_REVIEW);
        var reviewIds = postImageIds(post, owner);
        long ticket = jdbc.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='POST' "
                + "AND target_id=? AND status='PENDING'", Long.class, post);
        assertThat(tickets.get(ticket).getFileIds()).containsExactlyElementsOf(reviewIds);
        assertThat(reviewIds).hasSize(2).startsWith(updated.get(1));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(fileCount(updated.get(2))).isZero());
        assertThat(fileCount(updated.get(0))).isEqualTo(1);
    }

    private List<Long> postImageIds(long post, long owner) {
        return posts.detail(post, owner, false).images().stream().map(FileView::id).toList();
    }

    private long storedFileCount(long user) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM files WHERE uploader_id=?", Long.class, user);
    }

    private int fileCount(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM files WHERE id=?", Integer.class, id);
    }

    private MockMultipartFile image(String name) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return new MockMultipartFile("files", name, "image/png", bytes.toByteArray());
    }

    @Test
    void collectorPreservesReportEvidenceAndRemovesOldUnownedFiles() throws Exception {
        long user = createUser();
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
