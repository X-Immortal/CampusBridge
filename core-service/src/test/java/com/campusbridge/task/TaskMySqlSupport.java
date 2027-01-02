package com.campusbridge.task;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.support.MySqlTestSupport;
import com.campusbridge.support.TestCaller;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.EditTaskRequest;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskService;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.TestIds.newId;

abstract class TaskMySqlSupport extends MySqlTestSupport implements TestCaller {
    @Autowired TaskService tasks;
    @Autowired TaskApplicationService matching;
    UUID owner;
    UUID provider;

    @BeforeEach
    void users() {
        owner = verifiedUser();
        provider = verifiedUser();
    }

    UUID fundedUser(UserRole role) {
        UUID id = insertUserWithProfile("测试账号", role);
        jdbc.update("INSERT INTO point_accounts(id,user_id,balance) VALUES(?,?,100)", newId(), id);
        return id;
    }

    UUID verifiedUser() {
        UUID id = fundedUser(UserRole.USER);
        insertVerification(id);
        return id;
    }

    UUID startTask() {
        UUID id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        return id;
    }

    UUID recruiting() {
        return tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
    }

    UUID apply(UUID id, UUID user) {
        return matching.createApplication(asVerified(user), id, new CreateTaskApplicationRequest(1, "可以帮忙")).getId();
    }

    CreateTaskRequest form() {
        return form("帮忙取书", MatchingMode.DIRECT_ACCEPT);
    }

    CreateTaskRequest form(String title, MatchingMode mode) {
        return form(title, mode, "到门口领取");
    }

    CreateTaskRequest form(String title, MatchingMode mode, String hint) {
        return new CreateTaskRequest(TaskCategory.ERRAND, mode, title, "从图书馆取书", Campus.仙林, "图书馆",
                null, LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(3),
                RewardType.ONLINE, null, "送到服务台", false,
                hint, 12);
    }

    EditTaskRequest edit(String title, int version, int amount) {
        return new EditTaskRequest(version, TaskCategory.ERRAND, MatchingMode.APPLICATION, title, "调整地点",
                Campus.仙林, "南门", null, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2),
                RewardType.ONLINE, null, "送到", false, null, amount);
    }

    UUID pendingTicket(UUID id) {
        return jdbc.queryForObject("SELECT id FROM content_review_tickets WHERE target_id=? AND target_type='TASK'"
                + " AND status='PENDING'", UUID.class, id);
    }

    void expire(UUID id) {
        jdbc.update("UPDATE tasks SET deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", id);
    }

    long eventCount(UUID id, String event) {
        return count("SELECT COUNT(*) FROM task_histories WHERE task_id=? AND event_type=?", id, event);
    }

    String order(UUID id) {
        return text("SELECT status FROM payment_orders WHERE biz_id=?", id);
    }

    String state(UUID id) {
        return text("SELECT status FROM tasks WHERE id=?", id);
    }

    long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }
}
