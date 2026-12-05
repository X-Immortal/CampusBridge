package com.campusbridge.core.governance;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentReviewHandler;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.governance.dto.CreateReport;
import com.campusbridge.core.governance.dto.ResolveReports;
import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.enums.Severity;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.mapper.ReviewTicketMapper;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import com.campusbridge.core.integration.AuthenticatedSessionFixture;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static org.awaitility.Awaitility.await;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class GovernanceMySqlTest extends AuthenticatedSessionFixture {
    @TempDir static Path uploads;
    @Autowired private ReportDecisionService reports;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private ReviewTicketMapper ticketRows;
    @Autowired private JdbcTemplate db;
    @Autowired private FileService files;
    @Autowired private TransactionTemplate tx;
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    private long owner;
    private long reporter;
    private long admin;

    @DynamicPropertySource
    static void stores(DynamicPropertyRegistry config) {
        config.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        config.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        config.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        config.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
        config.add("campusbridge.files.root", () -> uploads.toString());
    }

    @BeforeEach
    void users() {
        assertThat(db.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        owner = user("Owner", UserRole.USER);
        reporter = user("Reporter", UserRole.USER);
        admin = user("Admin", UserRole.ADMIN);
    }

    @Test
    void concurrentMergedDecisionsApplyOnePenaltyAndKeepOriginalImage() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        long image = tx.execute(s -> files.save(owner, FilePurpose.AVATAR,
                new MockMultipartFile("file", "avatar.png", "image/png", png)).getId());
        db.update("UPDATE user_profiles SET avatar_file_id=? WHERE user_id=?", image, owner);
        var input = new CreateReport(ReportTarget.USER, owner, "违规资料", "核对头像");
        long secondReporter = user("Reader", UserRole.USER);
        long first = reports.submit(reporter, input).id();
        long second = reports.submit(secondReporter, input).id();
        db.update("UPDATE user_profiles SET avatar_file_id=NULL,nickname='Renamed' WHERE user_id=?", owner);
        assertThat(reports.get(first).getEvidenceSnapshot()).containsEntry("nickname", "Owner");
        assertThat(reports.groups(ReportState.PENDING, ReportTarget.USER, 1, 100).getItems())
                .anyMatch(group -> group.targetId() == owner && group.reportCount() == 2);
        var resolve = new ResolveReports(DecisionAction.PUNISHED, Severity.MODERATE, false, "确认违规");
        race(() -> reports.resolve(first, admin, resolve), () -> reports.resolve(second, admin, resolve));
        long decision = reports.get(first).getModerationDecisionId();
        assertThat(reports.get(second).getModerationDecisionId()).isEqualTo(decision);
        assertThat(db.queryForObject("SELECT score FROM user_credits WHERE user_id=?", Integer.class, owner))
                .isEqualTo(50);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM credit_records WHERE user_id=? AND source_id=?",
                Integer.class, owner, decision)).isOne();
        assertThat(reports.mine(reporter, ReportState.PUNISHED, 1, 20).getTotal()).isOne();
        assertThat(reports.visibleDecision(first, reporter).getId()).isEqualTo(decision);
        assertThatThrownBy(() -> reports.visibleDecision(first, secondReporter)).isInstanceOf(BusinessException.class);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var recipients = db.queryForList("SELECT receiver_id FROM notifications WHERE type='REPORT_RESOLVED'"
                    + " AND related_type='REPORT' AND related_id IN (?,?)", Long.class, first, second);
            assertThat(recipients).containsExactlyInAnyOrder(reporter, secondReporter, owner);
        });
        String url = "/api/v1/admin/reports/" + first + "/images/";
        mvc.perform(get(url + image).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk()).andExpect(content().bytes(png));
        mvc.perform(get(url + image).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get(url + (image + 1)).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void reportDescriptionMustBeProvided() throws Exception {
        mvc.perform(post("/api/v1/reports").header("Authorization", bearer(reporter, UserRole.USER))
                        .contentType("application/json")
                        .content("{\"targetType\":\"USER\",\"targetId\":" + owner + ",\"reason\":\"资料疑问\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dismissingAReportDoesNotPunishTheOwner() {
        var body = new CreateReport(ReportTarget.USER, owner, "资料疑问", "请核对资料");
        long id = reports.submit(reporter, body).id();
        var result = reports.resolve(id, admin, new ResolveReports(DecisionAction.DISMISSED, null, false, null));
        assertThat(result.getCreditDeducted()).isZero();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.DISMISSED);
        assertThatThrownBy(() -> reports.visibleDecision(id, owner)).isInstanceOf(BusinessException.class);
    }

    @Test
    void penaltyRecordsRemainingCreditAndDisablesTheAccount() {
        db.update("UPDATE user_credits SET score=6,level='POOR' WHERE user_id=?", owner);
        var body = new CreateReport(ReportTarget.USER, owner, "严重违规", "核对账号资料");
        long id = reports.submit(reporter, body).id();
        var result = reports.resolve(id, admin, new ResolveReports(DecisionAction.PUNISHED, Severity.SEVERE,
                true, "核实账号违规"));
        assertThat(result.getCreditDeducted()).isEqualTo(6);
        assertThat(reports.decision(result.getId()).getCreditDeducted()).isEqualTo(6);
        assertThat(db.queryForObject("SELECT score FROM user_credits WHERE user_id=?", Integer.class, owner)).isZero();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isZero();
    }

    @Test
    void failedPenaltyRollsBackTheAccountDecisionAndReport() {
        var body = new CreateReport(ReportTarget.USER, owner, "违规", "请核实资料");
        long id = reports.submit(reporter, body).id();
        db.update("DELETE FROM user_credits WHERE user_id=?", owner);
        assertThatThrownBy(() -> reports.resolve(id, admin, new ResolveReports(DecisionAction.PUNISHED,
                Severity.SEVERE, true, "核实账号违规"))).isInstanceOf(BusinessException.class);
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM moderation_decisions WHERE target_type='USER'"
                + " AND target_id=?", Integer.class, owner)).isZero();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
    }

    @Test
    void reviewAndWithdrawalCommitOnlyOneBusinessTransition() throws Exception {
        String title = UUID.randomUUID().toString();
        db.update("INSERT INTO tasks(requester_id,title,status) VALUES(?,?,'PENDING_REVIEW')", owner, title);
        long task = db.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
        var requested = new ContentReviewRequested(ContentTarget.TASK, task, owner, Map.of("title", title),
                List.of(), "签到");
        tx.executeWithoutResult(s -> events.publishEvent(requested));
        long id = db.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='TASK' AND target_id=?",
                Long.class, task);
        assertThat(tickets.get(id).getTextSnapshot()).containsEntry("title", title);
        var handler = new ContentReviewHandler() {
            public ContentTarget targetType() {
                return ContentTarget.TASK;
            }

            public void approve(long targetId, long adminId) {
                change(targetId, "OPEN");
            }

            public void reject(long targetId, long adminId, String reason) {
                change(targetId, "REJECTED");
            }
        };
        var service = new ReviewTicketService(ticketRows, List.of(handler), files, events);
        race(() -> tx.execute(s -> service.decide(id, admin, true, null)), () -> tx.execute(s -> {
            change(task, "CANCELLED");
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, task, owner));
            return null;
        }));
        var state = tickets.get(id).getStatus();
        assertThat(state).isIn(TicketStatus.APPROVED, TicketStatus.CANCELLED);
        assertThat(db.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, task))
                .isEqualTo(state == TicketStatus.APPROVED ? "OPEN" : "CANCELLED");
    }

    private void change(long id, String state) {
        if (db.update("UPDATE tasks SET status=? WHERE id=? AND status='PENDING_REVIEW'", state, id) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
    }

    private void race(Callable<?> first, Callable<?> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> attempt(first, start));
            var b = pool.submit(() -> attempt(second, start));
            start.countDown();
            assertThat(List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
    }

    private boolean attempt(Callable<?> action, CountDownLatch start) throws Exception {
        start.await();
        try {
            action.call();
            return true;
        } catch (BusinessException conflict) {
            assertThat(conflict.getErrorCode().getHttpStatus().value()).isEqualTo(409);
            return false;
        }
    }

    private long user(String label, UserRole role) {
        String email = UUID.randomUUID() + "@example.test";
        db.update("INSERT INTO users(email,password_hash,role) VALUES(?,'unused',?)", email, role.name());
        long id = db.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        db.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?,?)", id, label);
        db.update("INSERT INTO user_credits(user_id) VALUES(?)", id);
        return id;
    }

    private String bearer(long id, UserRole role) {
        return "Bearer " + tokens.issueAccessToken(id, role, SESSION);
    }
}
