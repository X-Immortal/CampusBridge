package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.governance.enums.Severity;
import com.campusbridge.governance.service.ReportDecisionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ReportDecisionMySqlTest extends GovernanceMySqlSupport {
    @Autowired private ReportDecisionService reports;
    @Autowired private FileService files;
    @Autowired private ObjectMapper json;

    @Test
    void concurrentMergedDecisionsApplyOnePenaltyAndKeepOriginalImage() throws Exception {
        long image = tx.execute(s -> files.save(owner, FilePurpose.AVATAR,
                png("file", "avatar.png")).getId());
        jdbc.update("""
                UPDATE user_profiles SET avatar_file_id=?, campus='仙林', college='软件学院',
                    interest_tags=JSON_ARRAY('围棋'), skill_tags=JSON_ARRAY('数学') WHERE user_id=?
                """, image, owner);
        var input = new CreateReport(ReportTarget.USER, owner, "违规资料", "核对头像");
        long secondReporter = insertUserWithProfile("Reader");
        long first = reports.submit(reporter, input).id();
        long second = reports.submit(secondReporter, input).id();
        jdbc.update("UPDATE user_profiles SET avatar_file_id=NULL,nickname='Renamed',college=NULL WHERE user_id=?",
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
        assertSingleWinner(() -> reports.punish(first, admin, request), () -> reports.punish(second, admin, request),
                ErrorCode.RESOURCE_CONFLICT);
        long decision = reports.get(first).getModerationDecisionId();
        assertThat(reports.get(second).getModerationDecisionId()).isEqualTo(decision);
        assertThat(reports.mine(reporter, ReportState.PUNISHED, 1, 20).items()).singleElement()
                .satisfies(row -> assertThat(row.targetSummary()).isEqualTo("Owner"));
        assertThat(reports.visibleDecision(first, reporter).id()).isEqualTo(decision);
        assertThat(reports.decision(decision).getAccountDisabled()).isFalse();
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertRejected(ErrorCode.REPORT_NOT_FOUND, () -> reports.visibleDecision(first, secondReporter));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var recipients = jdbc.queryForList("SELECT receiver_id FROM notifications WHERE type='REPORT_RESOLVED'"
                    + " AND related_type='REPORT' AND related_id IN (?,?)", Long.class, first, second);
            assertThat(recipients).containsExactlyInAnyOrder(reporter, secondReporter, owner);
        });
        String url = "/admin/reports/" + first + "/images/";
        mvc.perform(get(url + image).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk()).andExpect(content().bytes(png("file", "avatar.png").getBytes()));
        mvc.perform(get(url + image).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get(url + (image + 1)).header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isNotFound());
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
        jdbc.update("UPDATE user_profiles SET nickname='Changed' WHERE user_id=?", owner);
        long second = reports.submit(insertUserWithProfile("Another"), body).id();
        for (String action : List.of("/dismiss", "/punish")) {
            String payload = action.equals("/dismiss") ? decisionBody(first, Map.of())
                    : decisionBody(first, Map.of("severity", "SEVERE", "disableAccount", true, "decisionNote", "违规"));
            mvc.perform(post(base + action).header("Authorization", token)
                            .contentType("application/json").content(payload))
                    .andExpect(status().isConflict());
        }
        assertThat(reports.get(first).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(reports.get(second).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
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
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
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
        long stranger = insertUserWithProfile("Stranger");
        mvc.perform(get(decisionPath).header("Authorization", bearer(stranger, UserRole.USER)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/admin/moderation-decisions/" + result.getId())
                        .header("Authorization", bearer(admin, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.handlerId").value(admin));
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
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.DISMISSED);
        assertRejected(ErrorCode.REPORT_NOT_FOUND, () -> reports.visibleDecision(id, owner));
    }

    @Test
    void severePenaltyDisablesTheAccount() {
        var body = new CreateReport(ReportTarget.USER, owner, "严重违规", "核对账号资料");
        long id = reports.submit(reporter, body).id();
        var result = reports.punish(id, admin, new PunishReportRequest(
                reports.detail(id).scope(), Severity.SEVERE, "核实账号违规", true, 3));
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT DATEDIFF(disabled_until, NOW()) FROM users WHERE id = ?
                """, Integer.class, owner)).isEqualTo(3);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = 'ACCOUNT_DISABLED'
                """, Integer.class, owner)).isOne());
    }

    @Test
    void severeReportAppliesFullPenaltyAndPersistsRequestedBanDuration() throws Exception {
        long id = reports.submit(reporter, new CreateReport(ReportTarget.USER, owner, "严重违规", "请核对")).id();
        String reason = "核实有严重违规";
        LocalDateTime before = jdbc.queryForObject("SELECT NOW()", LocalDateTime.class);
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
        assertThat(jdbc.queryForObject("SELECT disabled_reason FROM users WHERE id=?", String.class, owner))
                .isEqualTo(reason);
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isZero();
        LocalDateTime after = jdbc.queryForObject("SELECT NOW()", LocalDateTime.class);
        assertThat(jdbc.queryForObject("SELECT disabled_until FROM users WHERE id=?", LocalDateTime.class, owner))
                .isBetween(before.plusDays(7), after.plusDays(7));
    }

    @Test
    void failedPenaltyRollsBackTheAccountDecisionAndReport() {
        var body = new CreateReport(ReportTarget.USER, owner, "违规", "请核实资料");
        long id = reports.submit(reporter, body).id();
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", owner);
        var request = new PunishReportRequest(
                reports.detail(id).scope(), Severity.SEVERE, "核实账号违规", true, null);
        assertRejected(ErrorCode.ACCESS_DENIED, () -> reports.punish(id, admin, request));
        assertThat(reports.get(id).getStatus()).isEqualTo(ReportState.PENDING);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM moderation_decisions WHERE target_type='USER'"
                + " AND target_id=?", Integer.class, owner)).isZero();
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id=?", Integer.class, owner)).isOne();
    }
}
