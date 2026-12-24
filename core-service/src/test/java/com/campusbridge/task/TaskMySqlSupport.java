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


abstract class TaskMySqlSupport extends MySqlTestSupport implements TestCaller {
    @Autowired TaskService tasks;
    @Autowired TaskApplicationService matching;
    long owner;
    long provider;

    @BeforeEach
    void users() {
        owner = verifiedUser();
        provider = verifiedUser();
    }

    long fundedUser(UserRole role) {
        long id = insertUserWithProfile("测试账号", role);
        jdbc.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,100)", id);
        return id;
    }

    long verifiedUser() {
        long id = fundedUser(UserRole.USER);
        String key = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size) "
                + "VALUES(?,'VERIFICATION',?,'proof.png','image/png',1)", id, key);
        jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                + "student_number_hash,school,evidence_file_id,status) "
                + "SELECT ?,'fixture','fixture',SHA2(?,256),'School',id,'VERIFIED' FROM files"
                + " WHERE relative_path=?", id, key, key);
        return id;
    }

    long startTask() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        return id;
    }

    long recruiting() {
        return tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
    }

    long apply(long id, long user) {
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

    long pendingTicket(long id) {
        return count("SELECT id FROM content_review_tickets WHERE target_id=? AND target_type='TASK'"
                + " AND status='PENDING'", id);
    }

    void expire(long id) {
        jdbc.update("UPDATE tasks SET deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", id);
    }

    long eventCount(long id, String event) {
        return count("SELECT COUNT(*) FROM task_histories WHERE task_id=? AND event_type=?", id, event);
    }

    String order(long id) {
        return text("SELECT status FROM payment_orders WHERE biz_id=?", id);
    }

    String state(long id) {
        return text("SELECT status FROM tasks WHERE id=?", id);
    }

    long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }
}
