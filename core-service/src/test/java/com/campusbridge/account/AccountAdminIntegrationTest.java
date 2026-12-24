package com.campusbridge.account;

import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.account.task.AccountDisableExpiryTask;
import com.campusbridge.common.error.ErrorCode;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class AccountAdminIntegrationTest extends AccountIntegrationSupport {
    @Autowired private AccountAdminService accounts;
    @Autowired private AccountDisableExpiryTask expiry;

    @Test
    void adminAccountFiltersAndTimedDisableRestoreStateWithoutRestoringRevokedSessions() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String adminEmail = UUID.randomUUID() + "@example.test";
        long admin = register(adminEmail);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", admin);
        String adminSession = authorization(adminEmail);
        var ownerSession = auth.login(email, "passwordTest1");
        var otherDevice = auth.login(email, "passwordTest1");
        String actor = "Bearer " + ownerSession.view().accessToken();
        String endpoint = "/admin/users/" + owner;
        mvc.perform(get("/admin/users").header("Authorization", actor)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"days\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/users/" + admin + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"days\":2,\"reason\":\"  测试封禁　\"}"))
                .andExpect(status().isOk());
        assertThat(sessions.active(owner, ownerSession.credential().sid())).isFalse();
        assertThat(sessions.active(owner, otherDevice.credential().sid())).isFalse();
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> auth.login(email, "passwordTest1"));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(notices(owner, "ACCOUNT_DISABLED")).isOne());
        mvc.perform(get("/admin/users").param("keyword", " " + email + " ").param("enabled", "false")
                        .param("verified", "false").header("Authorization", adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].email").value(email))
                .andExpect(jsonPath("$.data.items[0].creditScore").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].disabledUntil").exists())
                .andExpect(jsonPath("$.data.items[0].disabledReason").value("测试封禁"));

        mvc.perform(get("/users/search")).andExpect(status().isUnauthorized());
        jdbc.update("UPDATE user_profiles SET nickname = '定时封禁测试同学' WHERE user_id = ?", owner);
        mvc.perform(get("/users/search").param("keyword", "　定时封禁测试 ").header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        expire(owner);
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
        assertEnabledAndSanctionCleared(owner);
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> auth.refresh(ownerSession.credential().cookie()));
        mvc.perform(get("/users/search").param("keyword", "　定时封禁测试 ").header("Authorization", adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(owner))
                .andExpect(jsonPath("$.data.items[0].email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].studentNumber").doesNotHaveJsonPath());

        var existing = sessions.open(owner);
        expire(owner);
        assertThat(auth.refresh(existing.cookie())).isNotNull();
        assertEnabledAndSanctionCleared(owner);
        expire(owner);
        mvc.perform(get("/admin/users").param("keyword", " " + email + " ").param("enabled", "false")
                        .header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].disabledReason").value("到期测试"));
        expiry.restoreExpiredAccounts();
        assertEnabledAndSanctionCleared(owner);
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" 　\"}"))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT disabled_reason FROM users WHERE id = ?", String.class, owner))
                .isNull();
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id = ?", Integer.class, owner)).isZero();
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post(endpoint + "/enable").header("Authorization", adminSession)).andExpect(status().isOk());
        }
        assertEnabledAndSanctionCleared(owner);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(notices(owner, "ACCOUNT_ENABLED")).isOne());
    }

    @Test
    @Transactional
    void sanctionsOnlyExtendTheCurrentBanUntilExplicitlyLifted() {
        long id = register(UUID.randomUUID() + "@example.test");
        String state = "SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?";
        accounts.disable(id, 7, "首次封禁");
        var initial = jdbc.queryForMap(state, id);
        accounts.disable(id, 1, "较短处分");
        assertThat(jdbc.queryForMap(state, id)).isEqualTo(initial);
        accounts.disable(id, 14, "延长封禁");
        assertThat(jdbc.queryForObject("""
                SELECT disabled_until > NOW() + INTERVAL 13 DAY AND disabled_reason = '延长封禁'
                FROM users WHERE id = ?
                """, Boolean.class, id)).isTrue();
        accounts.disable(id, null, "永久封禁");
        accounts.disable(id, 30, "限时封禁");
        assertThat(jdbc.queryForMap(state, id)).containsEntry("disabled_until", null)
                .containsEntry("disabled_reason", "永久封禁");
        accounts.enable(id);
        assertEnabledAndSanctionCleared(id);
    }

    @Test
    @Transactional
    void expiryScanRestoresOnlyExpiredTimedBans() {
        long expired = register(UUID.randomUUID() + "@example.test");
        long active = register(UUID.randomUUID() + "@example.test");
        long permanent = register(UUID.randomUUID() + "@example.test");

        accounts.disable(expired, 1, "到期限时封禁");
        accounts.disable(active, 3, "未到期限时封禁");
        accounts.disable(permanent, null, "永久封禁");
        expire(expired);
        assertThat(jdbc.queryForObject("""
                SELECT enabled = 0 AND disabled_until <= NOW() AND disabled_reason IS NOT NULL
                FROM users WHERE id = ?
                """, Boolean.class, expired)).isTrue();
        var activeBan = jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?",
                active);
        var permanentBan = jdbc.queryForMap(
                "SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?", permanent);

        expiry.restoreExpiredAccounts();
        expiry.restoreExpiredAccounts();

        assertEnabledAndSanctionCleared(expired);
        assertThat(jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?", active))
                .isEqualTo(activeBan);
        assertThat(jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?",
                permanent)).isEqualTo(permanentBan);
    }
}
