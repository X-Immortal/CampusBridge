package com.campusbridge.discovery;

import com.campusbridge.discovery.service.RecommendationService;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.util.UUID;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.TestIds.newId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskDiscoveryMySqlTest extends TaskBrowseMySqlSupport {
    @Autowired private SqlSession sql;
    @Autowired private RecommendationService recommendations;

    @Test
    void contentTitlesOnlyIncludeReadableReferencesForEachViewer() throws Exception {
        String path = "/content/titles";
        UUID cancelled = task("cancelled", "CANCELLED", 5);
        UUID pending = task("pending", "PENDING_REVIEW", 5);
        jdbc.update("INSERT INTO task_applications(id,task_id,applicant_id,message) VALUES (?,?,?,'申请')",
                newId(), cancelled, provider);
        jdbc.update("""
                INSERT INTO posts(id,author_id,title,content,status,comments_closed)
                VALUES (?,?,?,?,'PUBLISHED',TRUE)
                """, newId(), owner, prefix + "CLOSED", "正文");
        for (String state : new String[]{"HIDDEN", "DELETED"}) {
            jdbc.update("INSERT INTO posts(id,author_id,title,content,status) VALUES (?,?,?,?,?)",
                newId(), owner, prefix + state, "正文", state);
        }
        String[] postIds = jdbc.queryForList("SELECT id FROM posts WHERE author_id=?", UUID.class, owner)
                .stream().map(String::valueOf).toArray(String[]::new);
        String[] taskIds = {String.valueOf(cancelled), String.valueOf(pending)};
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
        mvc.perform(get(path).param("taskIds", taskIds).header("Authorization", bearer(insertUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(path).param("postIds", postIds).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title").value(containsInAnyOrder(
                        prefix + "CLOSED", prefix + "HIDDEN")));
    }

    @Test
    void titlesExcludeDisabledAccountsAndHiddenReplyThreads() throws Exception {
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES (?,?, '同学')", newId(), owner);
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) VALUES (?,?,?,?, 'PUBLISHED')",
                newId(), owner, prefix, "正文");
        UUID post = jdbc.queryForObject("SELECT id FROM posts WHERE author_id=?", UUID.class, owner);
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) VALUES (?,?,?,?, 'PUBLISHED')",
                newId(), post, owner, "楼主回复");
        UUID root = jdbc.queryForObject("SELECT id FROM replies WHERE post_id=?", UUID.class, post);
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status,root_reply_id,parent_reply_id) "
                + "VALUES (?,?,?,?, 'PUBLISHED',?,?)", newId(), post, owner, "子回复", root, root);
        String[] replies = jdbc.queryForList("SELECT id FROM replies WHERE post_id=?", UUID.class, post)
                .stream().map(String::valueOf).toArray(String[]::new);
        var request = get("/content/titles").param("replyIds", replies).param("userIds", String.valueOf(owner))
                .header("Authorization", bearer(provider));
        mvc.perform(request).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title").value(containsInAnyOrder("同学", "楼主回复", "子回复")));
        jdbc.update("UPDATE replies SET status='HIDDEN' WHERE id=?", root);
        jdbc.update("UPDATE users SET enabled=0 WHERE id=?", owner);
        sql.clearCache();
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void discoveryComposesThePublicProfileAndPublishedTasks() throws Exception {
        createWorkspace();
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname,interest_tags) VALUES(?,?, '路人', JSON_ARRAY('看书'))",
                newId(), owner);
        task("unpublished", "PENDING_REVIEW", 12);
        jdbc.update("UPDATE tasks SET status='PENDING_CONFIRMATION',delivery_location='图书馆' "
                + "WHERE requester_id=? AND status='IN_PROGRESS'", owner);
        mvc.perform(get("/users/{id}/profile", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("路人"))
                .andExpect(jsonPath("$.data.interestTags[0]").value("看书"))
                .andExpect(jsonPath("$.data.reviewSummary.providerBreachCount").value(0))
                .andExpect(jsonPath("$.data.reviewSummary").isMap())
                .andExpect(jsonPath("$.data.email").doesNotExist());
        mvc.perform(get("/users/{id}/tasks", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.items[0].summary").value("Description"))
                .andExpect(jsonPath("$.data.items[0].matchingMode").value("APPLICATION"))
                .andExpect(jsonPath("$.data.items[0].deliveryLocation").value("图书馆"))
                .andExpect(jsonPath("$.data.items[0].providerId").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
    }

    @Test
    void taskPreferencesIncludeDirectlyAcceptedTasks() {
        task("active", "IN_PROGRESS", 24);
        jdbc.update("UPDATE tasks SET matching_mode='DIRECT_ACCEPT' WHERE requester_id=? AND status='IN_PROGRESS'",
                owner);
        var preferences = recommendations.getUserPreferences(provider);
        assertThat(preferences.preferredTaskCategories()).containsExactly(TaskCategory.TUTORING);
        assertThat(preferences.preferredRewardTypes()).containsExactly(RewardType.OFFLINE);
    }

    @Test
    void plazaAndFeedListOnlyRecruitingTasks() throws Exception {
        createWorkspace();
        mvc.perform(get("/tasks").param("keyword", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.page").value(1)).andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.items[0].location").value("Location"))
                .andExpect(jsonPath("$.data.items[0].providerId").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].providerName").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].sensitiveReason").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].category").value("TUTORING"))
                .andExpect(jsonPath("$.data.items[0].matchingMode").value("APPLICATION"))
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
        mvc.perform(get("/tasks").param("keyword", prefix).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value(prefix + "open"))
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
        mvc.perform(get("/content").param("keyword", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].rewardType").value("OFFLINE"));
    }
}
