package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.support.MySqlTestSupport;
import com.campusbridge.support.TestCaller;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfigureMockMvc
abstract class GovernanceMySqlSupport extends MySqlTestSupport implements TestCaller {
    @MockitoBean private RefreshSessions refreshSessions;
    @Autowired MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    long owner;
    long reporter;
    long admin;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void users() {
        owner = insertUserWithProfile("Owner");
        reporter = insertUserWithProfile("Reporter");
        admin = insertUserWithProfile("Admin", UserRole.ADMIN);
    }

    String bearer(long id, UserRole role) {
        return "Bearer " + tokens.issueAccessToken(id, role, true, SESSION);
    }
}
