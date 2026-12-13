package com.campusbridge.integration;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.campusbridge.discovery.service.RecommendationService;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.file.service.FileService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.UUID;
import org.springframework.mock.web.MockMultipartFile;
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
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskBrowseMySqlTest extends AuthenticatedSessionFixture {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtTokenIssuer tokens;
    @Autowired private FileService files;
    @Autowired private RecommendationService recommendations;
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
        jdbc.update("INSERT INTO task_drafts(requester_id,title) VALUES(?,?)", owner, prefix + "draft");
    }

    @Test
    void contentTitlesOnlyIncludeReadableReferencesForEachViewer() throws Exception {
        String path = "/content/titles";
        long cancelled = task(owner, "cancelled", "CANCELLED", 5);
        long pending = task(owner, "pending", "PENDING_REVIEW", 5);
        jdbc.update("INSERT INTO task_applications(task_id,applicant_id,message) VALUES (?,?,'申请')",
                cancelled, provider);
        for (String state : new String[]{"CLOSED", "HIDDEN", "DELETED"}) {
            jdbc.update("INSERT INTO posts(author_id,title,content,status) VALUES (?,?,?,?)",
                    owner, prefix + state, "正文", state);
        }
        String[] postIds = jdbc.queryForList("SELECT id FROM posts WHERE author_id=?", Long.class, owner)
                .stream().map(String::valueOf).toArray(String[]::new);
        String[] taskIds = {String.valueOf(cancelled), String.valueOf(pending)};
        mvc.perform(get(path).param("taskIds", taskIds)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(path).param("postIds", "0").header("Authorization", bearer(owner)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("taskIds", taskIds).param("postIds", postIds)
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[?(@.type=='TASK')].title").value(contains(prefix + "cancelled")))
                .andExpect(jsonPath("$.data[?(@.type=='POST')].title").value(contains(prefix + "CLOSED")));
        mvc.perform(get(path).param("taskIds", taskIds).header("Authorization", bearer(user("visitor"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(path).param("postIds", postIds).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title").value(containsInAnyOrder(
                        prefix + "CLOSED", prefix + "HIDDEN")));
    }

    @Test
    void applicationPagesFilterBeforePagingAndOnlyExposeTheApplicantsRecords() throws Exception {
        String path = "/task-applications/mine/page";
        long first = task(owner, "first", "OPEN", 24);
        long second = task(owner, "second", "OPEN", 24);
        jdbc.update("INSERT INTO task_applications(task_id,applicant_id,message) VALUES "
                + "(?,?,'周五协助'),(?,?,'周六协助'),(?,?,'其他人协助')", first, provider, second, provider,
                first, user("other"));
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).param("size", "1").param("page", "2").param("keyword", "协助")
                        .param("status", "PENDING").header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].task.id").value(first))
                .andExpect(jsonPath("$.data.items[0].task.routeHint").doesNotHaveJsonPath());
        mvc.perform(get(path).param("sortBy", "OLDEST").param("keyword", prefix)
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].task.id").value(first));
        mvc.perform(get(path).param("taskId", String.valueOf(second)).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].application.message").value("周六协助"));
        mvc.perform(get(path).param("status", "REJECTED").header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get(path).param("status", "OPEN").header("Authorization", bearer(provider)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("taskId", "0").header("Authorization", bearer(provider)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void draftPagesSearchTitleAndDescriptionWithinTheOwnerAndSortByEditTime() throws Exception {
        String path = "/task-drafts/page";
        jdbc.update("INSERT INTO task_drafts(requester_id,description) VALUES (?,?),(?,?)",
                owner, prefix, provider, prefix);
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).param("keyword", prefix).param("size", "1").param("sortBy", "OLDEST")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].title").value(prefix + "draft"));
        mvc.perform(get(path).param("keyword", prefix).param("size", "1").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].description").value(prefix));
        mvc.perform(get(path).param("size", "101").header("Authorization", bearer(owner)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("sortBy", "INVALID").header("Authorization", bearer(owner)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fulfillmentHistoryUsesTheCounterpartyOfEachRecord() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?, '发布同学'), (?, '接单同学')",
                owner, provider);
        mvc.perform(get("/users/me/fulfillments").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].myRole").value("PROVIDER"))
                .andExpect(jsonPath("$.data.items[0].peerName").value("发布同学"));
        mvc.perform(get("/users/me/fulfillments").header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].myRole").value("REQUESTER"))
                .andExpect(jsonPath("$.data.items[0].peerName").value("接单同学"));
    }

    @Test
    void taskOverviewUsesCallerAndRejectsInvalidSectionsAndPages() throws Exception {
        String overview = "/users/me/tasks/overview";
        String pending = "/users/me/tasks/pending-count";
        mvc.perform(get(overview)).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me/frozen-tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me/credit-history")).andExpect(status().isUnauthorized());
        mvc.perform(get(pending)).andExpect(status().isUnauthorized());
        mvc.perform(get(overview).param("section", "unknown").header("Authorization", bearer(provider)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(overview).param("size", "101").header("Authorization", bearer(provider)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(pending).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(1));
        mvc.perform(get(overview).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].nextAction").value("SUBMIT"))
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
        mvc.perform(get(overview).param("section", "RECENT").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
    }

    @Test
    void discoveryComposesThePublicProfileAndPublishedTasks() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname,interest_tags) VALUES(?, '路人', JSON_ARRAY('看书'))",
                owner);
        jdbc.update("INSERT INTO user_credits(user_id) VALUES(?)", owner);
        mvc.perform(get("/users/{id}/profile", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("路人"))
                .andExpect(jsonPath("$.data.interestTags[0]").value("看书"))
                .andExpect(jsonPath("$.data.creditScore").value(70))
                .andExpect(jsonPath("$.data.reviewSummary").isMap())
                .andExpect(jsonPath("$.data.email").doesNotExist());
        mvc.perform(get("/users/{id}/tasks", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
    }

    @Test
    void candidateListIncludesReputationAndCancelledApplicationOmitsTheRouteHint() throws Exception {
        long taskId = task(owner, "application", "OPEN", 12);
        jdbc.update("INSERT INTO user_credits(user_id) VALUES (?)", provider);
        jdbc.update("INSERT INTO task_applications(task_id,applicant_id,message) VALUES (?,?,'可以协助')",
                taskId, provider);
        mvc.perform(get("/tasks/{id}/applications", taskId).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].applicantId").value(provider))
                .andExpect(jsonPath("$.data[0].reviewSummary").isMap());
        mvc.perform(get("/tasks/{id}/applications", taskId).header("Authorization", bearer(provider)))
                .andExpect(status().isForbidden());
        jdbc.update("UPDATE tasks SET status='CANCELLED' WHERE id=?", taskId);
        jdbc.update("UPDATE task_applications SET status='CANCELLED',handled_at=NOW() WHERE task_id=?", taskId);
        byte[] body = mvc.perform(get("/task-applications/mine").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].application.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data[0].task.status").value("CANCELLED"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(json.readTree(body).at("/data/0/task").has("routeHint")).isFalse();
    }

    @Test
    void taskPreferencesUseDirectFulfillmentWithoutAnApplication() {
        jdbc.update("UPDATE tasks SET matching_mode='DIRECT_ACCEPT' WHERE requester_id=? AND status='IN_PROGRESS'",
                owner);
        var preferences = recommendations.getUserPreferences(provider);
        assertThat(preferences.preferredTaskCategories()).containsExactly(TaskCategory.TUTORING);
        assertThat(preferences.preferredRewardTypes()).containsExactly(RewardType.OFFLINE);
    }

    @Test
    void reviewsDistinguishMissingResourcesFromForbiddenFulfillments() throws Exception {
        long taskId = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND status='IN_PROGRESS'",
                Long.class, owner);
        mvc.perform(get("/tasks/{id}/reviews", taskId).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/tasks/{id}/reviews", taskId).header("Authorization", bearer(user("unrelated"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/tasks/{id}/reviews", Long.MAX_VALUE).header("Authorization", bearer(owner)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
        mvc.perform(get("/users/{id}/reviews", Long.MAX_VALUE))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(get("/users/{id}/review-summary", Long.MAX_VALUE))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(get("/users/{id}/reviews", owner).param("page", "0"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("page"));
    }

    @Test
    void pointAccountUsesTheBeijingDateForCheckInStatus() throws Exception {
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
        String insert = "INSERT INTO point_transactions(user_id,type,balance_delta,balance_after,frozen_after,remark)"
                + " VALUES (?,'DAILY_CHECK_IN',5,5,0,?)";
        jdbc.update(insert, owner, "第一笔");
        jdbc.update(insert, owner, "第二笔");
        jdbc.update(insert, provider, "他人积分");
        mvc.perform(get("/points/transactions").param("page", "2").param("size", "1")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(2)).andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.items[0].remark").value("第一笔"));
    }

    @Test
    void plazaAndFeedListOnlyRecruitingTasks() throws Exception {
        mvc.perform(get("/tasks").param("keyword", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].category").value("TUTORING"))
                .andExpect(jsonPath("$.data.items[0].matchingMode").value("APPLICATION"))
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
        mvc.perform(get("/content").param("keyword", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].rewardType").value("OFFLINE"));
    }

    @Test
    void workspaceUsesTheSignedInAccountForOwnedAndAcceptedTasks() throws Exception {
        mvc.perform(get("/users/me/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me/tasks").param("keyword", prefix)
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix)
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.items[0].fulfillmentStatus").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].candidateCount").doesNotExist());
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("status", "IN_PROGRESS")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].fulfillmentStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.items[0].candidateCount").value(0));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("role", "REQUESTER")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("role", "REQUESTER")
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("role", "PROVIDER")
                        .param("status", "IN_PROGRESS").header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/users/me/tasks").param("role", "invalid").header("Authorization", bearer(owner)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/users/me/tasks").param("keyword", prefix)
                        .param("workspaceUserId", Long.toString(owner)).header("Authorization", bearer(user("other"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void eachProviderRetainsOnlyTheirOwnProofsAfterReassignment() throws Exception {
        long former = user("former");
        long taskId = task(owner, "replacement", "IN_PROGRESS", 24);
        long first = fulfillment(taskId, former, "WITHDRAWN");
        long second = fulfillment(taskId, provider, "PENDING_CONFIRMATION");
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?,'发布同学'),(?,'前任接单者'),(?,'当前接单者')",
                owner, former, provider);
        jdbc.update("UPDATE tasks SET current_fulfillment_id=? WHERE id=?", second, taskId);
        jdbc.update("INSERT INTO completion_proofs(fulfillment_id,submitter_id,description) VALUES(?,?,?),(?,?,?)",
                first, former, "first proof", second, provider, "second proof");
        jdbc.update("INSERT INTO fulfillment_histories(fulfillment_id,event_type,to_status) VALUES "
                + "(?,'PROVIDER_WITHDRAWN','WITHDRAWN'),(?,'PROOF_SUBMITTED','PENDING_CONFIRMATION')",
                first, second);
        jdbc.update("INSERT INTO completion_proofs(fulfillment_id,submitter_id,description,reject_reason,"
                + "submitted_at,rejected_at) VALUES(?,?,?, ?,NOW() - INTERVAL 2 HOUR,NOW() - INTERVAL 1 HOUR)",
                first, former, "earlier proof", "please add a photo");
        String path = "/tasks/" + taskId;
        mvc.perform(get("/users/me/tasks/overview").param("section", "RECENT")
                        .header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/users/me/fulfillments").param("keyword", prefix + "replacement")
                        .param("role", "REQUESTER").param("size", "1").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].fulfillment.id").value(second));
        mvc.perform(get("/users/me/fulfillments").param("keyword", prefix + "replacement")
                        .param("sortBy", "OLDEST").param("size", "1").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].fulfillment.id").value(first));
        mvc.perform(get("/users/me/fulfillments").param("keyword", prefix + "active")
                        .header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix + "replacement").param("role", "PROVIDER")
                        .header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(taskId));
        mvc.perform(get(path).header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(taskId))
                .andExpect(jsonPath("$.data.routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.fulfillments").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.history").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.submissions").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.completionProof").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.attachments").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.reviews").doesNotHaveJsonPath());
        mvc.perform(get(path).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"));

        String firstPath = "/fulfillments/" + first;
        mvc.perform(get(firstPath).header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.fulfillment.id").value(first))
                .andExpect(jsonPath("$.data.fulfillment.requesterName").value("发布同学"))
                .andExpect(jsonPath("$.data.fulfillment.providerName").value("前任接单者"))
                .andExpect(jsonPath("$.data.task.id").value(taskId))
                .andExpect(jsonPath("$.data.task.providerName").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.history[0].toStatus").value("WITHDRAWN"))
                .andExpect(jsonPath("$.data.submissions.length()").value(2))
                .andExpect(jsonPath("$.data.submissions[0].proof.description").value("first proof"))
                .andExpect(jsonPath("$.data.submissions[1].proof.rejectReason").value("please add a photo"))
                .andExpect(jsonPath("$.data.dispute").isEmpty())
                .andExpect(jsonPath("$.data.completionProof").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.attachments").doesNotHaveJsonPath());
        mvc.perform(get(firstPath).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"));
        mvc.perform(get(firstPath).header("Authorization", bearer(provider))).andExpect(status().isNotFound());
        mvc.perform(get("/fulfillments/" + second).header("Authorization", bearer(former)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/fulfillments/" + second).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"))
                .andExpect(jsonPath("$.data.submissions[0].proof.description").value("second proof"));

        String listPath = path + "/fulfillments";
        mvc.perform(get(listPath).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[*].id").value(
                        contains((int) second, (int) first)));
        mvc.perform(get(listPath).header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(first));
        mvc.perform(get(listPath).header("Authorization", bearer(user("reader"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());

        String mine = "/users/me/fulfillments";
        mvc.perform(get(mine).param("role", "PROVIDER").header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].fulfillment.id").value(first))
                .andExpect(jsonPath("$.data.items[0].task.id").value(taskId))
                .andExpect(jsonPath("$.data.items[0].task.routeHint").doesNotHaveJsonPath());
        mvc.perform(get(mine).param("role", "REQUESTER").param("status", "WITHDRAWN")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].fulfillment.id").value(first));
        mvc.perform(get(mine).param("status", "DISPUTED").header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get(mine).param("status", "invalid").header("Authorization", bearer(former)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(mine).param("role", "REQUESTER").header("Authorization", bearer(former)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get(mine).param("size", "1").param("page", "2").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void onlyParticipantsAndTheHandlingAdminCanReadDisputedProofFilesAndReviews() throws Exception {
        long handler = user("handler");
        long otherAdmin = user("other-admin");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id IN (?,?)", handler, otherAdmin);
        long taskId = task(owner, "disputed", "COMPLETED", 24);
        long attempt = fulfillment(taskId, provider, "DISPUTE_COMPLETED");
        long former = fulfillment(taskId, user("former"), "WITHDRAWN");
        jdbc.update("UPDATE tasks SET current_fulfillment_id=? WHERE id=?", attempt, taskId);
        jdbc.update("INSERT INTO task_disputes(fulfillment_id,task_id,initiator_id,initiator_role,reason,"
                + "status,ruling,ruling_note,handler_id,handled_at) "
                + "VALUES(?,?,?,'PROVIDER','delivery','RESOLVED','FAVOR_PROVIDER','accepted',?,NOW())",
                attempt, taskId, provider, handler);
        jdbc.update("INSERT INTO reviews(fulfillment_id,task_id,reviewer_id,reviewee_id,reviewee_role,rating) "
                + "VALUES(?,?,?,?,'PROVIDER',5)", attempt, taskId, owner, provider);
        jdbc.update("INSERT INTO completion_proofs(fulfillment_id,submitter_id,description) VALUES(?,?,'sent')",
                attempt, provider);
        long proof = jdbc.queryForObject("SELECT id FROM completion_proofs WHERE fulfillment_id=?",
                Long.class, attempt);
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        long file = files.save(provider, FilePurpose.COMPLETION_PROOF,
                new MockMultipartFile("files", "proof.png", "image/png", png)).getId();
        long secondFile = files.save(provider, FilePurpose.COMPLETION_PROOF,
                new MockMultipartFile("files", "second.png", "image/png", png)).getId();
        jdbc.update("INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(?,?,0),(?,?,1)",
                proof, file, proof, secondFile);
        String path = "/tasks/" + taskId;
        String image = "/completion/" + proof + "/images/" + file;
        long dispute = jdbc.queryForObject("SELECT id FROM task_disputes WHERE fulfillment_id=?", Long.class, attempt);
        long evidence = files.save(provider, FilePurpose.DISPUTE_EVIDENCE,
                new MockMultipartFile("files", "evidence.png", "image/png", png)).getId();
        long secondEvidence = files.save(owner, FilePurpose.DISPUTE_EVIDENCE,
                new MockMultipartFile("files", "second-evidence.png", "image/png", png)).getId();
        jdbc.update("INSERT INTO task_dispute_files(dispute_id,uploader_id,file_id,note) "
                        + "VALUES(?,?,?,'response'),(?,?,?,'delivery')",
                dispute, owner, secondEvidence, dispute, provider, evidence);
        String disputePath = "/disputes/" + dispute;
        String disputeImage = disputePath + "/images/" + evidence;
        String publicPrefix = "/api/v1";
        for (long reader : new long[]{owner, provider, handler}) {
            mvc.perform(get(disputeImage).header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(content().bytes(png));
            mvc.perform(get(path + image).header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(content().bytes(png));
            mvc.perform(get(path + "/reviews").header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].rating").value(5));
        }
        mvc.perform(get(path).header("Authorization", bearer(handler)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"));
        String fulfillmentPath = "/fulfillments/" + attempt;
        mvc.perform(get(fulfillmentPath).header("Authorization", bearer(handler)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.dispute.id").value(dispute))
                .andExpect(jsonPath("$.data.routeHint").value("private"))
                .andExpect(jsonPath("$.data.submissions[0].attachments[0].fileUrl").value(publicPrefix + path + image))
                .andExpect(jsonPath("$.data.submissions[0].attachments[1].fileUrl")
                        .value(publicPrefix + path + "/completion/" + proof + "/images/" + secondFile));
        mvc.perform(get(disputePath).header("Authorization", bearer(handler)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images.length()").value(2))
                .andExpect(jsonPath("$.data.images[0].file.fileUrl").value(publicPrefix + disputeImage))
                .andExpect(jsonPath("$.data.images[1].file.fileUrl")
                        .value(publicPrefix + disputePath + "/images/" + secondEvidence))
                .andExpect(jsonPath("$.data.submissions[0].attachments.length()").value(2));
        mvc.perform(get(path + "/fulfillments").header("Authorization", bearer(handler)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get(fulfillmentPath).header("Authorization", bearer(otherAdmin))).andExpect(status().isNotFound());
        mvc.perform(get(path + "/reviews").param("fulfillmentId", Long.toString(attempt))
                        .header("Authorization", bearer(handler)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].rating").value(5));
        mvc.perform(get(path + "/reviews").param("fulfillmentId", Long.toString(attempt))
                        .header("Authorization", bearer(otherAdmin))).andExpect(status().isForbidden());
        mvc.perform(get(path + "/reviews").param("fulfillmentId", Long.toString(former))
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(path + "/reviews").param("fulfillmentId", Long.toString(former))
                        .header("Authorization", bearer(handler))).andExpect(status().isForbidden());
        mvc.perform(get(path + "/reviews").param("fulfillmentId", "0")
                        .header("Authorization", bearer(owner))).andExpect(status().isBadRequest());
        mvc.perform(get(path + "/reviews").param("fulfillmentId", Long.toString(Long.MAX_VALUE))
                        .header("Authorization", bearer(owner))).andExpect(status().isNotFound());
        mvc.perform(get(disputeImage).header("Authorization", bearer(otherAdmin))).andExpect(status().isNotFound());
        mvc.perform(get(path + image).header("Authorization", bearer(otherAdmin))).andExpect(status().isNotFound());
        mvc.perform(get(path + "/reviews").header("Authorization", bearer(otherAdmin)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/tasks/" + task(owner, "other-task", "OPEN", 24) + image)
                .header("Authorization", bearer(owner))).andExpect(status().isNotFound());
    }

    @Test
    void privateTaskStatesHonorPastApplicationsAndFulfillments() throws Exception {
        long pastApplicant = user("applicant");
        long former = user("former");
        long admin = user("admin");
        long outsider = user("outsider");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", admin);
        for (String state : new String[]{"CANCELLED", "TERMINATED"}) {
            long id = task(owner, state, state, 24);
            long attempt = fulfillment(id, former, "TERMINATED_PROVIDER_BREACH");
            jdbc.update("UPDATE tasks SET current_fulfillment_id=? WHERE id=?", attempt, id);
            jdbc.update("INSERT INTO task_applications(task_id,applicant_id,message,status)"
                    + " VALUES(?,?,'fixture','WITHDRAWN')", id, pastApplicant);
            String path = "/tasks/" + id;
            for (long reader : new long[]{pastApplicant, former, admin}) {
                mvc.perform(get(path).header("Authorization", bearer(reader)))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").doesNotExist());
            }
            mvc.perform(get(path)).andExpect(status().isNotFound());
            mvc.perform(get(path).header("Authorization", bearer(outsider))).andExpect(status().isNotFound());
            mvc.perform(get("/fulfillments/" + attempt).header("Authorization", bearer(former)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").doesNotExist());
        }
        for (String state : new String[]{"PENDING_REVIEW", "REJECTED"}) {
            long id = task(owner, state, state, 24);
            String path = "/tasks/" + id;
            mvc.perform(get(path).header("Authorization", bearer(owner))).andExpect(status().isOk());
            mvc.perform(get(path).header("Authorization", bearer(admin))).andExpect(status().isOk());
            mvc.perform(get(path).header("Authorization", bearer(outsider))).andExpect(status().isNotFound());
        }
    }

    private long fulfillment(long taskId, long worker, String state) {
        jdbc.update("INSERT INTO task_fulfillments(task_id,requester_id,provider_id,status) VALUES(?,?,?,?)",
                taskId, owner, worker, state);
        return jdbc.queryForObject("SELECT id FROM task_fulfillments WHERE task_id=? AND provider_id=?",
                Long.class, taskId, worker);
    }

    private long user(String label) {
        String email = label + prefix + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,?)", email, "unused");
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    private long task(long author, String label, String state, int hours) {
        String title = prefix + label;
        jdbc.update("INSERT INTO tasks(requester_id,title,status,category,matching_mode,reward_type,"
                + "deadline,route_hint,description,campus,location,completion_standard)"
                + " VALUES(?,?,?,'TUTORING','APPLICATION','OFFLINE',TIMESTAMPADD(HOUR,?,NOW()),"
                + "'private','Description','Campus','Location','Standard')",
                author, title, state, hours);
        return jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", Long.class, author, title);
    }

    private String bearer(long userId) {
        var role = jdbc.queryForObject("SELECT role FROM users WHERE id=?", String.class, userId);
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.valueOf(role), true, SESSION);
    }
}
