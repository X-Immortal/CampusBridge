package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.VerifiedAccount;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.RecruitmentExpiredException;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.mapper.TaskWorkflowMapper;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = RecruitmentExpiredException.class)
public class TaskApplicationServiceImpl implements TaskApplicationService {
    private final TaskWorkflow workflow;
    private final TaskWorkflowMapper queries;
    private final TaskApplicationMapper applications;
    private final AccountReadService accounts;
    private final TaskMapper tasks;
    private final ApiPaths apiPaths;

    @Override
    @VerifiedAccount
    public TaskView acceptDirect(UUID user, UUID id, int version) {
        Task task = recruiting(id, MatchingMode.DIRECT_ACCEPT, version);
        accept(task, user, user, null);
        return TaskView.from(task);
    }

    @Override
    @VerifiedAccount
    public TaskApplication createApplication(UUID user, UUID id, CreateTaskApplicationRequest form) {
        Task task = recruiting(id, MatchingMode.APPLICATION, form.termsVersion());
        requireOtherParticipant(task, user);
        TaskWorkflow.require(applications.lockPending(id).stream().noneMatch(a -> user.equals(a.getApplicantId())));
        var row = new TaskApplication();
        row.setTaskId(id);
        row.setApplicantId(user);
        row.setTermsVersion(form.termsVersion());
        row.setMessage(form.message());
        row.setStatus(ApplicationStatus.PENDING);
        row.setCreatedAt(LocalDateTime.now().withNano(0));
        TaskWorkflow.require(applications.insert(row) == 1);
        workflow.notify(task, user, task.getRequesterId(), NotificationType.APPLICATION_CREATED,
                "收到新的任务申请", row.getId());
        return row;
    }

    @Override
    public TaskApplication acceptApplication(UUID owner, UUID id, UUID applicationId, int version) {
        Task task = recruiting(id, MatchingMode.APPLICATION, version);
        TaskWorkflow.owner(owner, task.getRequesterId());
        var pending = applications.lockPending(id);
        var row = pending.stream().filter(a -> applicationId.equals(a.getId())).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.TASK_STATE_CONFLICT));
        TaskWorkflow.require(accounts.verified(row.getApplicantId()));
        accept(task, row.getApplicantId(), owner, applicationId);
        for (var contender : pending) {
            boolean selected = contender.getId().equals(applicationId);
            ApplicationStatus next = selected ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED;
            TaskWorkflow.require(applications.updateStatusById(contender.getId(), ApplicationStatus.PENDING,
                    next, task.getAcceptedAt()) == 1);
            if (!selected) {
                workflow.notify(task, owner, contender.getApplicantId(), NotificationType.APPLICATION_REJECTED,
                        "本次申请未被选中", contender.getId());
            }
        }
        return applications.selectById(applicationId);
    }

    @Override
    public TaskApplication withdrawApplication(UUID user, UUID applicationId) {
        TaskApplication row = application(applicationId);
        Task task = workflow.lock(row.getTaskId());
        TaskWorkflow.require(task.getStatus() == TaskStatus.OPEN);
        workflow.recruitmentTime(task, LocalDateTime.now());
        TaskWorkflow.owner(user, row.getApplicantId());
        TaskWorkflow.require(applications.updateStatusById(applicationId, ApplicationStatus.PENDING,
                ApplicationStatus.WITHDRAWN, LocalDateTime.now()) == 1);
        return applications.selectById(applicationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskApplicationWithTask> listMyApplications(UUID user) {
        return applications.selectMyApplications(user);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskApplicationWithTask> applicationPage(UUID applicantId, MyApplicationQuery query) {
        var page = applications.selectApplicationPage(new Page<>(query.getPage(), query.getSize()), applicantId, query);
        return new PagedResult<>(page.getRecords(), query.getPage(), query.getSize(), page.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<TaskApplicationCandidateView> listApplications(UUID owner, UUID taskId) {
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        TaskWorkflow.owner(owner, task.getRequesterId());
        return queries.candidates(taskId).stream().map(row -> row.toView(apiPaths)).toList();
    }

    private TaskApplication application(UUID id) {
        TaskApplication row = applications.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return row;
    }

    private Task recruiting(UUID id, MatchingMode mode, int version) {
        Task task = workflow.lock(id);
        TaskWorkflow.require(task.getStatus() == TaskStatus.OPEN && task.getMatchingMode() == mode);
        workflow.recruitmentTime(task, LocalDateTime.now());
        TaskWorkflow.require(task.getTermsVersion() == version);
        return task;
    }

    private void requireOtherParticipant(Task task, UUID user) {
        TaskWorkflow.validate(!task.getRequesterId().equals(user), "不能承接自己发布的任务");
    }

    private void accept(Task task, UUID provider, UUID actor, UUID applicationId) {
        requireOtherParticipant(task, provider);
        boolean direct = applicationId == null;
        var pair = accounts.lockPairAvailability(actor, direct ? task.getRequesterId() : provider);
        if (!pair.actorAvailable() || (direct && !pair.peerAvailable())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "双方账号均须处于可用状态");
        }
        if (!pair.peerAvailable()) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "这条申请已失效，请重新选择");
        }
        var now = pair.checkedAt();
        workflow.recruitmentTime(task, now);
        task.setProviderId(provider);
        task.setAcceptedAt(now);
        task.setStatus(TaskStatus.IN_PROGRESS);
        workflow.save(task, TaskStatus.OPEN);
        workflow.record(task, TaskStatus.OPEN, actor, direct ? TaskEventType.DIRECT_ACCEPTED
                : TaskEventType.APPLICATION_ACCEPTED, null, now);
        workflow.notify(task, actor, direct ? task.getRequesterId() : provider,
                direct ? NotificationType.DIRECT_ACCEPTED : NotificationType.APPLICATION_ACCEPTED,
                "发布人已选定接单人", applicationId);
        workflow.remindDelivery(task, now);
    }
}
