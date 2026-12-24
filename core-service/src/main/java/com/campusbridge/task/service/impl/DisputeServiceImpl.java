package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.task.dto.view.DisputeView;
import com.campusbridge.task.dto.view.TaskDisputeView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.mapper.TaskDisputeMapper.EvidenceFile;
import com.campusbridge.task.mapper.TaskDisputeMapper;
import com.campusbridge.task.mapper.TaskHistoryMapper;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
@RequiredArgsConstructor
public class DisputeServiceImpl implements DisputeService {
    private final TaskWorkflow workflow;
    private final TaskDisputeMapper disputes;
    private final TaskReadService details;
    private final TaskHistoryMapper histories;
    private final FileService files;
    private final CompletionProofMapper proofs;
    private final ApiPaths apiPaths;

    @Override
    public TaskDispute open(long user, long taskId, String reason, List<MultipartFile> images) {
        Task task = workflow.lock(taskId);
        requireParticipant(task, user);
        var previous = task.getStatus();
        if (previous == TaskStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.DISPUTE_ALREADY_EXISTS);
        }
        TaskWorkflow.require(previous == TaskStatus.IN_PROGRESS || previous == TaskStatus.PENDING_CONFIRMATION);
        var pending = previous == TaskStatus.PENDING_CONFIRMATION ? proofs.lockPending(taskId) : null;
        var now = LocalDateTime.now().withNano(0);
        if (previous == TaskStatus.PENDING_CONFIRMATION) {
            TaskWorkflow.require(pending != null && now.isBefore(pending.confirmationAt()));
        } else {
            TaskWorkflow.requireBeforeCancellation(task, now);
            workflow.expireNegotiation(task, NegotiationExpiry.DISPUTED, now, user, null);
        }
        var dispute = new TaskDispute();
        dispute.setTaskId(taskId);
        dispute.setInitiatorId(user);
        dispute.setInitiatorRole(user == task.getRequesterId() ? TaskRole.REQUESTER : TaskRole.PROVIDER);
        dispute.setReason(reason);
        dispute.setStatus(DisputeStatus.OPEN);
        dispute.setCreatedAt(now);
        TaskWorkflow.require(disputes.insert(dispute) == 1);
        attach(dispute.getId(), user, null, images, now);
        task.setStatus(TaskStatus.DISPUTED);
        workflow.save(task, previous);
        workflow.record(task, previous, user, TaskEventType.DISPUTE_OPENED, reason, now);
        long peer = user == task.getRequesterId() ? task.getProviderId() : task.getRequesterId();
        workflow.disputeNotice(task, user, peer, NotificationType.DISPUTE_OPENED, "对方申请了平台介入", dispute.getId());
        return dispute;
    }

    @Override
    public void supplement(long user, long id, String note, List<MultipartFile> images) {
        Locked locked = lockOpen(id);
        requireParticipant(locked.task(), user);
        var now = LocalDateTime.now().withNano(0);
        attach(id, user, note, images, now);
        workflow.record(locked.task(), TaskStatus.DISPUTED, user, TaskEventType.DISPUTE_EVIDENCE_ADDED,
                note, now);
    }

    @Override
    public TaskDispute claim(long admin, long id) {
        var row = lockOpen(id).dispute();
        assign(row, admin);
        return row;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DisputeView read(long user, long id) {
        var row = find(id);
        var detail = details.readRecord(row.getTaskId(), user);
        var evidence = disputes.files(id);
        var metadata = files.metadataByIds(evidence.stream().map(EvidenceFile::fileId).toList());
        var images = evidence.stream().map(file -> new DisputeView.Evidence(file.uploaderId(), file.note(),
                file.createdAt(), FileView.from(metadata.get(file.fileId()),
                        apiPaths.disputeImage(id, file.fileId())))).toList();
        long latestEvidenceId = detail.history().stream()
                .filter(event -> event.eventType() == TaskEventType.DISPUTE_EVIDENCE_ADDED)
                .mapToLong(event -> event.id()).max().orElse(0);
        return new DisputeView(TaskDisputeView.from(row), images, detail.history(), detail.submissions(),
                latestEvidenceId);
    }

    @Override
    public FileContent image(long user, long id, long fileId) {
        if (!disputes.readableFile(id, fileId, user, CurrentCaller.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    @Override
    public TaskDispute resolve(long admin, long id, DisputeRuling ruling, String note, long latestEvidenceId) {
        var locked = lockOpen(id);
        var row = locked.dispute();
        var task = locked.task();
        TaskWorkflow.require(row.getHandlerId() != null);
        TaskWorkflow.owner(admin, row.getHandlerId());
        if (histories.latestEvidenceId(task.getId()) != latestEvidenceId) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "有新材料，请核对后再提交裁决");
        }
        row.setRuling(ruling);
        row.setRulingNote(note);
        row.setStatus(DisputeStatus.RESOLVED);
        row.setHandledAt(LocalDateTime.now().withNano(0));
        TaskWorkflow.require(disputes.resolveOpen(row) == 1);
        boolean completed = ruling.getTerminalStatus() == TaskStatus.COMPLETED;
        if (completed) {
            workflow.complete(task, admin, TaskEventType.DISPUTE_RESOLVED, row.getHandledAt(), null);
        } else {
            var reason = ruling == DisputeRuling.NO_FAULT_RELEASE ? CancellationReason.NO_FAULT_RELEASE
                    : CancellationReason.BREACH_REFUND;
            workflow.cancel(task, admin, reason, row.getHandledAt());
        }
        String title = completed ? "平台已处理，任务已完成" : "平台已处理，任务已取消";
        if (task.getRewardType() == RewardType.ONLINE) {
            title += completed ? "，报酬已结算给接单人" : "，报酬已退回发布人";
        }
        for (long participant : new long[]{task.getRequesterId(), task.getProviderId()}) {
            workflow.disputeNotice(task, null, participant, NotificationType.DISPUTE_RESOLVED, title, id);
        }
        return row;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<TaskDispute> list(DisputeStatus status, int page, int size) {
        var result = disputes.listByStatus(new Page<>(page, size), status);
        return new PagedResult<>(result.getRecords(), page, size, result.getTotal());
    }

    private void assign(TaskDispute row, long admin) {
        if (row.getHandlerId() == null) {
            TaskWorkflow.require(disputes.claim(row.getId(), admin) == 1);
            row.setHandlerId(admin);
        } else {
            TaskWorkflow.owner(admin, row.getHandlerId());
        }
    }

    private void attach(long id, long user, String note, List<MultipartFile> images, LocalDateTime now) {
        for (MultipartFile image : images) {
            var file = files.save(user, FilePurpose.DISPUTE_EVIDENCE, image);
            TaskWorkflow.require(disputes.addFile(id, user, file.getId(), note, now) == 1);
        }
    }

    private TaskDispute find(long id) {
        var row = disputes.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return row;
    }

    private record Locked(Task task, TaskDispute dispute) {
    }

    private Locked lockOpen(long id) {
        var initial = find(id);
        Task task = workflow.lock(initial.getTaskId());
        TaskWorkflow.require(task.getStatus() == TaskStatus.DISPUTED);
        var row = disputes.lock(task.getId(), id);
        TaskWorkflow.require(row != null && row.getStatus() == DisputeStatus.OPEN);
        return new Locked(task, row);
    }

    private void requireParticipant(Task row, long user) {
        if (!row.participant(user)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }
}
