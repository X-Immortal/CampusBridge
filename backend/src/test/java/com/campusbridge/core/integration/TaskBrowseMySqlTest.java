package com.campusbridge.core.integration;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskBrowseMySqlTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtTokenIssuer tokens;
    private final String prefix = UUID.randomUUID().toString();
    private long owner;
    private long provider;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void createTasks() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        owner = user("owner");
        provider = user("provider");
        task(owner, "open", "OPEN", 24);
        task(owner, "expired", "OPEN", 0);
        long active = task(owner, "active", "IN_PROGRESS", 24);
        jdbc.update("INSERT INTO task_fulfillments(task_id, requester_id, provider_id) VALUES(?,?,?)",
                active, owner, provider);
        jdbc.update("UPDATE tasks SET current_fulfillment_id=(SELECT id FROM task_fulfillments WHERE task_id=?)"
                + " WHERE id=?", active, active);
        task(owner, "draft", "DRAFT", 24);
    }

    @Test
    void plazaAndFeedExcludeExpiredAndNonRecruitingTasksEvenWithExplicitFilters() throws Exception {
        mvc.perform(get("/api/v1/tasks").param("keyword", prefix).param("excludeExpired", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.tasks[0].category").value("TUTORING"))
                .andExpect(jsonPath("$.data.tasks[0].matchingMode").value("APPLICATION"))
                .andExpect(jsonPath("$.data.tasks[0].routeHint").doesNotExist());
        mvc.perform(get("/api/v1/tasks").param("keyword", prefix).param("status", "IN_PROGRESS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/api/v1/content").param("keyword", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].rewardType").value("OFFLINE"));
    }

    @Test
    void workspaceUsesTheSignedInAccountForOwnedAndAcceptedTasks() throws Exception {
        mvc.perform(get("/api/v1/tasks").param("mine", "true").param("keyword", prefix)
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4));
        mvc.perform(get("/api/v1/tasks").param("mine", "true").param("keyword", prefix)
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.tasks[0].status").value("IN_PROGRESS"));
        mvc.perform(get("/api/v1/tasks").param("mine", "true").param("keyword", prefix)
                        .param("workspaceUserId", Long.toString(owner)).header("Authorization", bearer(user("other"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    private long user(String label) {
        String email = label + prefix + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,?)", email, "unused");
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    private long task(long author, String label, String state, int hours) {
        String title = prefix + label;
        jdbc.update("INSERT INTO tasks(requester_id,title,status,category,matching_mode,reward_type,"
                + "deadline,route_hint)"
                + " VALUES(?,?,?,'TUTORING','APPLICATION','OFFLINE',TIMESTAMPADD(HOUR,?,NOW()),'private')",
                author, title, state, hours);
        return jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", Long.class, author, title);
    }

    private String bearer(long userId) {
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.USER);
    }
}
