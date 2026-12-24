package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.service.PostService;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.governance.dto.view.MyReport;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.governance.enums.Severity;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReportDecisionService;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.integration.AuthenticatedSessionFixture;
import com.campusbridge.integration.TestCaller;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class GovernanceMySqlTest extends AuthenticatedSessionFixture implements TestCaller {
    @TempDir static Path uploads;
    @Autowired private ReportDecisionService reports;
    @Autowired private TaskService tasks;
    @Autowired private PostService posts;
    @Autowired private ObjectMapper json;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ApplicationEventPublisher events;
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
    void missingSnapshotFieldDoesNotHideOtherReportGroups() {
        long id = reports.submit(reporter, new CreateReport(ReportTarget.USER, owner, "违规资料", "核对昵称")).id();
        db.update("UPDATE reports SET evidence_snapshot=JSON_OBJECT() WHERE id=?", id);
        long other = user("Other", UserRole.USER);
        reports.submit(reporter, new CreateReport(ReportTarget.USER, other, "违规资料", "核对昵称"));

        assertThat(reports.groups(ReportState.PENDING, ReportTarget.USER, 1, 100).items())
                .anyMatch(group -> group.targetId() == owner && group.targetSummary() == null)
                .anyMatch(group -> group.targetId() == other && "Other".equals(group.targetSummary()));
    }

    @Test
    void concurrentMergedDecisionsApplyOnePenaltyAndKeepOriginalImage() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        long image = tx.execute(s -> files.save(owner, FilePurpose.AVATAR,
                new MockMultipartFile("file", "avatar.png", "image/png", png)).getId());
        db.update("""
                UPDATE user_profiles SET avatar_file_id=?, campus='仙林', college='软件学院',
                    interest_tags=JSON_ARRAY('围棋'), skill_tags=JSON_ARRAY('数学') WHERE user_id=?
                """, image, owner);
        var input = new CreateReport(ReportTarget.USER, owner, "违规资料", "核对头像");
        long secondReporter = user("Reader", UserRole.USER);
        long first = reports.submit(reporter, input).id();
        long second = reports.submit(secondReporter, input).id();
        db.update("UPDATE user_profiles SET avatar_file_id=NULL,nickname='Renamed',college=NULL WHERE user_id=?",
                owner);
        assertThat(reports.get(first).getEvidenceSnapshot()).containsEntry("campus", "仙林")
                .containsEntry("college", "软件学院").containsEntry("interestTags", List.of("围棋"))
                .containsEntry("skillTags", List.of("数学"));
        assertThat(reports.get(first).getEvidenceSnapshot()).containsEntry("nickname", "Owner");
        assertThat(reports.groups(ReportState.PENDING, ReportTarget.USER, 1, 100).items())
                .anyMatch(group -> group.targetId() == owner && group.reportCount() == 2);
        var seen = reports.detail(first).scope();
        assertThat(seen).isEqualTo(new ReportScope(2L, second));
        var request = new PunishReportRequest(seen, Severity.MODERATE, "确认违规", false, null);
        race(() -> reports.punish(first, admin, request), () -> reports.punish(second, admin, request));
        long decision = reports.get(first).getModerationDecisionId();
        assertThat(reports.get(second).getModerationDecisionId()).isEqualTo(decision);
        assertThat(reports.mine(reporter, ReportState.PUNISHED, 1, 20).items()).singleElement()
                .satisfies(row -> assertThat(row.targetSummary()).isEqualTo("Owner"));
        assertThat(reports.visibleDecision(first, reporter).id()).isEqualTo(decision);
        assertThat(reports.decision(decision).getAccountDisabled()).isFalse();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertThatThrownBy(() -> reports.visibleDecision(first, secondReporter)).isInstanceOf(BusinessException.class);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var recipients = db.queryForList("SELECT receiver_id FROM notifications WHERE type='REPORT_RESOLVED'"
                    + " AND related_type='REPORT' AND related_id IN (?,?)", Long.class, first, second);
            assertThat(recipients).containsExactlyInAnyOrder(reporter, secondReporter, owner);
        });
        String url = "/admin/reports/" + first + "/images/";
        mvc.perform(get(url + image).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk()).andExpect(content().bytes(png));
        mvc.perform(get(url + image).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get(url + (image + 1)).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void messageReportPersistsAnImmutableConversationSnapshot() throws Exception {
        long conversation = conversationBetweenOwnerAndReporter();
        db.update("INSERT INTO messages(conversation_id,sender_id,content,created_at) VALUES"
                + " (?,?,'前一条','2026-01-01 08:09:00'), (?,?,?,'2026-01-01 08:10:00'),"
                + " (?,?,'后一条','2026-01-01 08:11:00')",
                conversation, reporter, conversation, owner, "原文\n第二行", conversation, reporter);
        long message = db.queryForObject(
                "SELECT id FROM messages WHERE conversation_id=? AND sender_id=?", Long.class, conversation, owner);

        var request = new CreateReport(ReportTarget.MESSAGE, message, "不当私聊", "核对上下文");
        var response = mvc.perform(post("/reports").header("Authorization", bearer(reporter, UserRole.USER))
                        .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.targetSummary").value("原文 第二行"))
                .andExpect(jsonPath("$.data.evidenceSnapshot").doesNotHaveJsonPath())
                .andReturn().getResponse();
        long report = json.readTree(response.getContentAsByteArray()).path("data").path("id").asLong();
        assertThat(reports.get(report).getTargetOwnerId()).isEqualTo(owner);

        db.update("UPDATE messages SET content='已编辑' WHERE id=?", message);
        mvc.perform(get("/reports").header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].targetSummary").value("原文 第二行"))
                .andExpect(jsonPath("$.data.items[0].evidenceSnapshot").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].evidenceFileIds").doesNotHaveJsonPath());
        db.update("UPDATE reports SET evidence_snapshot=JSON_REMOVE(evidence_snapshot,'$.targetContent') WHERE id=?",
                report);
        assertThat(reports.mine(reporter, ReportState.PENDING, 1, 20).items()).singleElement()
                .satisfies(row -> assertThat(row.targetSummary()).isEqualTo("原文 第二行"));
        mvc.perform(get("/admin/reports/" + report).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.evidenceSnapshot.targetMessageId").value(message))
                .andExpect(jsonPath("$.data.evidenceSnapshot.messages.length()").value(3))
                .andExpect(jsonPath("$.data.evidenceSnapshot.messages[0].content").value("前一条"))
                .andExpect(jsonPath("$.data.evidenceSnapshot.messages[1].content").value("原文\n第二行"))
                .andExpect(jsonPath("$.data.evidenceSnapshot.messages[1].createdAt").value("2026-01-01T08:10:00"))
                .andExpect(jsonPath("$.data.evidenceSnapshot.messages[2].content").value("后一条"));
        reports.punish(report, admin, new PunishReportRequest(reports.detail(report).scope(),
                Severity.MODERATE, "核实私信违规", false, null));
        assertThat(reports.visibleDecision(report, owner).targetSummary()).isEqualTo("原文 第二行");
    }

    @Test
    void newReportRequiresReviewBeforeDismissalOrPunishment() throws Exception {
        var body = new CreateReport(ReportTarget.USER, owner, "资料疑问", "核对资料");
        long first = reports.submit(reporter, body).id();
        String base = "/admin/reports/" + first;
        String token = bearer(admin, UserRole.ADMIN);
        mvc.perform(get(base).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.scope.reportCount").value(1))
                .andExpect(jsonPath("$.data.scope.latestReportId").value(first));
        db.update("UPDATE user_profiles SET nickname='Changed' WHERE user_id=?", owner);
        long second = reports.submit(user("Another", UserRole.USER), body).id();
        for (String action : List.of("/dismiss", "/punish")) {
            String payload = action.equals("/dismiss") ? decisionBody(first, Map.of())
                    : decisionBody(first, Map.of("severity", "SEVERE", "disableAccount", true, "decisionNote", "违规"));
            mvc.perform(post(base + action).header("Authorization", token)
                            .contentType("application/json").content(payload))
                    .andExpect(status().isConflict());
        }
        assertThat(reports.get(first).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(reports.get(second).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertThat(reports.detail(first).scope()).isEqualTo(new ReportScope(2L, second));
        mvc.perform(post(base + "/dismiss").header("Authorization", token).contentType("application/json")
                        .content("""
                                {"scope":{"reportCount":2,"latestReportId":%d}}
                                """.formatted(second)))
                .andExpect(status().isOk());
        assertThat(reports.get(first).getModerationDecisionId()).isNotNull()
                .isEqualTo(reports.get(second).getModerationDecisionId());
    }

    private String decisionBody(long id, Map<String, Object> fields) throws Exception {
        var body = json.createObjectNode();
        fields.forEach((name, value) -> body.set(name, json.valueToTree(value)));
        body.putObject("scope").put("reportCount", 1).put("latestReportId", id);
        return json.writeValueAsString(body);
    }

    @Test
    void moderateUserReportLeavesAccountEnabledAndRestrictsDecisionFields() throws Exception {
        long id = reports.submit(reporter, new CreateReport(ReportTarget.USER, owner, "违规资料", "请核对")).id();
        String punishPath = "/admin/reports/" + id + "/punish";
        mvc.perform(post(punishPath).header("Authorization", bearer(admin, UserRole.ADMIN))
                        .contentType("application/json").content(decisionBody(id, Map.of("severity", "MODERATE"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("decisionNote"));
        mvc.perform(post(punishPath).header("Authorization", bearer(admin, UserRole.ADMIN))
                        .contentType("application/json")
                        .content(decisionBody(id, Map.of("severity", "MODERATE", "disableAccount", true,
                                "decisionNote", "核实资料违规"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.PENDING);
        mvc.perform(post(punishPath).header("Authorization", bearer(admin, UserRole.ADMIN))
                        .contentType("application/json")
                        .content(decisionBody(id, Map.of("severity", "MODERATE",
                                "decisionNote", "核实资料违规"))))
                .andExpect(status().isOk());
        var result = reports.decision(reports.get(id).getModerationDecisionId());
        assertThat(result.getAccountDisabled()).isFalse();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        String decisionPath = "/reports/" + id + "/decision";
        for (long viewer : List.of(reporter, owner)) {
            mvc.perform(get(decisionPath).header("Authorization", bearer(viewer, UserRole.USER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(result.getId()))
                    .andExpect(jsonPath("$.data.targetSummary").value("Owner"))
                    .andExpect(jsonPath("$.data.reporterId").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.data.evidenceSnapshot").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.data.action").value("PUNISHED"))
                    .andExpect(jsonPath("$.data.creditDeducted").doesNotExist())
                    .andExpect(jsonPath("$.data.handlerId").doesNotHaveJsonPath());
        }
        long stranger = user("Stranger", UserRole.USER);
        mvc.perform(get(decisionPath).header("Authorization", bearer(stranger, UserRole.USER)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/admin/moderation-decisions/" + result.getId())
                        .header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.handlerId").value(admin));
    }

    @Test
    void taskReportRejectsRejectedAndOwnTasks() {
        for (String status : List.of("REJECTED", "OPEN")) {
            String title = UUID.randomUUID().toString();
            db.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',
                    NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE','Deliver',?,?,?)
                """, owner, title, status);
            long task = db.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
            var request = new CreateReport(ReportTarget.TASK, task, "违规任务", "请核对");
            long actor = status.equals("REJECTED") ? admin : owner;
            assertThatThrownBy(() -> reports.submit(actor, request)).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(
                            status.equals("OPEN") ? ErrorCode.ACCESS_DENIED : ErrorCode.TASK_NOT_FOUND));
        }
    }

    @Test
    void taskReportClosesPendingReviewAndRefundsEscrow() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        long avatar = tx.execute(s -> files.save(owner, FilePurpose.AVATAR,
                new MockMultipartFile("file", "fixture.png", "image/png", png)).getId());
        db.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                        + "student_number_hash,school,evidence_file_id,status) VALUES"
                        + "(?,'fixture','fixture',SHA2(?,256),'测试学校',?,'VERIFIED')",
                owner, "fixture-" + owner, avatar);
        db.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,100)", owner);

        var deadline = LocalDateTime.now().plusDays(2);
        String privateText = "取物要签到后走侧门，联系 student@example.test";
        var creation = new CreateTaskRequest(TaskCategory.ERRAND, null, "取物", "领取寄存物",
                Campus.仙林, "一号楼", null, deadline, deadline.plusDays(1),
                RewardType.ONLINE, null, "送达", false, privateText, 20);
        long task = tasks.createTask(asVerified(owner), creation).id();
        long report = reports.submit(asCaller(admin, UserRole.ADMIN, false),
                new CreateReport(ReportTarget.TASK, task, "违规任务", "请核对")).id();

        long ticket = db.queryForObject(
                "SELECT id FROM content_review_tickets WHERE target_type='TASK' AND target_id=?", Long.class, task);
        mvc.perform(get("/admin/content-reviews/" + ticket)
                        .header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.textSnapshot.routeHint").value(privateText));
        mvc.perform(get("/admin/content-reviews/" + ticket)
                        .header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/tasks/" + task).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isNotFound());

        String reason = "审核发现违规。".repeat(60);
        var decision = reports.punish(report, admin, new PunishReportRequest(
                reports.detail(report).scope(), Severity.MODERATE, reason, false, null));
        assertThat(tickets.get(ticket).getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(db.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, task))
                .isEqualTo("CANCELLED");
        assertThat(db.queryForObject("SELECT status FROM payment_orders WHERE biz_type='TASK_ESCROW' AND biz_id=?",
                String.class, task)).isEqualTo("REFUNDED");
        assertThat(db.queryForMap("SELECT balance, frozen_balance FROM point_accounts WHERE user_id=?", owner))
                .containsEntry("balance", 100).containsEntry("frozen_balance", 0);
        assertThat(db.queryForObject("SELECT decision_note FROM moderation_decisions WHERE id=?",
                String.class, decision.getId())).isEqualTo(reason);
    }

    @Test
    void reportDescriptionMustBeProvided() throws Exception {
        mvc.perform(post("/reports").header("Authorization", bearer(reporter, UserRole.USER))
                        .contentType("application/json")
                        .content("{\"targetType\":\"USER\",\"targetId\":" + owner + ",\"reason\":\"资料疑问\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dismissingAReportDoesNotPunishTheOwner() throws Exception {
        var body = new CreateReport(ReportTarget.USER, owner, "资料疑问", "请核对资料");
        long id = reports.submit(reporter, body).id();
        mvc.perform(post("/admin/reports/" + id + "/dismiss")
                        .header("Authorization", bearer(admin, UserRole.ADMIN))
                        .contentType("application/json").content(decisionBody(id, Map.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.action").value("DISMISSED"))
                .andExpect(jsonPath("$.data.decisionNote").value("举报未成立"))
                .andExpect(jsonPath("$.data.creditDeducted").doesNotExist());
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.DISMISSED);
        assertThatThrownBy(() -> reports.visibleDecision(id, owner)).isInstanceOf(BusinessException.class);
    }

    @Test
    void severePenaltyDisablesTheAccount() {
        var body = new CreateReport(ReportTarget.USER, owner, "严重违规", "核对账号资料");
        long id = reports.submit(reporter, body).id();
        var result = reports.punish(id, admin, new PunishReportRequest(
                reports.detail(id).scope(), Severity.SEVERE, "核实账号违规", true, 3));
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isZero();
        assertThat(db.queryForObject("""
                SELECT DATEDIFF(disabled_until, NOW()) FROM users WHERE id = ?
                """, Integer.class, owner)).isEqualTo(3);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(db.queryForObject("""
                SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = 'ACCOUNT_DISABLED'
                """, Integer.class, owner)).isOne());
    }

    @Test
    void severeReportAppliesFullPenaltyAndPersistsRequestedBanDuration() throws Exception {
        long id = reports.submit(reporter, new CreateReport(ReportTarget.USER, owner, "严重违规", "请核对")).id();
        String reason = "核实有严重违规";
        LocalDateTime before = db.queryForObject("SELECT NOW()", LocalDateTime.class);
        mvc.perform(post("/admin/reports/" + id + "/punish")
                        .header("Authorization", bearer(admin, UserRole.ADMIN))
                        .contentType("application/json")
                        .content(decisionBody(id, Map.of("severity", "SEVERE", "disableAccount", true, "disableDays", 7,
                                "decisionNote", "核实有严重违规"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditDeducted").doesNotExist())
                .andExpect(jsonPath("$.data.accountDisabled").value(true));

        var report = reports.get(id);
        assertThat(report.getStatus()).isEqualTo(ReportState.PUNISHED);
        assertThat(reports.decision(report.getModerationDecisionId()).getSeverity()).isEqualTo(Severity.SEVERE);
        assertThat(db.queryForObject("SELECT disabled_reason FROM users WHERE id=?", String.class, owner))
                .isEqualTo(reason);
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isZero();
        LocalDateTime after = db.queryForObject("SELECT NOW()", LocalDateTime.class);
        assertThat(db.queryForObject("SELECT disabled_until FROM users WHERE id=?", LocalDateTime.class, owner))
                .isBetween(before.plusDays(7), after.plusDays(7));
    }

    @Test
    void myReportsSummarizeAllTargetTypesFromStoredSnapshots() {
        db.update("INSERT INTO posts(author_id,title,content) VALUES (?,'帖子标题','帖子正文')", owner);
        long post = db.queryForObject("SELECT id FROM posts WHERE author_id=?", Long.class, owner);
        String longReply = "回".repeat(85);
        db.update("INSERT INTO replies(post_id,author_id,content) VALUES (?,?,?)", post, owner, longReply);
        long reply = db.queryForObject("SELECT id FROM replies WHERE post_id=?", Long.class, post);
        db.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','任务正文','仙林','地点',NOW()+INTERVAL 1 DAY,NOW()+INTERVAL 2 DAY,'FREE',
                    '送达',?,'任务标题','OPEN')
                """, owner);
        long task = db.queryForObject("SELECT id FROM tasks WHERE requester_id=?", Long.class, owner);
        long conversation = conversationBetweenOwnerAndReporter();
        db.update("INSERT INTO messages(conversation_id,sender_id,content) VALUES (?,?,?)",
                conversation, owner, "第一行\n第二行");
        long message = db.queryForObject("SELECT id FROM messages WHERE conversation_id=?", Long.class, conversation);

        for (var report : List.of(
                new CreateReport(ReportTarget.POST, post, "举报", "请核对"),
                new CreateReport(ReportTarget.REPLY, reply, "举报", "请核对"),
                new CreateReport(ReportTarget.TASK, task, "举报", "请核对"),
                new CreateReport(ReportTarget.MESSAGE, message, "举报", "请核对"),
                new CreateReport(ReportTarget.USER, owner, "举报", "请核对"))) {
            assertThatThrownBy(() -> reports.submit(owner, report))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("不能举报本人");
            reports.submit(reporter, report);
        }
        assertThat(reports.mine(owner, null, 1, 20).items()).isEmpty();

        db.update("UPDATE posts SET title='新帖子标题' WHERE id=?", post);
        db.update("UPDATE messages SET content='消息已修改' WHERE id=?", message);
        db.update("UPDATE user_profiles SET nickname='新昵称' WHERE user_id=?", owner);

        assertThat(reports.mine(reporter, null, 1, 20).items())
                .extracting(MyReport::targetType, MyReport::targetId, MyReport::targetSummary)
                .containsExactlyInAnyOrder(
                        tuple(ReportTarget.POST, post, "帖子标题"),
                        tuple(ReportTarget.REPLY, reply, "回".repeat(79) + "…"),
                        tuple(ReportTarget.TASK, task, "任务标题"),
                        tuple(ReportTarget.MESSAGE, message, "第一行 第二行"),
                        tuple(ReportTarget.USER, owner, "Owner"));
    }

    @Test
    void failedPenaltyRollsBackTheAccountDecisionAndReport() {
        var body = new CreateReport(ReportTarget.USER, owner, "违规", "请核实资料");
        long id = reports.submit(reporter, body).id();
        db.update("UPDATE users SET role='ADMIN' WHERE id=?", owner);
        var request = new PunishReportRequest(
                reports.detail(id).scope(), Severity.SEVERE, "核实账号违规", true, null);
        assertThatThrownBy(() -> reports.punish(id, admin, request))
                .isInstanceOf(BusinessException.class);
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM moderation_decisions WHERE target_type='USER'"
                + " AND target_id=?", Integer.class, owner)).isZero();
        assertThat(db.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
    }

    @Test
    void approvalWaitsForPostBeforeLockingTheTicketDuringDeletion() throws Exception {
        long post = posts.createPost(owner, new CreatePostRequest("课程提醒", "活动签到", List.of())).id();
        long ticket = db.queryForObject(
                "SELECT id FROM content_review_tickets WHERE target_type='POST' AND target_id=?",
                Long.class, post);
        var approval = tx.execute(status -> {
            db.queryForObject("SELECT id FROM posts WHERE id=? FOR UPDATE", Long.class, post);
            var pending = CompletableFuture.runAsync(() ->
                    assertThatThrownBy(() -> tickets.decide(ticket, admin, true, null))
                            .isInstanceOfSatisfying(BusinessException.class,
                                    ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT)));
            await().atMost(Duration.ofSeconds(5)).until(() -> db.queryForObject("""
                    SELECT EXISTS(SELECT 1 FROM performance_schema.data_locks
                      WHERE OBJECT_SCHEMA=DATABASE() AND OBJECT_NAME='posts' AND INDEX_NAME='PRIMARY'
                        AND LOCK_DATA=? AND LOCK_STATUS='WAITING')
                    """, Boolean.class, Long.toString(post)));
            posts.deletePost(owner, post);
            return pending;
        });
        approval.get(5, TimeUnit.SECONDS);
        assertThat(tickets.get(ticket).getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(db.queryForObject("SELECT status FROM posts WHERE id=?", String.class, post)).isEqualTo("DELETED");
    }

    @Test
    void latestReviewExposesOnlyTheAuthorsCurrentDecision() throws Exception {
        String title = UUID.randomUUID().toString();
        db.update("INSERT INTO posts(author_id,title,content,status) VALUES(?,?,'正文','PENDING_REVIEW')", owner, title);
        long post = db.queryForObject("SELECT id FROM posts WHERE title=?", Long.class, title);
        tx.executeWithoutResult(s -> events.publishEvent(new ContentReviewRequested(
                ContentTarget.POST, post, owner, Map.of("title", title), List.of(), "审核内部原因")));
        long id = db.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='POST' AND target_id=?",
                Long.class, post);
        tickets.decide(id, admin, false, "请补充时间");
        String path = "/users/me/content-reviews/POST/" + post;
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decisionNote").value("请补充时间"))
                .andExpect(jsonPath("$.data.handlerId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.hitReason").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.textSnapshot").doesNotHaveJsonPath());
        db.update("UPDATE posts SET status='PENDING_REVIEW' WHERE id=?", post);
        tx.executeWithoutResult(s -> events.publishEvent(new ContentReviewRequested(
                ContentTarget.POST, post, owner, Map.of("title", title), List.of(), "再次送审")));
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.decisionNote").doesNotExist());
    }

    @Test
    void contentReviewNotificationsLinkToTheReviewedPostOrTaskAfterCommit() {
        String title = UUID.randomUUID().toString();
        db.update("INSERT INTO posts(author_id,title,content,status) VALUES(?,?,'待审核正文','PENDING_REVIEW')",
                owner, title);
        long post = db.queryForObject("SELECT id FROM posts WHERE author_id=? AND title=?", Long.class, owner, title);
        db.update("""
                INSERT INTO tasks(category, matching_mode, description, campus, location, deadline,
                    delivery_deadline, reward_type,
                    completion_standard, requester_id, title, status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',
                    NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE',
                        'Deliver',?,?,'PENDING_REVIEW')
                """, owner, title);
        long task = db.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", Long.class,
                owner, title);
        tx.executeWithoutResult(s -> {
            events.publishEvent(new ContentReviewRequested(ContentTarget.POST, post, owner, Map.of("title", title),
                    List.of(), "待审核"));
            events.publishEvent(new ContentReviewRequested(ContentTarget.TASK, task, owner,
                Map.of("title", title, "termsVersion", 1),
                    List.of(), "待审核"));
        });
        for (var type : ContentTarget.values()) {
            long target = type == ContentTarget.POST ? post : task;
            long ticket = db.queryForObject(
                    "SELECT id FROM content_review_tickets WHERE target_type=? AND target_id=?",
                    Long.class, type.name(), target);
            tickets.decide(ticket, admin, true, null);
        }
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var targets = db.queryForList("""
                    SELECT CONCAT(related_type,':',related_id) FROM notifications
                    WHERE receiver_id=? AND type='CONTENT_REVIEWED'
                    """, String.class, owner);
            assertThat(targets).containsExactlyInAnyOrder("POST:" + post, "TASK:" + task);
        });
    }

    @Test
    void reviewAndWithdrawalCommitOnlyOneBusinessTransition() throws Exception {
        String title = UUID.randomUUID().toString();
        db.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',
                    NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE','Deliver',?,?,'PENDING_REVIEW')
                """, owner, title);
        long task = db.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
        var requested = new ContentReviewRequested(ContentTarget.TASK, task, owner,
                Map.of("title", title, "termsVersion", 1),
                List.of(), "签到");
        tx.executeWithoutResult(s -> events.publishEvent(requested));
        long id = db.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='TASK' AND target_id=?",
                Long.class, task);
        assertThat(tickets.get(id).getTextSnapshot()).containsEntry("title", title);
        race(() -> tickets.decide(id, admin, true, null), () -> tx.execute(s -> {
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
        String values = state.equals("CANCELLED")
                ? "cancelled_at=NOW(),cancellation_reason='REVIEW_WITHDRAWN'," : "";
        if (db.update("UPDATE tasks SET " + values + "status=? WHERE id=? AND status='PENDING_REVIEW'",
                state, id) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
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

    private long conversationBetweenOwnerAndReporter() {
        db.update("INSERT INTO conversations(user_a_id,user_b_id) VALUES(?,?)", owner, reporter);
        long conversation = db.queryForObject(
                "SELECT id FROM conversations WHERE user_a_id=? AND user_b_id=?", Long.class, owner, reporter);
        db.update("INSERT INTO conversation_participants(conversation_id,user_id) VALUES(?,?),(?,?)",
                conversation, owner, conversation, reporter);
        return conversation;
    }

    private long user(String label, UserRole role) {
        String email = UUID.randomUUID() + "@example.test";
        db.update("INSERT INTO users(email,password_hash,role) VALUES(?,'unused',?)", email, role.name());
        long id = db.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        db.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?,?)", id, label);
        return id;
    }

    private String bearer(long id, UserRole role) {
        return "Bearer " + tokens.issueAccessToken(id, role, true, SESSION);
    }
}
