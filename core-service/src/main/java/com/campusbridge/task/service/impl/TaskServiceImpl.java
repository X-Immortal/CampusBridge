package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.account.security.VerifiedAccount;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.view.TaskOverviewItem;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskOverviewSection;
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
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {
    private final TaskMapper tasks;
    private final TaskApplicationMapper applications;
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

    @Override
    @Transactional(readOnly = true)
    public long pendingCount(long userId) {
        return tasks.countOverview(userId, TaskOverviewSection.PENDING, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<TaskOverviewItem> overview(long userId, TaskOverviewSection section, PageQuery query) {
        LocalDateTime now = LocalDateTime.now();
        long total = tasks.countOverview(userId, section, now);
        long offset = (query.getPage() - 1L) * query.getSize();
        List<TaskOverviewItem> items = offset >= total ? List.of()
                : tasks.selectOverview(userId, section, now, offset, query.getSize());
        return new PagedResult<>(items, query.getPage(), query.getSize(), total);
    }

    private PagedResult<TaskView> page(Page<TaskView> rows) {
        return new PagedResult<>(rows.getRecords(), Math.toIntExact(rows.getCurrent()),
                Math.toIntExact(rows.getSize()), rows.getTotal());
    }

    @Override
    public TaskView getTaskDetail(Long id, Long user) {
        var view = tasks.selectVisibleDetail(id, user, CurrentCaller.isAdmin(user));
        if (view == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return view;
    }

    @Override
    @VerifiedAccount
    public TaskView createTask(Long user, CreateTaskRequest form) {
        Task task = new Task();
        task.setRequesterId(user);
        apply(task, form);
        return submit(task);
    }

    @Override
    public TaskView cancelTask(Long operatorId, Long taskId) {
        Task task = workflow.lock(taskId);
        TaskWorkflow.owner(operatorId, task.getRequesterId());
        TaskStatus previous = task.getStatus();
        TaskWorkflow.require(previous.isCancellable());
        task.setStatus(TaskStatus.CANCELLED);
        workflow.save(task, previous);
        if (task.getRewardType() == RewardType.ONLINE) {
            escrow.refund(taskId);
        }
        if (previous == TaskStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, taskId, operatorId));
        }
        return TaskView.from(task);
    }

    private TaskView submit(Task task) {
        var now = LocalDateTime.now().withNano(0);
        task.setCreatedAt(now);
        if (task.getDeadline() == null || !task.getDeadline().isAfter(now)) {
            throw new FieldValidationException("deadline", "招募截止时间须晚于提交时间");
        }
        var delivery = task.getDeliveryDeadline();
        if (delivery == null || !delivery.isAfter(task.getDeadline()) || delivery.isAfter(now.plusDays(30))) {
            throw new FieldValidationException("deliveryDeadline", "交付截止须晚于招募截止，且在提交后 30 天内");
        }
        validateReward(task);
        Map<String, String> text = reviewText(task);
        var checked = checker.check(ContentChecker.Mode.MODERATED, text.values().toArray(String[]::new));
        if (checked.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, checked.reason());
        }
        boolean review = checked.verdict() == ContentChecker.Verdict.REVIEW;
        task.setStatus(review ? TaskStatus.PENDING_REVIEW : TaskStatus.OPEN);
        TaskWorkflow.require(tasks.insert(task) == 1);
        if (task.getRewardType() == RewardType.ONLINE) {
            escrow.freeze(task.getId(), task.getRequesterId(), task.getRewardAmount());
        }
        if (review) {
            events.publishEvent(new ContentReviewRequested(ContentTarget.TASK, task.getId(), task.getRequesterId(),
                    new LinkedHashMap<>(text), List.of(), checked.reason()));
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
