package com.campusbridge.integration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskSchemaConstraintsTest {
    @Test
    void mysqlEnforcesDraftTaskAndEscrowConstraints() throws Exception {
        String url = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank());
        try (Connection connection = DriverManager.getConnection(url, System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"),
                System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"))) {
            assertThat(connection.getCatalog()).endsWith("_test");
            connection.setAutoCommit(false);
            var jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            try {
                verifyConstraints(jdbc);
            } finally {
                connection.rollback();
            }
        }
    }

    private void verifyConstraints(JdbcTemplate jdbc) {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'fixture')", email);
        long user = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        jdbc.update("INSERT INTO task_drafts(requester_id) VALUES(?)", user);
        assertThat(jdbc.queryForObject("SELECT draft_version FROM task_drafts WHERE requester_id=?",
                Integer.class, user)).isOne();
        assertThat(jdbc.queryForObject("SELECT title FROM task_drafts WHERE requester_id=?", String.class, user))
                .isNull();
        assertThatThrownBy(() -> jdbc.update("INSERT INTO tasks(requester_id) VALUES(?)", user))
                .isInstanceOf(DataAccessException.class);
        jdbc.update("""
                INSERT INTO tasks(requester_id,category,matching_mode,title,description,campus,location,deadline,
                    delivery_deadline,reward_type,reward_amount,completion_standard)
                VALUES(?,'ERRAND','DIRECT_ACCEPT','Fixture','Fixture','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'ONLINE',10,'Deliver')
                """, user);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", Long.class, user);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET campus='未知' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_tasks_campus");
        assertThatThrownBy(() -> jdbc.update("UPDATE task_drafts SET campus='未知' WHERE requester_id=?", user))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_task_drafts_campus");
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_amount=NULL WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_amount=0 WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_type='FREE' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET status='DRAFT' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        for (String values : java.util.List.of("status='IN_PROGRESS'", "status='CANCELLED'",
                "status='IN_PROGRESS', provider_id=requester_id, accepted_at=NOW()")) {
            assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET " + values + " WHERE id=?", task))
                    .isInstanceOf(DataAccessException.class);
        }
        String application = "INSERT INTO task_applications(task_id,applicant_id,message) VALUES(?,?,'申请')";
        jdbc.update(application, task, user);
        assertThatThrownBy(() -> jdbc.update(application, task, user)).isInstanceOf(DataAccessException.class);
        jdbc.update("UPDATE task_applications SET status='WITHDRAWN',handled_at=NOW() WHERE task_id=?", task);
        jdbc.update(application, task, user);
        String proof = "INSERT INTO completion_proofs(task_id,submitter_id,description,delivery_deadline)"
                + " VALUES(?,?,'说明',NOW())";
        jdbc.update(proof, task, user);
        assertThatThrownBy(() -> jdbc.update(proof, task, user)).isInstanceOf(DataAccessException.class);
        String release = "INSERT INTO task_negotiations(task_id,initiator_id,reason,created_at,expires_at,status)"
                + " VALUES(?,?,'原因',NOW(),NOW()+INTERVAL 1 DAY,'PENDING')";
        jdbc.update(release, task, user);
        assertThatThrownBy(() -> jdbc.update(release, task, user)).isInstanceOf(DataAccessException.class);

        String payment = "INSERT INTO payment_orders(order_no,biz_type,biz_id,payer_id,amount,status)"
                + " VALUES(?,'TASK_ESCROW',?,?,10,?)";
        jdbc.update(payment, UUID.randomUUID().toString(), task, user, "REFUNDED");
        assertThatThrownBy(() -> jdbc.update(payment, UUID.randomUUID().toString(), task, user, "FROZEN"))
                .isInstanceOf(DataAccessException.class);
    }
}
