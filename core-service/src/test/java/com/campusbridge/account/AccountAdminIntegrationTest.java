package com.campusbridge.account;

import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.account.task.AccountDisableExpiryTask;
import com.campusbridge.common.error.ErrorCode;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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

class AccountAdminIntegrationTest extends AccountIntegrationSupport {
    @Autowired private AccountAdminService accounts;
    @Autowired private AccountDisableExpiryTask expiry;

    @Test
    void loginAfterBanExpiryRestoresSearchVisibilityAndKeepsOldSessionsRevoked() throws Exception {
        String email = newEmail();
        UUID owner = register(email);
        String adminEmail = newEmail();
        UUID admin = registerAdmin(adminEmail);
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
                .andExpect(jsonPath("$.data.items[0].userId").value(owner.toString()))
                .andExpect(jsonPath("$.data.items[0].email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].studentNumber").doesNotHaveJsonPath());
    }

    @Test
    void repeatedManualEnableSendsOneNoticeForAPermanentBan() throws Exception {
        String adminSession = adminAuthorization();
        UUID owner = register(newEmail());
        String endpoint = "/admin/users/" + owner;
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" 　\"}"))
                .andExpect(status().isOk());
        assertThat(accountState(owner)).isEqualTo(new AccountState(false, null, null));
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
        UUID id = register(newEmail());
        accounts.disable(id, 7, "首次封禁");
        var initial = accountState(id);
        accounts.disable(id, 1, "较短处分");
        assertThat(accountState(id)).isEqualTo(initial);
        accounts.disable(id, 14, "延长封禁");
        assertThat(jdbc.queryForObject("""
                SELECT disabled_until > NOW() + INTERVAL 13 DAY AND disabled_reason = '延长封禁'
                FROM users WHERE id = ?
                """, Boolean.class, id)).isTrue();
        accounts.disable(id, null, "永久封禁");
        accounts.disable(id, 30, "限时封禁");
        assertThat(accountState(id)).isEqualTo(new AccountState(false, null, "永久封禁"));
        accounts.enable(id);
        assertEnabledAndSanctionCleared(id);
    }

    @Test
    @Transactional
    void expiryScanRestoresOnlyExpiredTimedBans() throws Exception {
        String adminSession = adminAuthorization();
        String email = newEmail();
        UUID expired = register(email);
        UUID active = register(newEmail());
        UUID permanent = register(newEmail());

        accounts.disable(expired, 1, "到期限时封禁");
        accounts.disable(active, 3, "未到期限时封禁");
        accounts.disable(permanent, null, "永久封禁");
        expire(expired);
        assertThat(jdbc.queryForObject("""
                SELECT enabled = 0 AND disabled_until <= NOW() AND disabled_reason IS NOT NULL
                FROM users WHERE id = ?
                """, Boolean.class, expired)).isTrue();
        var activeBan = accountState(active);
        var permanentBan = accountState(permanent);

        var disabled = get("/admin/users").param("keyword", " " + email + " ").param("enabled", "false")
                .header("Authorization", adminSession);
        mvc.perform(disabled).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].disabledReason").value("到期测试"));

        expiry.restoreExpiredAccounts();
        expiry.restoreExpiredAccounts();

        mvc.perform(disabled).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        assertEnabledAndSanctionCleared(expired);
        assertThat(accountState(active)).isEqualTo(activeBan);
        assertThat(accountState(permanent)).isEqualTo(permanentBan);
    }

    private String adminAuthorization() {
        String email = newEmail();
        registerAdmin(email);
        return authorization(email);
    }
}
