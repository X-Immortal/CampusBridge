package com.campusbridge.discovery;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.support.MySqlTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestCaller.SESSION;

@AutoConfigureMockMvc
@Transactional
abstract class TaskBrowseMySqlSupport extends MySqlTestSupport {
    @Autowired MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    final String prefix = UUID.randomUUID().toString();
    long owner;
    long provider;

    @BeforeEach
    void createParticipants() {
        owner = insertUser();
        provider = insertUser();
    }

    void createWorkspace() {
        task("open", "OPEN", 24);
        task("expired", "OPEN", 0);
        task("active", "IN_PROGRESS", 24);
        jdbc.update("INSERT INTO task_drafts(requester_id,title) VALUES(?,?)", owner, prefix + "draft");
    }

    long task(String label, String state, int hours) {
        String title = prefix + label;
        boolean cancelled = state.equals("CANCELLED");
        boolean accepted = state.equals("IN_PROGRESS") || state.equals("COMPLETED") || cancelled;
        jdbc.update("INSERT INTO tasks(requester_id,title,status,category,matching_mode,reward_type,"
                + "deadline,route_hint,description,campus,location,completion_standard,"
                + "delivery_deadline,provider_id,accepted_at,cancelled_at,cancellation_reason)"
                + " VALUES(?,?,?,'TUTORING','APPLICATION','OFFLINE',TIMESTAMPADD(HOUR,?,NOW()),"
                + "'private','Description','仙林','Location','Standard',NOW()+INTERVAL 3 DAY,"
                + "?,IF(?,NOW(),NULL),IF(?,NOW(),NULL),IF(?,'MUTUAL_RELEASE',NULL))",
                owner, title, state, hours, accepted ? provider : null, accepted, cancelled, cancelled);
        return jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", Long.class, owner, title);
    }

    String bearer(long userId) {
        var role = jdbc.queryForObject("SELECT role FROM users WHERE id=?", String.class, userId);
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.valueOf(role), true, SESSION);
    }
}
