package com.campusbridge.account;

import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.common.error.ErrorCode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class VerificationIntegrationTest extends AccountIntegrationSupport {
    @Autowired private VerificationService verification;

    @Test
    void cancellationOnlyRemovesThePendingVerificationSeenByItsOwner() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long student = register(email);
        String session = authorization(email);
        var request = new CreateVerificationRequest("测试同学", "12345678", "演示学校", null);
        long first = verification.submitImage(student, request, png("file", "card.png")).id();
        String route = "/verifications/current";
        mvc.perform(delete(route).param("verificationId", Long.toString(first)).header("Authorization", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelled").value(true))
                .andExpect(jsonPath("$.data.id").value(first));
        assertThat(verification.getMyLatest(student)).isNull();

        long replacement = verification.submitImage(student, request, png("file", "card.png")).id();
        mvc.perform(delete(route).param("verificationId", Long.toString(first)).header("Authorization", session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERIFICATION_CANCELLATION_NOT_ALLOWED"));

        String other = UUID.randomUUID() + "@example.test";
        register(other);
        mvc.perform(delete(route).param("verificationId", Long.toString(replacement))
                        .header("Authorization", authorization(other)))
                .andExpect(status().isConflict());
        mvc.perform(get("/verifications").header("Authorization", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(replacement))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void concurrentApprovalOfTheSameStudentNumberAwardsOnlyOneAccount() throws Exception {
        String number = String.valueOf(System.currentTimeMillis());
        long first = register(UUID.randomUUID() + "@example.test");
        long second = register(UUID.randomUUID() + "@example.test");
        long admin = register(UUID.randomUUID() + "@example.test");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", admin);
        var req = new CreateVerificationRequest("测试同学", number, "演示学校", null);
        var image = png("file", "card.png");
        long firstRow = verification.submitImage(first, req, image).id();
        long secondRow = verification.submitImage(second, req, image).id();
        assertThat(jdbc.queryForObject("SELECT student_number_cipher FROM campus_verifications WHERE id=?",
                String.class, firstRow)).doesNotContain(number);
        assertSingleWinner(() -> verification.review(admin, firstRow, true, null),
                () -> verification.review(admin, secondRow, true, null), ErrorCode.STUDENT_NUMBER_ALREADY_VERIFIED);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM campus_verifications WHERE id IN (?,?) "
                + "AND status='VERIFIED'", Integer.class, firstRow, secondRow)).isOne();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM point_transactions WHERE user_id IN (?,?) "
                + "AND type='INITIAL_VERIFICATION'", Integer.class, first, second)).isOne();
        assertThat(verification.getMyLatest(first).studentNumber()).isEqualTo(number);
    }

    @Test
    void verificationHistoryFiltersByStateSchoolDepartmentAndNickname() throws Exception {
        String adminEmail = UUID.randomUUID() + "@example.test";
        long admin = register(adminEmail);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", admin);
        String adminSession = authorization(adminEmail);
        long student = register(UUID.randomUUID() + "@example.test");
        String keyword = "审核" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("UPDATE user_profiles SET nickname = ? WHERE user_id = ?", keyword, student);
        String studentNumber = Long.toString(System.currentTimeMillis());
        long review = verification.submitImage(student, new CreateVerificationRequest(
                "测试同学", studentNumber, keyword + "大学", keyword + "学院"), png("file", "card.png")).id();
        verification.review(admin, review, false, "证明材料不清晰");
        String route = "/admin/verifications";
        for (String match : List.of(keyword, keyword + "大学", keyword + "学院")) {
            mvc.perform(get(route).param("keyword", " " + match + "　").param("status", "REJECTED")
                            .header("Authorization", adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.total").value(1))
                    .andExpect(jsonPath("$.data.items[0].id").value(review))
                    .andExpect(jsonPath("$.data.items[0].reviewerId").value(admin))
                    .andExpect(jsonPath("$.data.items[0].reviewedAt").exists())
                    .andExpect(jsonPath("$.data.items[0].rejectReason").value("证明材料不清晰"));
        }
        mvc.perform(get(route).param("keyword", keyword).param("status", "PENDING")
                        .header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }
}
