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
import static com.campusbridge.support.TestIds.newId;

@AutoConfigureMockMvc
@Transactional
abstract class TaskBrowseMySqlSupport extends MySqlTestSupport {
    @Autowired MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    final String prefix = UUID.randomUUID().toString();
    UUID owner;
    UUID provider;

    @BeforeEach
    void createParticipants() {
        owner = insertUser();
        provider = insertUser();
    }

    void createWorkspace() {
        task("open", "OPEN", 24);
        task("expired", "OPEN", 0);
        task("active", "IN_PROGRESS", 24);
        jdbc.update("INSERT INTO task_drafts(id,requester_id,title) VALUES(?,?,?)",
                newId(), owner, prefix + "draft");
    }

    UUID task(String label, String state, int hours) {
        String title = prefix + label;
        boolean cancelled = state.equals("CANCELLED");
        boolean accepted = state.equals("IN_PROGRESS") || state.equals("COMPLETED") || cancelled;
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,title,status,category,matching_mode,reward_type,deadline,
                        route_hint,description,campus,location,completion_standard,
                        delivery_deadline,provider_id,accepted_at,cancelled_at,cancellation_reason)
                VALUES(?,?,?,?,'TUTORING','APPLICATION','OFFLINE',TIMESTAMPADD(HOUR,?,NOW()),
                        'private','Description','仙林','Location','Standard',NOW()+INTERVAL 3 DAY,?,
                        IF(?,NOW(),NULL),IF(?,NOW(),NULL),IF(?,'MUTUAL_RELEASE',NULL))
                """,
                newId(), owner, title, state, hours, accepted ? provider : null, accepted, cancelled, cancelled);
        return jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", UUID.class, owner, title);
    }

    String bearer(UUID userId) {
        var role = jdbc.queryForObject("SELECT role FROM users WHERE id=?", String.class, userId);
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.valueOf(role), true, SESSION);
    }
}
