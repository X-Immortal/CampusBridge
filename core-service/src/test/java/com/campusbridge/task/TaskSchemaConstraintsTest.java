package com.campusbridge.task;

import com.campusbridge.support.MySqlTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestIds.newId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class TaskSchemaConstraintsTest extends MySqlTestSupport {
    @Test
    void draftAllowsMissingTermsAndStartsAtVersionOne() {
        UUID user = insertUser();
        jdbc.update("INSERT INTO task_drafts(id,requester_id) VALUES(?,?)", newId(), user);
        assertThat(jdbc.queryForObject("SELECT draft_version FROM task_drafts WHERE requester_id=?",
                Integer.class, user)).isOne();
        assertThat(jdbc.queryForObject("SELECT title FROM task_drafts WHERE requester_id=?", String.class, user))
                .isNull();
        assertThatThrownBy(() -> jdbc.update("UPDATE task_drafts SET campus='未知' WHERE requester_id=?", user))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_task_drafts_campus");
    }

    @Test
    void formalTaskRequiresCompleteTermsAndAValidStatus() {
        UUID user = insertUser();
        assertThatThrownBy(() -> jdbc.update("INSERT INTO tasks(id,requester_id) VALUES(?,?)", newId(), user))
                .isInstanceOf(DataAccessException.class);
        UUID task = createTask(user);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET status='DRAFT' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            campus='未知'                                              | ck_tasks_campus
            reward_amount=NULL                                        | ck_tasks_reward_amount
            reward_amount=0                                           | ck_tasks_reward_amount
            reward_type='FREE'                                        | ck_tasks_reward_amount
            status='IN_PROGRESS'                                      | ck_tasks_provider
            status='CANCELLED'                                        | ck_tasks_cancel
            status='IN_PROGRESS',provider_id=requester_id,accepted_at=NOW() | ck_tasks_provider
            """)
    void inconsistentTaskViolatesTheExpectedConstraint(String update, String constraint) {
        UUID task = createTask(insertUser());
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET " + update + " WHERE id=?", task))
                .isInstanceOf(DataAccessException.class).hasMessageContaining(constraint);
    }

    @Test
    void onlyOnePendingApplicationProofAndNegotiationAreAllowed() {
        UUID user = insertUser();
        UUID task = createTask(user);
        String application = "INSERT INTO task_applications(id,task_id,applicant_id,message) VALUES(?,?,?,'申请')";
        jdbc.update(application, newId(), task, user);
        assertThatThrownBy(() -> jdbc.update(application, newId(), task, user))
                .isInstanceOf(DuplicateKeyException.class).hasMessageContaining("uk_task_applications_pending");
        jdbc.update("UPDATE task_applications SET status='WITHDRAWN',handled_at=NOW() WHERE task_id=?", task);
        jdbc.update(application, newId(), task, user);
        String proof = "INSERT INTO completion_proofs(id,task_id,submitter_id,description,delivery_deadline) "
                + "VALUES(?,?,?,'说明',NOW())";
        jdbc.update(proof, newId(), task, user);
        assertThatThrownBy(() -> jdbc.update(proof, newId(), task, user))
                .isInstanceOf(DuplicateKeyException.class).hasMessageContaining("uk_proofs_pending");
        String release = "INSERT INTO task_negotiations(id,task_id,initiator_id,reason,created_at,expires_at,status) "
                + "VALUES(?,?,?,'原因',NOW(),NOW()+INTERVAL 1 DAY,'PENDING')";
        jdbc.update(release, newId(), task, user);
        assertThatThrownBy(() -> jdbc.update(release, newId(), task, user))
                .isInstanceOf(DuplicateKeyException.class).hasMessageContaining("uk_negotiation_pending");
    }

    @Test
    void refundedTaskCannotReceiveAnotherEscrowOrder() {
        UUID user = insertUser();
        UUID task = createTask(user);
        String payment = "INSERT INTO payment_orders(id,order_no,biz_type,biz_id,payer_id,amount,status) "
                + "VALUES(?,?,'TASK_ESCROW',?,?,10,?)";
        jdbc.update(payment, newId(), UUID.randomUUID().toString(), task, user, "REFUNDED");
        assertThatThrownBy(() -> jdbc.update(payment, newId(), UUID.randomUUID().toString(), task, user, "FROZEN"))
                .isInstanceOf(DuplicateKeyException.class).hasMessageContaining("uk_payment_orders_biz");
    }

    private UUID createTask(UUID user) {
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,deadline,
                    delivery_deadline,reward_type,reward_amount,completion_standard)
                VALUES(?,?,'ERRAND','DIRECT_ACCEPT','Fixture','Fixture','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'ONLINE',10,'Deliver')
                """, newId(), user);
        return jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", UUID.class, user);
    }
}
