package com.campusbridge.core.task.service;

import com.campusbridge.core.task.enums.TaskStatusTransitionAction;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.TaskView;
import java.util.List;

import com.campusbridge.core.credit.enums.CreditSourceType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.credit.service.CreditService;
import com.campusbridge.core.task.service.TaskNotificationService;
import com.campusbridge.core.task.service.TaskHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskModerationService {
    private final TaskMapper taskMapper;
    private final TaskHistoryService taskHistoryService;
    private final CreditService creditService;
    private final TaskNotificationService notificationService;

    public List<TaskView> listPendingTasks(Integer page, Integer size) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);
        TaskQuery query = TaskQuery.builder()
                .status(TaskStatus.PENDING_REVIEW).page(safePage).size(safeSize).includePrivate(true).build();
        return taskMapper.selectWithFilters(new Page<>(safePage, safeSize, false), query).getRecords();
    }

    public PagedResult<TaskView> listAppeals(Integer page, Integer size) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);
        TaskQuery query = TaskQuery.builder()
                .status(TaskStatus.DISPUTED).includePrivate(true).page(safePage).size(safeSize).build();
        Page<TaskView> result = taskMapper.selectWithFilters(new Page<>(safePage, safeSize), query);
        return new PagedResult<>(result.getRecords(), safePage, safeSize, result.getTotal());
    }

    public Task approveTask(Long adminUserId, Long taskId) {
        Task task = transition(taskId, TaskStatus.PENDING_REVIEW, TaskStatus.OPEN);
        taskHistoryService.recordHistory(taskId, TaskStatus.PENDING_REVIEW, TaskStatus.OPEN,
                adminUserId, TaskHistoryEventType.MODERATION_APPROVED, null);
        return task;
    }

    public Task rejectTask(Long adminUserId, Long taskId, String reason) {
        Task task = transition(taskId, TaskStatus.PENDING_REVIEW, TaskStatus.REJECTED);
        taskHistoryService.recordHistory(taskId, TaskStatus.PENDING_REVIEW, TaskStatus.REJECTED,
                adminUserId, TaskHistoryEventType.MODERATION_REJECTED, reason);
        return task;
    }

    public void dismissAppeal(Long adminUserId, Long taskId) {
        Task task = transition(taskId, TaskStatus.DISPUTED, TaskStatus.COMPLETED);
        creditService.awardTaskReward(task);
        taskHistoryService.recordHistory(taskId, TaskStatus.DISPUTED, TaskStatus.COMPLETED,
                adminUserId, TaskHistoryEventType.APPEAL_DISMISSED, null);
        notificationService.notifyTaskStatusChanged(
                task, TaskStatus.COMPLETED, adminUserId, "管理员已驳回申诉，任务正常完成。");
    }

    public void punishAppeal(Long adminUserId, Long taskId) {
        Task task = transition(taskId, TaskStatus.DISPUTED, TaskStatus.COMPLETED);
        if (task.getProviderId() != null) {
            creditService.adjustCredit(task.getProviderId(), -20, "任务 #" + taskId + " 申诉处罚扣分",
                    CreditSourceType.TASK, taskId);
        }
        taskHistoryService.recordHistory(
                taskId, TaskStatus.DISPUTED, TaskStatus.COMPLETED, adminUserId,
                        TaskHistoryEventType.APPEAL_PUNISHED, "执行者扣除20积分");
        notificationService.notifyTaskStatusChanged(
                task, TaskStatus.COMPLETED, adminUserId, "管理员已支持申诉并对执行者扣除20积分。");
    }

    public void markTaskDisputedIfAllowed(Long operatorId, Task task, Long reportId, String reason) {
        if (task == null || task.getId() == null) {
            return;
        }
        if (!isTaskParticipant(task, operatorId)
                || !TaskStatusTransitionAction.DISPUTE.canTransitionFrom(task.getStatus())) {
            return;
        }

        TaskStatus fromStatus = task.getStatus();
        LocalDateTime now = LocalDateTime.now();
        if (taskMapper.updateStatusById(task.getId(), fromStatus, TaskStatus.DISPUTED, now) != 1) {
            return;
        }

        taskHistoryService.recordHistory(
                task.getId(),
                fromStatus,
                TaskStatus.DISPUTED,
                operatorId,
                TaskHistoryEventType.REPORT_CREATED, buildReportHistoryNote(reportId, reason));
        notificationService.notifyTaskStatusChanged(
                task,
                TaskStatus.DISPUTED,
                operatorId,
                reason);
        task.setStatus(TaskStatus.DISPUTED);
        task.setUpdatedAt(now);
    }

    public void markTaskDisputedByAdmin(Long adminUserId, Task task, Long reportId, String reason) {
        if (task == null || task.getId() == null) {
            return;
        }
        if (!TaskStatusTransitionAction.DISPUTE.canTransitionFrom(task.getStatus())) {
            return;
        }

        TaskStatus fromStatus = task.getStatus();
        LocalDateTime now = LocalDateTime.now();
        if (taskMapper.updateStatusById(task.getId(), fromStatus, TaskStatus.DISPUTED, now) != 1) {
            return;
        }

        taskHistoryService.recordHistory(
                task.getId(),
                fromStatus,
                TaskStatus.DISPUTED,
                adminUserId,
                TaskHistoryEventType.REPORT_RESOLVED, buildReportHistoryNote(reportId, reason));
        notificationService.notifyTaskStatusChanged(
                task,
                TaskStatus.DISPUTED,
                adminUserId,
                reason);
        task.setStatus(TaskStatus.DISPUTED);
        task.setUpdatedAt(now);
    }

    private String buildReportHistoryNote(Long reportId, String reason) {
        String note = "举报 #" + reportId;
        if (reason != null && !reason.isBlank()) {
            note += "；原因：" + reason.trim();
        }
        return note.length() <= 300 ? note : note.substring(0, 300);
    }

    private boolean isTaskParticipant(Task task, Long userId) {
        if (task == null || userId == null) {
            return false;
        }
        return userId.equals(task.getRequesterId()) || userId.equals(task.getProviderId());
    }

    private Task transition(Long taskId, TaskStatus fromStatus, TaskStatus toStatus) {
        Task task = taskMapper.selectByIdForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        if (fromStatus != task.getStatus()
                || taskMapper.updateStatusById(taskId, fromStatus, toStatus, now) != 1) {
            throw new BusinessException(ErrorCode.TASK_002_INVALID_STATUS_TRANSITION);
        }
        task.setStatus(toStatus);
        task.setUpdatedAt(now);
        return task;
    }
}
