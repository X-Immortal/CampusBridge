package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.account.security.CurrentCaller;
import com.campusbridge.core.account.security.VerifiedAccount;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.core.task.dto.view.MyTaskApplicationView;
import com.campusbridge.core.task.dto.view.TaskApplicationView;
import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskApplicationMapper;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.mapper.TaskWorkflowMapper;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskWorkflow;
import com.campusbridge.core.task.service.TaskReputations;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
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
    private final TaskReputations reputations;

    @Override
    @VerifiedAccount
    public TaskFulfillment acceptDirect(long user, long id) {
        Task task = recruiting(id, MatchingMode.DIRECT_ACCEPT);
        return accept(task, user, user, TaskHistoryEventType.DIRECT_ACCEPTED);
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
        workflow.notify(user, task.getRequesterId(), NotificationType.APPLICATION_CREATED,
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
        accept(task, row.getApplicantId(), owner, TaskHistoryEventType.APPLICATION_ACCEPTED);
        for (var contender : applications.selectByTaskId(id)) {
            if (contender.getStatus() != ApplicationStatus.PENDING) {
                continue;
            }
            boolean selected = contender.getId().equals(applicationId);
            ApplicationStatus next = selected ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED;
            TaskWorkflow.require(applications.updateStatusById(contender.getId(), ApplicationStatus.PENDING,
                    next, LocalDateTime.now()) == 1);
            if (!selected) {
                workflow.notify(owner, contender.getApplicantId(), NotificationType.APPLICATION_REJECTED, "本次申请未被选中",
                        RelatedType.TASK, id);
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
    public List<MyTaskApplicationView> listMyApplications(Long user) {
        boolean admin = CurrentCaller.isAdmin(user);
        var list = applications.selectByApplicantId(user).stream()
                .map(application -> new MyTaskApplicationView(TaskApplicationView.from(application),
                        tasks.selectVisibleDetail(application.getTaskId(), user, admin)))
                .filter(view -> view.task() != null)
                .toList();
        var enriched = reputations.attach(list.stream().map(MyTaskApplicationView::task).toList());
        return IntStream.range(0, list.size())
                .mapToObj(index -> new MyTaskApplicationView(list.get(index).application(), enriched.get(index)))
                .toList();
    }

    @Override
    public List<TaskApplicationCandidateView> listApplications(Long owner, Long taskId) {
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        TaskWorkflow.owner(owner, task.getRequesterId());
        return reputations.attachCandidates(queries.candidates(taskId));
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

    private TaskFulfillment accept(Task task, long provider, long actor, TaskHistoryEventType event) {
        requireOtherParticipant(task, provider);
        TaskFulfillment row = new TaskFulfillment();
        row.setTaskId(task.getId());
        row.setProviderId(provider);
        row.setRequesterId(task.getRequesterId());
        row.setAcceptedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getAcceptedAt());
        row.setStatus(FulfillmentStatus.IN_PROGRESS);
        TaskWorkflow.require(fulfillments.insert(row) == 1);
        task.setCurrentFulfillmentId(row.getId());
        task.setStatus(TaskStatus.IN_PROGRESS);
        workflow.save(task, TaskStatus.OPEN);
        workflow.record(task, row.getId(), TaskStatus.OPEN, row.getStatus(), actor, event, null);
        workflow.notify(actor, actor == provider ? task.getRequesterId() : provider, event, "任务已确定接单者",
                RelatedType.FULFILLMENT, row.getId());
        return row;
    }
}
