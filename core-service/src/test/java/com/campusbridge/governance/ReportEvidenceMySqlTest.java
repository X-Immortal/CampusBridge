package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.governance.dto.view.MyReport;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.governance.enums.Severity;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReportDecisionService;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ReportEvidenceMySqlTest extends GovernanceMySqlSupport {
    @Autowired private ReportDecisionService reports;
    @Autowired private ObjectMapper json;
    @Autowired private TaskService tasks;
    @Autowired private ReviewTicketService tickets;
    @Autowired private FileService files;

    @Test
    void missingSnapshotFieldDoesNotHideOtherReportGroups() {
        long id = reports.submit(reporter, new CreateReport(ReportTarget.USER, owner, "违规资料", "核对昵称")).id();
        jdbc.update("UPDATE reports SET evidence_snapshot=JSON_OBJECT() WHERE id=?", id);
        long other = insertUserWithProfile("Other");
        reports.submit(reporter, new CreateReport(ReportTarget.USER, other, "违规资料", "核对昵称"));

        assertThat(reports.groups(ReportState.PENDING, ReportTarget.USER, 1, 100).items())
                .anyMatch(group -> group.targetId() == owner && group.targetSummary() == null)
                .anyMatch(group -> group.targetId() == other && "Other".equals(group.targetSummary()));
    }

    @Test
    void messageReportPersistsAnImmutableConversationSnapshot() throws Exception {
        long conversation = conversationBetweenOwnerAndReporter();
        jdbc.update("INSERT INTO messages(conversation_id,sender_id,content,created_at) VALUES"
                + " (?,?,'前一条','2026-01-01 08:09:00'), (?,?,?,'2026-01-01 08:10:00'),"
                + " (?,?,'后一条','2026-01-01 08:11:00')",
                conversation, reporter, conversation, owner, "原文\n第二行", conversation, reporter);
        long message = jdbc.queryForObject(
                "SELECT id FROM messages WHERE conversation_id=? AND sender_id=?", Long.class, conversation, owner);

        var request = new CreateReport(ReportTarget.MESSAGE, message, "不当私聊", "核对上下文");
        var response = mvc.perform(post("/reports").header("Authorization", bearer(reporter, UserRole.USER))
                        .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.targetSummary").value("原文 第二行"))
                .andExpect(jsonPath("$.data.evidenceSnapshot").doesNotHaveJsonPath())
                .andReturn().getResponse();
        long report = json.readTree(response.getContentAsByteArray()).path("data").path("id").asLong();
        assertThat(reports.get(report).getTargetOwnerId()).isEqualTo(owner);

        jdbc.update("UPDATE messages SET content='已编辑' WHERE id=?", message);
        mvc.perform(get("/reports").header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].targetSummary").value("原文 第二行"))
                .andExpect(jsonPath("$.data.items[0].evidenceSnapshot").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].evidenceFileIds").doesNotHaveJsonPath());
        jdbc.update("UPDATE reports SET evidence_snapshot=JSON_REMOVE(evidence_snapshot,'$.targetContent') WHERE id=?",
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
    void rejectedTaskIsUnavailableToReporters() {
        String title = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,delivery_deadline,
                    reward_type,completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE','Deliver',?,?,'REJECTED')
                """, owner, title);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
        var request = new CreateReport(ReportTarget.TASK, task, "违规任务", "请核对");
        assertRejected(ErrorCode.TASK_NOT_FOUND, () -> reports.submit(admin, request));
    }

    @Test
    void taskReportClosesPendingReviewAndRefundsEscrow() throws Exception {
        long avatar = tx.execute(s -> files.save(owner, FilePurpose.AVATAR,
                png("file", "fixture.png")).getId());
        jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                        + "student_number_hash,school,evidence_file_id,status) VALUES"
                        + "(?,'fixture','fixture',SHA2(?,256),'测试学校',?,'VERIFIED')",
                owner, "fixture-" + owner, avatar);
        jdbc.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,100)", owner);

        var deadline = LocalDateTime.now().plusDays(2);
        String privateText = "取物要签到后走侧门，联系 student@example.test";
        var creation = new CreateTaskRequest(TaskCategory.ERRAND, null, "取物", "领取寄存物",
                Campus.仙林, "一号楼", null, deadline, deadline.plusDays(1),
                RewardType.ONLINE, null, "送达", false, privateText, 20);
        long task = tasks.createTask(asVerified(owner), creation).id();
        long report = reports.submit(asCaller(admin, UserRole.ADMIN, false),
                new CreateReport(ReportTarget.TASK, task, "违规任务", "请核对")).id();

        long ticket = jdbc.queryForObject(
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
        assertThat(jdbc.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, task))
                .isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM payment_orders WHERE biz_type='TASK_ESCROW' AND biz_id=?",
                String.class, task)).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForMap("SELECT balance, frozen_balance FROM point_accounts WHERE user_id=?", owner))
                .containsEntry("balance", 100).containsEntry("frozen_balance", 0);
        assertThat(jdbc.queryForObject("SELECT decision_note FROM moderation_decisions WHERE id=?",
                String.class, decision.getId())).isEqualTo(reason);
    }

    @Test
    void myReportsSummarizeAllTargetTypesFromStoredSnapshots() {
        jdbc.update("INSERT INTO posts(author_id,title,content) VALUES (?,'帖子标题','帖子正文')", owner);
        long post = jdbc.queryForObject("SELECT id FROM posts WHERE author_id=?", Long.class, owner);
        String longReply = "回".repeat(85);
        jdbc.update("INSERT INTO replies(post_id,author_id,content) VALUES (?,?,?)", post, owner, longReply);
        long reply = jdbc.queryForObject("SELECT id FROM replies WHERE post_id=?", Long.class, post);
        jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','任务正文','仙林','地点',NOW()+INTERVAL 1 DAY,NOW()+INTERVAL 2 DAY,'FREE',
                    '送达',?,'任务标题','OPEN')
                """, owner);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", Long.class, owner);
        long conversation = conversationBetweenOwnerAndReporter();
        jdbc.update("INSERT INTO messages(conversation_id,sender_id,content) VALUES (?,?,?)",
                conversation, owner, "第一行\n第二行");
        long message = jdbc.queryForObject("SELECT id FROM messages WHERE conversation_id=?", Long.class, conversation);

        for (var report : List.of(
                new CreateReport(ReportTarget.POST, post, "举报", "请核对"),
                new CreateReport(ReportTarget.REPLY, reply, "举报", "请核对"),
                new CreateReport(ReportTarget.TASK, task, "举报", "请核对"),
                new CreateReport(ReportTarget.MESSAGE, message, "举报", "请核对"),
                new CreateReport(ReportTarget.USER, owner, "举报", "请核对"))) {
            assertThatExceptionOfType(BusinessException.class).isThrownBy(() -> reports.submit(owner, report))
                    .withMessageContaining("不能举报本人")
                    .extracting(BusinessException::getErrorCode).isEqualTo(ErrorCode.ACCESS_DENIED);
            reports.submit(reporter, report);
        }
        assertThat(reports.mine(owner, null, 1, 20).items()).isEmpty();

        jdbc.update("UPDATE posts SET title='新帖子标题' WHERE id=?", post);
        jdbc.update("UPDATE messages SET content='消息已修改' WHERE id=?", message);
        jdbc.update("UPDATE user_profiles SET nickname='新昵称' WHERE user_id=?", owner);

        assertThat(reports.mine(reporter, null, 1, 20).items())
                .extracting(MyReport::targetType, MyReport::targetId, MyReport::targetSummary)
                .containsExactlyInAnyOrder(
                        tuple(ReportTarget.POST, post, "帖子标题"),
                        tuple(ReportTarget.REPLY, reply, "回".repeat(79) + "…"),
                        tuple(ReportTarget.TASK, task, "任务标题"),
                        tuple(ReportTarget.MESSAGE, message, "第一行 第二行"),
                        tuple(ReportTarget.USER, owner, "Owner"));
    }

    private long conversationBetweenOwnerAndReporter() {
        jdbc.update("INSERT INTO conversations(user_a_id,user_b_id) VALUES(?,?)", owner, reporter);
        long conversation = jdbc.queryForObject(
                "SELECT id FROM conversations WHERE user_a_id=? AND user_b_id=?", Long.class, owner, reporter);
        jdbc.update("INSERT INTO conversation_participants(conversation_id,user_id) VALUES(?,?),(?,?)",
                conversation, owner, conversation, reporter);
        return conversation;
    }
}
