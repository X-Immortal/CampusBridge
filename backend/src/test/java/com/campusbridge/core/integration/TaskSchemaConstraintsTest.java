package com.campusbridge.core.integration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskSchemaConstraintsTest {
    @ParameterizedTest
    @ValueSource(strings = {"H2", "MySQL"})
    void bothSchemasEnforceDraftTaskFulfillmentAndEscrowConstraints(String database) throws Exception {
        try (Connection connection = connect(database)) {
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
        assertThat(jdbc.queryForObject("SELECT title FROM task_drafts WHERE requester_id=?", String.class, user))
                .isNull();
        assertThatThrownBy(() -> jdbc.update("INSERT INTO tasks(requester_id) VALUES(?)", user))
                .isInstanceOf(DataAccessException.class);
        jdbc.update("""
                INSERT INTO tasks(requester_id,category,matching_mode,title,description,campus,location,deadline,
                    reward_type,reward_amount,completion_standard)
                VALUES(?,'ERRAND','DIRECT_ACCEPT','Fixture','Fixture','Campus','Gate',NOW(),'ONLINE',10,'Deliver')
                """, user);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", Long.class, user);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_amount=NULL WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_amount=0 WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET reward_type='FREE' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE tasks SET status='DRAFT' WHERE id=?", task))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT open_timeout_reminded_at FROM tasks WHERE id=?", String.class, task))
                .isNull();

        String fulfillment = "INSERT INTO task_fulfillments(task_id,requester_id,provider_id) VALUES(?,?,?)";
        jdbc.update(fulfillment, task, user, user);
        assertThatThrownBy(() -> jdbc.update(fulfillment, task, user, user)).isInstanceOf(DataAccessException.class);
        long fid = jdbc.queryForObject("SELECT id FROM task_fulfillments WHERE task_id=?", Long.class, task);
        assertThat(jdbc.queryForObject(
                "SELECT confirmation_timeout_reminded_at FROM task_fulfillments WHERE id=?", String.class, fid))
                .isNull();
        String history = "INSERT INTO fulfillment_histories(fulfillment_id,event_type,to_status) VALUES(?,?,?)";
        jdbc.update(history, fid, "DIRECT_ACCEPTED", "IN_PROGRESS");
        assertThat(jdbc.queryForObject("SELECT from_status FROM fulfillment_histories WHERE fulfillment_id=?",
                String.class, fid)).isNull();
        assertThatThrownBy(() -> jdbc.update(history, null, "DIRECT_ACCEPTED", "IN_PROGRESS"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(history, fid, "CREATED", "IN_PROGRESS"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(history, fid, "DIRECT_ACCEPTED", "OPEN"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(history, fid, "DIRECT_ACCEPTED", null))
                .isInstanceOf(DataAccessException.class);

        String payment = "INSERT INTO payment_orders(order_no,biz_type,biz_id,payer_id,amount,status)"
                + " VALUES(?,'TASK_ESCROW',?,?,10,?)";
        jdbc.update(payment, UUID.randomUUID().toString(), task, user, "REFUNDED");
        assertThatThrownBy(() -> jdbc.update(payment, UUID.randomUUID().toString(), task, user, "FROZEN"))
                .isInstanceOf(DataAccessException.class);
    }

    private Connection connect(String database) throws Exception {
        if (database.equals("MySQL")) {
            String url = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
            Assumptions.assumeTrue(url != null && !url.isBlank());
            Connection connection = DriverManager.getConnection(url, System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"),
                    System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
            assertThat(connection.getCatalog()).endsWith("_test");
            return connection;
        }
        Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:task_schema_" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE", "sa", "");
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/demo-schema.sql"));
        return connection;
    }
}
