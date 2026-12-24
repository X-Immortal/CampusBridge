package com.campusbridge.payment;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.support.MySqlTestSupport;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestCaller.SESSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class PointAccountMySqlTest extends MySqlTestSupport {
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;

    @Test
    void pointAccountUsesTheBeijingDateForCheckInStatus() throws Exception {
        long owner = insertUser();
        var today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        jdbc.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,0)", owner);
        jdbc.update("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(?,?,5)",
                owner, today.minusDays(1));
        mvc.perform(get("/points").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.checkedInToday").value(false));
        mvc.perform(post("/points/check-ins").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.checkedInToday").value(true))
                .andExpect(jsonPath("$.data.balance").value(5));
        mvc.perform(get("/points").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.checkedInToday").value(true));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM point_check_ins WHERE user_id=? AND check_in_date=?",
                Long.class, owner, today)).isOne();
    }

    @Test
    void pointTransactionsArePaginatedForTheCurrentUserAndIncludeRemarks() throws Exception {
        long owner = insertUser();
        String insert = "INSERT INTO point_transactions(user_id,type,balance_delta,balance_after,frozen_after,remark)"
                + " VALUES (?,'DAILY_CHECK_IN',5,5,0,?)";
        jdbc.update(insert, owner, "第一笔");
        jdbc.update(insert, owner, "第二笔");
        jdbc.update(insert, insertUser(), "他人积分");
        mvc.perform(get("/points/transactions").param("page", "2").param("size", "1")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(2)).andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.items[0].remark").value("第一笔"));
    }

    private String bearer(long userId) {
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.USER, true, SESSION);
    }
}
