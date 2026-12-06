package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.account.security.CurrentCaller;
import com.campusbridge.core.account.security.VerifiedAccount;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.FieldValidationException;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskHistoryMapper;
import com.campusbridge.core.task.mapper.TaskApplicationMapper;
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
    private final TaskApplicationMapper applications;
    private final TaskHistoryMapper histories;
    private final TaskWorkflow workflow;
    private final ContentChecker checker;
    private final EscrowService escrow;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(readOnly = true)
    public PagedResult<TaskView> listTasks(TaskQuery query, Long viewer) {
        var result = page(tasks.selectRecruiting(new Page<>(query.getPage(), query.getSize()), query));
        return viewer == null ? result.map(TaskView::withoutPrivateDeliveryDetails) : result;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<TaskView> listMyTasks(long userId, MyTaskQuery query) {
        return page(tasks.selectWorkspace(new Page<>(query.getPage(), query.getSize()), userId, query));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskView> recruitingCandidates(int limit) {
        return tasks.selectRecommendedTasks(limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskCategory> preferredCategories(long userId, int limit) {
        return applications.selectPreferredCategories(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RewardType> preferredRewards(long userId, int limit) {
        return applications.selectPreferredRewardTypes(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> preferredCampuses(long userId, int limit) {
        return tasks.selectPreferredCampuses(userId, limit);
    }

    private PagedResult<TaskView> page(Page<TaskView> rows) {
        return new PagedResult<>(reputations.attach(rows.getRecords()), Math.toIntExact(rows.getCurrent()),
                Math.toIntExact(rows.getSize()), rows.getTotal());
    }

    @Override
    public TaskView getTaskDetail(Long id, Long user) {
        var view = tasks.selectVisibleDetail(id, user, CurrentCaller.isAdmin(user));
        if (view == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        var result = reputations.attach(List.of(view)).get(0);
        return user == null ? result.withoutPrivateDeliveryDetails() : result;
    }

    @Override
    @VerifiedAccount
    public TaskView createTask(Long user, CreateTaskRequest form) {
        Task task = newTask(user);
        apply(task, draftFields(form));
        return submit(task, null);
    }

    @Override
    @VerifiedAccount
    public TaskView publishDraft(Long user, Long id, CreateTaskRequest form) {
        Task task = owned(id, user, TaskStatus.DRAFT);
        apply(task, draftFields(form));
        return submit(task, TaskStatus.DRAFT);
    }

    @Override
    @VerifiedAccount
    public TaskView updateTask(Long user, Long id, UpdateTaskRequest form) {
        Task task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskStatus previous = task.getStatus();
        TaskWorkflow.require(previous == TaskStatus.OPEN || previous == TaskStatus.REJECTED);
        task.setTitle(form.title());
        task.setDescription(form.description());
        task.setCampus(form.campus());
        task.setLocation(form.location());
        task.setDeliveryLocation(form.deliveryLocation());
        task.setRouteHint(form.routeHint());
        task.setDeadline(form.deadline());
        task.setRewardDescription(form.rewardDescription());
        task.setCompletionStandard(form.completionStandard());
        task.setRequiresProof(Boolean.TRUE.equals(form.requiresProof()) ? 1 : 0);
        return submit(task, previous);
    }

    @Override
    @VerifiedAccount
    public TaskView resendTask(Long user, Long id, ResendTaskRequest options) {
        Task source = workflow.lock(id);
        TaskWorkflow.owner(user, source.getRequesterId());
        TaskWorkflow.require(source.getStatus().isRepostable());
        Task copy = newTask(user);
        copy.setSourceTaskId(id);
        apply(copy, new SaveTaskDraftRequest(source.getCategory(), source.getMatchingMode(), source.getTitle(),
                source.getDescription(), source.getCampus(), source.getLocation(), source.getDeliveryLocation(),
                options.deadline(), source.getRewardType(), source.getRewardDescription(),
                source.getCompletionStandard(), Integer.valueOf(1).equals(source.getRequiresProof()),
                source.getRouteHint(), source.getRewardAmount()));
        return submit(copy, null);
    }

    @Override
    @VerifiedAccount
    public TaskView saveDraft(Long user, SaveTaskDraftRequest form) {
        return draft(newTask(user), form, null);
    }

    @Override
    @VerifiedAccount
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
        TaskWorkflow.require(previous.isCancellable());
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
        apply(task, form);
        task.setStatus(TaskStatus.DRAFT);
        save(task, previous);
        workflow.record(task, null, previous, task.getStatus(), task.getRequesterId(), TaskHistoryEventType.DRAFT_SAVED,
                null);
        return TaskView.from(task);
    }

    private TaskView submit(Task task, TaskStatus previous) {
        if (task.getDeadline() == null || !task.getDeadline().isAfter(LocalDateTime.now())) {
            throw new FieldValidationException("deadline", "招募截止时间须晚于提交时间");
        }
        validateReward(task);
        Map<String, String> text = reviewText(task);
        var checked = checker.check(ContentChecker.Mode.MODERATED, text.values().toArray(String[]::new));
        if (checked.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, checked.reason());
        }
        boolean review = checked.verdict() == ContentChecker.Verdict.REVIEW;
        task.setStatus(review ? TaskStatus.PENDING_REVIEW : TaskStatus.OPEN);
        save(task, previous);
        if (previous != TaskStatus.OPEN && task.getRewardType() == RewardType.POINTS) {
            escrow.freeze(task.getId(), task.getRequesterId(), task.getRewardAmount());
        }
        var cause = previous == TaskStatus.OPEN || previous == TaskStatus.REJECTED
                ? TaskHistoryEventType.UPDATED : TaskHistoryEventType.CREATED;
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

    private static Map<String, String> reviewText(Task task) {
        Map<String, String> text = new LinkedHashMap<>();
        text.put("title", task.getTitle());
        text.put("description", task.getDescription());
        text.put("campus", task.getCampus());
        text.put("location", task.getLocation());
        text.put("deliveryLocation", task.getDeliveryLocation());
        text.put("rewardDescription", task.getRewardDescription());
        text.put("completionStandard", task.getCompletionStandard());
        text.put("routeHint", task.getRouteHint());
        text.values().removeIf(Objects::isNull);
        return text;
    }


    private static SaveTaskDraftRequest draftFields(CreateTaskRequest form) {
        return new SaveTaskDraftRequest(form.category(), form.matchingMode(), form.title(), form.description(),
                form.campus(), form.location(), form.deliveryLocation(), form.deadline(), form.rewardType(),
                form.rewardDescription(), form.completionStandard(), form.requiresProof(), form.routeHint(),
                form.rewardAmount());
    }

    private void validateReward(Task task) {
        Integer amount = task.getRewardAmount();
        if (task.getRewardType() == RewardType.POINTS && (amount == null || amount <= 0)) {
            throw new FieldValidationException("rewardAmount", "积分任务须填写正整数托管积分");
        }
        if (task.getRewardType() != RewardType.POINTS && amount != null) {
            throw new FieldValidationException("rewardAmount", "仅积分任务可填写托管积分");
        }
        if (task.getRewardType() == RewardType.OFFLINE && !nonblank(task.getRewardDescription())) {
            throw new FieldValidationException("rewardDescription", "线下报酬须填写说明");
        }
    }

    private void apply(Task task, SaveTaskDraftRequest form) {
        task.setCategory(form.category());
        task.setMatchingMode(form.matchingMode() != null || form.category() == null ? form.matchingMode()
                : form.category().defaultMatchingMode());
        task.setTitle(form.title());
        task.setDescription(form.description());
        task.setCampus(form.campus());
        task.setLocation(form.location());
        task.setDeliveryLocation(form.deliveryLocation());
        task.setDeadline(form.deadline());
        task.setRewardType(form.rewardType());
        task.setRewardAmount(form.rewardAmount());
        task.setRewardDescription(form.rewardDescription());
        task.setCompletionStandard(form.completionStandard());
        task.setRequiresProof(Boolean.TRUE.equals(form.requiresProof()) ? 1 : 0);
        task.setRouteHint(form.routeHint());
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
