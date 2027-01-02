package com.campusbridge.discovery;

import com.campusbridge.account.enums.UserRole;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.campusbridge.support.TestIds.newId;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskWorkspaceMySqlTest extends TaskBrowseMySqlSupport {
    @Test
    void applicationPagesFilterBeforePagingAndOnlyExposeTheApplicantsRecords() throws Exception {
        String path = "/task-applications/mine/page";
        UUID first = task("first", "OPEN", 24);
        UUID second = task("second", "OPEN", 24);
        jdbc.update("""
                INSERT INTO task_applications(id,task_id,applicant_id,message)
                VALUES (?,?,?,'周五协助'),(?,?,?,'周六协助'),(?,?,?,'其他人协助')
                """,
                newId(), first, provider, newId(), second, provider, newId(), first, insertUser());
        mvc.perform(get(path).param("size", "1").param("page", "2").param("keyword", "协助")
                        .param("status", "PENDING").header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].task.id").value(first.toString()))
                .andExpect(jsonPath("$.data.items[0].task.routeHint").doesNotHaveJsonPath());
        mvc.perform(get(path).param("sortBy", "OLDEST").param("keyword", prefix)
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].task.id").value(first.toString()));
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
        jdbc.update("INSERT INTO task_drafts(id,requester_id,title) VALUES(?,?,?)",
                newId(), owner, prefix + "draft");
        jdbc.update("INSERT INTO task_drafts(id,requester_id,description) VALUES (?,?,?),(?,?,?)",
                newId(), owner, prefix, newId(), provider, prefix);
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
    void pendingTasksUseCallerAndRejectInvalidPages() throws Exception {
        task("active", "IN_PROGRESS", 24);
        String overview = "/users/me/tasks/pending";
        String pending = "/users/me/tasks/pending-count";
        mvc.perform(get(overview).param("size", "101").header("Authorization", bearer(provider)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(pending).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(1));
        mvc.perform(get(overview).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].nextAction").value("SUBMIT"));
        mvc.perform(get(overview).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void candidateListIncludesReputationAndCancelledApplicationOmitsTheRouteHint() throws Exception {
        UUID taskId = task("application", "OPEN", 12);
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'申请者')", newId(), provider);
        insertVerification(provider);
        jdbc.update("INSERT INTO task_applications(id,task_id,applicant_id,message) VALUES (?,?,?,'可以协助')",
                newId(), taskId, provider);
        UUID cancelled = task("breach", "CANCELLED", 12);
        UUID handler = insertUser(UserRole.ADMIN);
        jdbc.update("UPDATE tasks SET cancellation_reason='BREACH_REFUND' WHERE id=?", cancelled);
        jdbc.update("""
                INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,ruling,
                        ruling_note,handler_id,handled_at)
                VALUES(?,?,?,'REQUESTER','未交付','RESOLVED','PROVIDER_BREACH','核实未交付',?,NOW())
                """, newId(), cancelled, owner, handler);
        mvc.perform(get("/users/{id}/profile", provider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewSummary.providerBreachCount").value(1))
                .andExpect(jsonPath("$.data.reviewSummary.requesterBreachCount").value(0))
                .andExpect(jsonPath("$.data.reviewSummary.providerReviewCount").value(0))
                .andExpect(jsonPath("$.data.reviewSummary.averageRating").value(0))
                .andExpect(jsonPath("$..ruling").isEmpty());
        UUID active = task("active", "IN_PROGRESS", 24);
        mvc.perform(get("/tasks/{id}", active))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerReputation.verified").value(true))
                .andExpect(jsonPath("$..providerBreachCount").isEmpty());
        mvc.perform(get("/tasks/{id}/applications", taskId).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].applicantId").value(provider.toString()))
                .andExpect(jsonPath("$.data[0].verified").value(true))
                .andExpect(jsonPath("$..providerBreachCount").isEmpty())
                .andExpect(jsonPath("$.data[0].reviewCount").value(0));
        mvc.perform(get("/tasks/{id}/applications", taskId).header("Authorization", bearer(provider)))
                .andExpect(status().isForbidden());
        jdbc.update("UPDATE tasks SET status='CANCELLED',cancelled_at=NOW(),"
                + "cancellation_reason='REQUESTER_CANCELLED' WHERE id=?", taskId);
        jdbc.update("UPDATE task_applications SET status='CANCELLED',handled_at=NOW() WHERE task_id=?", taskId);
        mvc.perform(get("/task-applications/mine").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].application.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data[0].task.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data[0].task.routeHint").doesNotHaveJsonPath());
    }

    @Test
    void workspaceUsesTheSignedInAccountForOwnedAndAcceptedTasks() throws Exception {
        createWorkspace();
        mvc.perform(get("/users/me/tasks").param("keyword", prefix)
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("role", "PROVIDER")
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.items[0].fulfillmentStatus").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].candidateCount").doesNotExist());
        mvc.perform(get("/users/me/tasks").param("keyword", prefix).param("status", "IN_PROGRESS")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].status").value("IN_PROGRESS"))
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
                        .param("workspaceUserId", owner.toString()).header("Authorization", bearer(insertUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }
}
