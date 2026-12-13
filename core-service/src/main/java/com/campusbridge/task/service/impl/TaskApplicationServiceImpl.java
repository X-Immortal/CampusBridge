package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.VerifiedAccount;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.mapper.TaskWorkflowMapper;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class TaskApplicationServiceImpl implements TaskApplicationService {
    private final TaskWorkflow workflow;
    private final TaskWorkflowMapper queries;
    private final TaskApplicationMapper applications;
    private final TaskFulfillmentMapper fulfillments;
    private final TaskMapper tasks;
    private final ApiPaths apiPaths;

    @Override
    @VerifiedAccount
    public TaskFulfillment acceptDirect(long user, long id) {
        Task task = recruiting(id, MatchingMode.DIRECT_ACCEPT);
        TaskFulfillment fulfillment = accept(task, user, user, FulfillmentEventType.DIRECT_ACCEPTED);
        return fulfillments.selectReadable(fulfillment.getId(), user, false);
    }

    @Override
    @VerifiedAccount
    public TaskApplication createApplication(Long user, Long id, CreateTaskApplicationRequest form) {
        Task task = recruiting(id, MatchingMode.APPLICATION);
        requireOtherParticipant(task, user);
        TaskApplication row = applications.selectByTaskIdAndApplicantId(id, user);
        boolean fresh = row == null;
        ApplicationStatus previous = fresh ? null : row.getStatus();
        if (fresh) {
            row = new TaskApplication();
            row.setTaskId(id);
            row.setApplicantId(user);
        } else {
            TaskWorkflow.require(previous.isResubmittable());
        }
        row.setMessage(form.message());
        row.setStatus(ApplicationStatus.PENDING);
        row.setCreatedAt(LocalDateTime.now());
        row.setHandledAt(null);
        if (fresh) {
            TaskWorkflow.require(applications.insert(row) == 1);
        } else {
            TaskWorkflow.require(applications.resubmit(row.getId(), previous, row.getMessage(),
                    row.getCreatedAt()) == 1);
        }
        workflow.notify(task, user, task.getRequesterId(), NotificationType.APPLICATION_CREATED,
                "收到新的任务申请", RelatedType.TASK, id);
        return row;
    }

    @Override
    public TaskApplication acceptApplication(Long owner, Long id, Long applicationId) {
        Task task = recruiting(id, MatchingMode.APPLICATION);
        TaskWorkflow.owner(owner, task.getRequesterId());
        TaskApplication row = application(applicationId);
        TaskWorkflow.require(id.equals(row.getTaskId()) && row.getStatus() == ApplicationStatus.PENDING);
        workflow.verified(row.getApplicantId());
        accept(task, row.getApplicantId(), owner, FulfillmentEventType.APPLICATION_ACCEPTED);
        for (var contender : applications.selectByTaskId(id)) {
            if (contender.getStatus() != ApplicationStatus.PENDING) {
                continue;
            }
            boolean selected = contender.getId().equals(applicationId);
            ApplicationStatus next = selected ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED;
            TaskWorkflow.require(applications.updateStatusById(contender.getId(), ApplicationStatus.PENDING,
                    next, LocalDateTime.now()) == 1);
            if (!selected) {
                workflow.notify(task, owner, contender.getApplicantId(), NotificationType.APPLICATION_REJECTED,
                        "本次申请未被选中", RelatedType.TASK, id);
            }
        }
        return applications.selectById(applicationId);
    }

    @Override
    public TaskApplication withdrawApplication(Long user, Long applicationId) {
        TaskApplication row = application(applicationId);
        workflow.lock(row.getTaskId());
        TaskWorkflow.owner(user, row.getApplicantId());
        TaskWorkflow.require(applications.updateStatusById(applicationId, ApplicationStatus.PENDING,
                ApplicationStatus.WITHDRAWN, LocalDateTime.now()) == 1);
        return applications.selectById(applicationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskApplicationWithTask> listMyApplications(Long user) {
        return applications.selectMyApplications(user);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<TaskApplicationWithTask> applicationPage(long applicantId, MyApplicationQuery query) {
        var page = applications.selectApplicationPage(new Page<>(query.getPage(), query.getSize()), applicantId, query);
        return new PagedResult<>(page.getRecords(), query.getPage(), query.getSize(), page.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskApplicationCandidateView> listApplications(Long owner, Long taskId) {
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        TaskWorkflow.owner(owner, task.getRequesterId());
        return queries.candidates(taskId).stream().map(row -> row.toView(apiPaths)).toList();
    }

    private TaskApplication application(long id) {
        TaskApplication row = applications.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return row;
    }

    private Task recruiting(long id, MatchingMode mode) {
        Task task = workflow.lock(id);
        TaskWorkflow.require(task.getStatus() == TaskStatus.OPEN && task.getMatchingMode() == mode);
        if (!task.getDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.TASK_DEADLINE_EXPIRED);
        }
        return task;
    }

    private void requireOtherParticipant(Task task, long user) {
        TaskWorkflow.validate(task.getRequesterId() != user, "不能承接自己发布的任务");
    }

    private TaskFulfillment accept(Task task, long provider, long actor, FulfillmentEventType event) {
        requireOtherParticipant(task, provider);
        TaskFulfillment row = new TaskFulfillment();
        row.setTaskId(task.getId());
        row.setProviderId(provider);
        row.setRequesterId(task.getRequesterId());
        row.setAcceptedAt(LocalDateTime.now().withNano(0));
        row.startDeliveryRound(task.getDeliveryDeadline());
        row.setUpdatedAt(row.getAcceptedAt());
        row.setStatus(FulfillmentStatus.IN_PROGRESS);
        TaskWorkflow.require(fulfillments.insert(row) == 1);
        task.setCurrentFulfillmentId(row.getId());
        task.setStatus(TaskStatus.IN_PROGRESS);
        workflow.save(task, TaskStatus.OPEN);
        workflow.record(row.getId(), null, row.getStatus(), actor, event, null);
        workflow.notify(task, actor, actor == provider ? task.getRequesterId() : provider, event, "任务已确定接单者",
                RelatedType.FULFILLMENT, row.getId());
        workflow.remindDelivery(task, row, row.getAcceptedAt());
        return row;
    }
}
