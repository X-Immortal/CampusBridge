package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.account.security.VerifiedAccount;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ContentBlockedException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.error.RecruitmentExpiredException;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.EditTaskRequest;
import com.campusbridge.task.dto.view.TaskOverviewItem;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = RecruitmentExpiredException.class)
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {
    private final TaskMapper tasks;
    private final TaskApplicationMapper applications;
    private final TaskWorkflow workflow;
    private final ContentChecker checker;
    private final EscrowService escrow;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskView> listTasks(TaskQuery query, UUID viewer) {
        return page(tasks.selectRecruiting(new Page<>(query.getPage(), query.getSize()), query, LocalDateTime.now()));
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskView> listMyTasks(UUID userId, MyTaskQuery query) {
        return page(tasks.selectWorkspace(new Page<>(query.getPage(), query.getSize()), userId, query));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskView> recruitingCandidates(int limit) {
        return tasks.selectRecommendedTasks(limit, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskCategory> preferredCategories(UUID userId, int limit) {
        return applications.selectPreferredCategories(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RewardType> preferredRewards(UUID userId, int limit) {
        return applications.selectPreferredRewardTypes(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Campus> preferredCampuses(UUID userId, int limit) {
        return tasks.selectPreferredCampuses(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public long pendingCount(UUID userId) {
        return tasks.countPending(userId, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskOverviewItem> pending(UUID userId, PageQuery query) {
        LocalDateTime now = LocalDateTime.now();
        long total = tasks.countPending(userId, now);
        long offset = (query.getPage() - 1L) * query.getSize();
        List<TaskOverviewItem> items = offset >= total ? List.of()
                : tasks.selectPending(userId, now, offset, query.getSize());
        return new PagedResult<>(items, query.getPage(), query.getSize(), total);
    }

    private PagedResult<TaskView> page(Page<TaskView> rows) {
        return new PagedResult<>(rows.getRecords(), Math.toIntExact(rows.getCurrent()),
                Math.toIntExact(rows.getSize()), rows.getTotal());
    }

    @Override
    public TaskView getTaskDetail(UUID id, UUID user) {
        var view = tasks.selectVisibleDetail(id, user, CurrentCaller.isAdmin(user));
        if (view == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return view;
    }

    @Override
    @VerifiedAccount
    public TaskView createTask(UUID user, CreateTaskRequest form) {
        Task task = new Task();
        task.setRequesterId(user);
        apply(task, form);
        return submit(task, true, LocalDateTime.now().withNano(0));
    }

    @Override
    public TaskView cancelTask(UUID operatorId, UUID taskId) {
        Task task = workflow.lock(taskId);
        TaskWorkflow.owner(operatorId, task.getRequesterId());
        TaskStatus previous = task.getStatus();
        TaskWorkflow.require(previous.isCancellable());
        var now = LocalDateTime.now().withNano(0);
        var reason = !task.getDeadline().isAfter(now) ? CancellationReason.RECRUITMENT_TIMEOUT
                : previous == TaskStatus.OPEN ? CancellationReason.REQUESTER_CANCELLED
                : CancellationReason.REVIEW_WITHDRAWN;
        workflow.cancel(task, reason == CancellationReason.RECRUITMENT_TIMEOUT ? null : operatorId, reason, now);
        return TaskView.from(task);
    }

    @Override
    @VerifiedAccount
    public TaskView edit(UUID user, UUID id, EditTaskRequest form) {
        var task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskWorkflow.require(task.getStatus() == TaskStatus.OPEN && task.getTermsVersion() == form.termsVersion());
        var pending = applications.lockPending(id);
        var now = LocalDateTime.now().withNano(0);
        workflow.recruitmentTime(task, now);
        TaskWorkflow.require(!applications.hasCandidates(id, now));
        TaskWorkflow.require(task.getRewardType() == form.rewardType()
                && Objects.equals(task.getRewardAmount(), form.rewardAmount()));
        workflow.cancelApplications(task, pending, now);
        apply(task, form.terms());
        task.setTermsVersion(task.getTermsVersion() + 1);
        return submit(task, false, now);
    }

    @Override
    public TaskView extend(UUID user, UUID id, LocalDateTime deadline) {
        var task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskWorkflow.require(task.getStatus() == TaskStatus.IN_PROGRESS);
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.requireBeforeCancellation(task, now);
        var original = task.getDeliveryDeadline();
        var next = toSeconds(deadline);
        TaskWorkflow.validate(next.isAfter(original) && next.isAfter(now)
                && !next.isAfter(task.getCreatedAt().plusDays(30)), "新期限须晚于原期限和当前时间，且在首次提交后 30 天内");
        task.changeDeadline(next);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        workflow.record(task, task.getStatus(), user, TaskEventType.EXTENDED, "发布人延长了交付期限", now, null, original);
        workflow.notify(task, user, task.getProviderId(), NotificationType.DELIVERY_EXTENDED, "交付期限已延长", null);
        workflow.remindDelivery(task, now);
        return TaskView.from(task);
    }

    private TaskView submit(Task task, boolean fresh, LocalDateTime now) {
        if (fresh) {
            task.setCreatedAt(now);
        }
        if (task.getDeadline() == null || !task.getDeadline().isAfter(now)) {
            throw new FieldValidationException("deadline", "招募截止时间须晚于提交时间");
        }
        var delivery = task.getDeliveryDeadline();
        if (delivery == null || !delivery.isAfter(task.getDeadline())
                || delivery.isAfter(task.getCreatedAt().plusDays(30))) {
            throw new FieldValidationException("deliveryDeadline", "交付截止须晚于招募截止，且在提交后 30 天内");
        }
        validateReward(task);
        Map<String, String> text = publicText(task);
        var published = checker.check(ContentChecker.Mode.MODERATED, text.values().toArray(String[]::new));
        ContentBlockedException.requireAllowed(published);
        var hint = checker.check(ContentChecker.Mode.MODERATED_ALLOW_CONTACT, task.getRouteHint());
        ContentBlockedException.requireAllowed(hint);
        var checked = published.verdict() == ContentChecker.Verdict.REVIEW ? published : hint;
        boolean review = checked.verdict() == ContentChecker.Verdict.REVIEW;
        task.setStatus(review ? TaskStatus.PENDING_REVIEW : TaskStatus.OPEN);
        if (fresh) {
            TaskWorkflow.require(tasks.insert(task) == 1);
        } else {
            workflow.save(task, TaskStatus.OPEN);
        }
        workflow.record(task, fresh ? null : TaskStatus.OPEN, task.getRequesterId(),
                fresh ? TaskEventType.CREATED : TaskEventType.EDITED, null, now);
        if (fresh && task.getRewardType() == RewardType.ONLINE) {
            escrow.freeze(task.getId(), task.getRequesterId(), task.getRewardAmount());
        }
        if (review) {
            if (task.getRouteHint() != null) {
                text.put("routeHint", task.getRouteHint());
            }
            text.put("termsVersion", Integer.toString(task.getTermsVersion()));
            events.publishEvent(new ContentReviewRequested(ContentTarget.TASK, task.getId(), task.getRequesterId(),
                    new LinkedHashMap<>(text), List.of(), checked.hit()));
        }
        return TaskView.from(task);
    }

    private static Map<String, String> publicText(Task task) {
        Map<String, String> text = new LinkedHashMap<>();
        text.put("title", task.getTitle());
        text.put("description", task.getDescription());
        text.put("campus", task.getCampus().name());
        text.put("location", task.getLocation());
        text.put("deliveryLocation", task.getDeliveryLocation());
        text.put("rewardDescription", task.getRewardDescription());
        text.put("completionStandard", task.getCompletionStandard());
        text.values().removeIf(Objects::isNull);
        return text;
    }

    private void validateReward(Task task) {
        Integer amount = task.getRewardAmount();
        if (task.getRewardType() == RewardType.ONLINE && (amount == null || amount <= 0)) {
            throw new FieldValidationException("rewardAmount", "线上支付任务须填写正整数金额（元）");
        }
        if (task.getRewardType() != RewardType.ONLINE && amount != null) {
            throw new FieldValidationException("rewardAmount", "仅线上支付任务可填写报酬金额");
        }
        if (task.getRewardType() == RewardType.OFFLINE && !nonblank(task.getRewardDescription())) {
            throw new FieldValidationException("rewardDescription", "线下报酬须填写说明");
        }
    }

    private static LocalDateTime toSeconds(LocalDateTime time) {
        return time == null ? null : time.withNano(0);
    }

    private void apply(Task task, CreateTaskRequest form) {
        task.setCategory(form.category());
        task.setMatchingMode(form.matchingMode() != null ? form.matchingMode()
                : form.category().getDefaultMatchingMode());
        task.setTitle(form.title());
        task.setDescription(form.description());
        task.setCampus(form.campus());
        task.setLocation(form.location());
        task.setDeliveryLocation(form.deliveryLocation());
        task.setDeadline(toSeconds(form.deadline()));
        task.setDeliveryDeadline(toSeconds(form.deliveryDeadline()));
        task.setRewardType(form.rewardType());
        task.setRewardAmount(form.rewardAmount());
        task.setRewardDescription(form.rewardDescription());
        task.setCompletionStandard(form.completionStandard());
        task.setRequiresProof(Boolean.TRUE.equals(form.requiresProof()) ? 1 : 0);
        task.setRouteHint(form.routeHint());
    }

    private boolean nonblank(String value) {
        return value != null && !value.isBlank();
    }
}
