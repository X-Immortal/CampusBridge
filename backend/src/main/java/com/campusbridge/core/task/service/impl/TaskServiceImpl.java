package com.campusbridge.core.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.task.dto.view.TaskPageView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskHistoryMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.task.service.TaskWorkflow;
import com.campusbridge.core.task.service.TaskReputations;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {
    private final TaskReputations reputations;
    private final TaskMapper tasks;
    private final TaskHistoryMapper histories;
    private final TaskWorkflow workflow;
    private final ContentChecker checker;
    private final EscrowService escrow;
    private final ApplicationEventPublisher events;

    @Override
    public TaskPageView listTasks(TaskQuery query) {
        int page = query.getPage() == null ? 1 : query.getPage();
        int size = query.getSize() == null ? 20 : query.getSize();
        TaskWorkflow.validate(page > 0 && size > 0 && size <= 100, "分页参数无效");
        query.setIncludePrivate(false);
        var rows = tasks.selectWithFilters(new Page<>(page, size), query);
        reputations.attach(rows.getRecords());
        return new TaskPageView(rows.getRecords(), rows.getTotal(), page, size);
    }

    @Override
    public TaskView getTaskDetail(Long id, Long user) {
        var view = tasks.selectVisibleDetail(id, user);
        if (view == null) {
            throw new BusinessException(ErrorCode.TASK_001_NOT_FOUND);
        }
        reputations.attach(List.of(view));
        return view;
    }

    @Override
    public TaskView createTask(Long user, CreateTaskRequest form) {
        return submit(newTask(user), form, null);
    }

    @Override
    public TaskView publishDraft(Long user, Long id, CreateTaskRequest form) {
        return submit(owned(id, user, TaskStatus.DRAFT), form, TaskStatus.DRAFT);
    }

    @Override
    public TaskView updateTask(Long user, Long id, UpdateTaskRequest form) {
        Task task = owned(id, user, TaskStatus.OPEN);
        TaskWorkflow.validate(task.getRewardType() == form.rewardType
                && Objects.equals(task.getRewardAmount(), form.rewardAmount), "已发布任务的报酬类型和积分不可修改");
        TaskWorkflow.validate(task.getCategory() == form.category
                && (form.matchingMode == null || form.matchingMode == task.getMatchingMode()), "已发布任务的品类和接单模式不可修改");
        form.matchingMode = task.getMatchingMode();
        return submit(task, form, TaskStatus.OPEN);
    }

    @Override
    public TaskView resendTask(Long user, Long id, ResendTaskRequest options) {
        Task source = workflow.lock(id);
        TaskWorkflow.owner(user, source.getRequesterId());
        TaskWorkflow.require(List.of(TaskStatus.CANCELLED, TaskStatus.COMPLETED, TaskStatus.TERMINATED)
                .contains(source.getStatus()));
        Task copy = newTask(user);
        copy.setSourceTaskId(id);
        var form = new CreateTaskRequest();
        org.springframework.beans.BeanUtils.copyProperties(source, form);
        form.requiresProof = Integer.valueOf(1).equals(source.getRequiresProof());
        if (options != null && options.deadline() != null) {
            form.deadline = options.deadline();
        }
        return submit(copy, form, null);
    }

    @Override
    public TaskView saveDraft(Long user, SaveTaskDraftRequest form) {
        return draft(newTask(user), form, null);
    }

    @Override
    public TaskView updateDraft(Long user, Long id, SaveTaskDraftRequest form) {
        return draft(owned(id, user, TaskStatus.DRAFT), form, TaskStatus.DRAFT);
    }

    @Override
    public void deleteDraft(Long user, Long id) {
        owned(id, user, TaskStatus.DRAFT);
        histories.deleteByTaskId(id);
        TaskWorkflow.require(tasks.deleteById(id) == 1);
    }

    @Override
    public TaskView cancelTask(Long user, Long id, String reason) {
        Task task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskStatus previous = task.getStatus();
        TaskWorkflow.require(previous == TaskStatus.OPEN || previous == TaskStatus.PENDING_REVIEW);
        cancel(task, user, previous == TaskStatus.OPEN ? TaskHistoryEventType.TASK_CANCELLED
                : TaskHistoryEventType.WITHDRAWN_FROM_REVIEW, reason);
        if (previous == TaskStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, id, user));
        }
        return TaskView.from(task);
    }

    private void cancel(Task task, Long user, TaskHistoryEventType cause, String reason) {
        var previous = task.getStatus();
        task.setStatus(TaskStatus.CANCELLED);
        workflow.save(task, previous);
        if (task.getRewardType() == RewardType.POINTS) {
            escrow.refund(task.getId());
        }
        workflow.record(task, null, previous, task.getStatus(), user, cause, reason);
    }

    private TaskView draft(Task task, SaveTaskDraftRequest form, TaskStatus previous) {
        workflow.verified(task.getRequesterId());
        apply(task, form);
        task.setStatus(TaskStatus.DRAFT);
        save(task, previous);
        workflow.record(task, null, previous, task.getStatus(), task.getRequesterId(), TaskHistoryEventType.DRAFT_SAVED,
                null);
        return TaskView.from(task);
    }

    private TaskView submit(Task task, CreateTaskRequest form, TaskStatus previous) {
        workflow.verified(task.getRequesterId());
        TaskWorkflow.validate(form.category != null && form.rewardType != null && form.requiresProof != null
                && form.deadline != null && form.deadline.isAfter(LocalDateTime.now())
                && nonblank(form.title) && nonblank(form.description) && nonblank(form.campus)
                && nonblank(form.location) && nonblank(form.completionStandard), "正式提交需要完整任务信息和未来招募截止时间");
        apply(task, form);
        Map<String, String> text = publicText(task);
        var fields = new java.util.ArrayList<>(text.values());
        fields.add(task.getRouteHint());
        var checked = checker.check(ContentChecker.Mode.MODERATED, fields.toArray(String[]::new));
        if (checked.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_001_BLOCKED, checked.reason());
        }
        boolean review = checked.verdict() == ContentChecker.Verdict.REVIEW;
        task.setStatus(review ? TaskStatus.PENDING_REVIEW : TaskStatus.OPEN);
        save(task, previous);
        if (previous != TaskStatus.OPEN && task.getRewardType() == RewardType.POINTS) {
            escrow.freeze(task.getId(), task.getRequesterId(), task.getRewardAmount());
        }
        var cause = previous == TaskStatus.OPEN ? TaskHistoryEventType.UPDATED : TaskHistoryEventType.CREATED;
        if (task.getSourceTaskId() != null && previous == null) {
            cause = TaskHistoryEventType.REPOSTED_FROM;
        }
        workflow.record(task, null, previous, task.getStatus(), task.getRequesterId(), cause, null);
        if (review) {
            events.publishEvent(new ContentReviewRequested(ContentTarget.TASK, task.getId(), task.getRequesterId(),
                    text, List.of(), checked.reason()));
            workflow.record(task, null, previous, task.getStatus(), task.getRequesterId(),
                    TaskHistoryEventType.SUBMITTED_FOR_REVIEW, checked.reason());
        }
        return TaskView.from(task);
    }

    private static Map<String, String> publicText(Task task) {
        Map<String, String> text = new LinkedHashMap<>();
        text.put("title", task.getTitle());
        text.put("description", task.getDescription());
        text.put("campus", task.getCampus());
        text.put("location", task.getLocation());
        text.put("deliveryLocation", task.getDeliveryLocation());
        text.put("rewardDescription", task.getRewardDescription());
        text.put("completionStandard", task.getCompletionStandard());
        text.values().removeIf(Objects::isNull);
        return text;
    }

    private void apply(Task t, SaveTaskDraftRequest f) {
        TaskWorkflow.validate(f.rewardAmount == null || f.rewardType == RewardType.POINTS && f.rewardAmount > 0,
                "仅积分任务可填写正整数报酬");
        TaskWorkflow.validate(f.rewardType != RewardType.POINTS || f.rewardAmount != null, "积分任务须填写托管积分");
        TaskWorkflow.validate(f.rewardType != RewardType.OFFLINE || nonblank(f.rewardDescription), "线下报酬须填写说明");
        t.setCategory(f.category);
        t.setMatchingMode(f.matchingMode != null || f.category == null ? f.matchingMode
                : f.category == TaskCategory.ERRAND ? MatchingMode.DIRECT_ACCEPT : MatchingMode.APPLICATION);
        t.setTitle(f.title);
        t.setDescription(f.description);
        t.setCampus(f.campus);
        t.setLocation(f.location);
        t.setDeliveryLocation(f.deliveryLocation);
        t.setDeadline(f.deadline);
        t.setRewardType(f.rewardType);
        t.setRewardAmount(f.rewardAmount);
        t.setRewardDescription(f.rewardDescription);
        t.setCompletionStandard(f.completionStandard);
        t.setRequiresProof(Boolean.TRUE.equals(f.requiresProof) ? 1 : 0);
        t.setRouteHint(f.routeHint);
    }

    private Task owned(long id, long user, TaskStatus expected) {
        Task task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskWorkflow.require(task.getStatus() == expected);
        return task;
    }

    private Task newTask(long user) {
        Task task = new Task();
        task.setRequesterId(user);
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(task.getCreatedAt());
        return task;
    }

    private void save(Task task, TaskStatus previous) {
        if (previous == null) {
            TaskWorkflow.require(tasks.insert(task) == 1);
        } else {
            workflow.save(task, previous);
        }
    }

    private boolean nonblank(String value) {
        return value != null && !value.isBlank();
    }
}
