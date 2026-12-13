package com.campusbridge.task.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.credit.enums.CreditEvent;
import com.campusbridge.credit.service.CreditLedger;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.task.dto.view.DisputeView;
import com.campusbridge.task.dto.view.TaskDisputeView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentRole;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.mapper.TaskDisputeMapper.EvidenceFile;
import com.campusbridge.task.mapper.TaskDisputeMapper;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskFulfillmentReadService;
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
    private final TaskFulfillmentReadService details;
    private final FileService files;
    private final CreditLedger credit;
    private final FulfillmentOutcome outcome;
    private final ApiPaths apiPaths;

    @Override
    public TaskDispute open(long user, long taskId, String reason, List<MultipartFile> images) {
        Task task = workflow.lock(taskId);
        var attempt = workflow.current(task);
        requireParticipant(attempt, user);
        var previous = attempt.getStatus();
        if (previous == FulfillmentStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.DISPUTE_ALREADY_EXISTS);
        }
        TaskWorkflow.require(previous.isDisputable());
        if (previous == FulfillmentStatus.IN_PROGRESS) {
            var now = LocalDateTime.now().withNano(0);
            TaskWorkflow.requireBeforeCancellation(attempt, now);
            workflow.expireNegotiation(attempt, NegotiationExpiry.DISPUTED, now);
        }
        var dispute = new TaskDispute();
        dispute.setTaskId(taskId);
        dispute.setFulfillmentId(attempt.getId());
        dispute.setInitiatorId(user);
        dispute.setInitiatorRole(user == task.getRequesterId() ? FulfillmentRole.REQUESTER : FulfillmentRole.PROVIDER);
        dispute.setReason(reason);
        dispute.setStatus(DisputeStatus.OPEN);
        TaskWorkflow.require(disputes.insert(dispute) == 1);
        attach(dispute.getId(), user, null, images);
        attempt.setStatus(FulfillmentStatus.DISPUTED);
        attempt.setConfirmationTimeoutRemindedAt(null);
        workflow.save(attempt, previous);
        workflow.record(attempt.getId(), previous, attempt.getStatus(), user, FulfillmentEventType.DISPUTE_OPENED,
                null);
        long peer = user == task.getRequesterId() ? attempt.getProviderId() : task.getRequesterId();
        workflow.notify(task, user, peer, FulfillmentEventType.DISPUTE_OPENED, "履约争议已提交",
                RelatedType.DISPUTE, dispute.getId());
        return dispute;
    }

    @Override
    public void supplement(long user, long id, String note, List<MultipartFile> images) {
        Locked locked = lockOpen(id);
        requireParticipant(locked.attempt(), user);
        attach(id, user, note, images);
        workflow.record(locked.attempt().getId(), FulfillmentStatus.DISPUTED, FulfillmentStatus.DISPUTED,
                user, FulfillmentEventType.DISPUTE_EVIDENCE_ADDED, note);
    }

    @Override
    public TaskDispute claim(long admin, long id) {
        var row = lockOpen(id).dispute();
        assign(row, admin);
        return row;
    }

    @Override
    public DisputeView read(long user, long id) {
        var row = find(id);
        var detail = details.readRecord(row.getFulfillmentId(), user);
        var evidence = disputes.files(id);
        var metadata = files.metadataByIds(evidence.stream().map(EvidenceFile::fileId).toList());
        var images = evidence.stream().map(file -> new DisputeView.Evidence(file.uploaderId(), file.note(),
                file.createdAt(), FileView.from(metadata.get(file.fileId()),
                        apiPaths.disputeImage(id, file.fileId())))).toList();
        return new DisputeView(TaskDisputeView.from(row), images, detail.history(), detail.submissions());
    }

    @Override
    public FileContent image(long user, long id, long fileId) {
        if (!disputes.readableFile(id, fileId, user, CurrentCaller.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    @Override
    public TaskDispute resolve(long admin, long id, DisputeRuling ruling, String note) {
        var locked = lockOpen(id);
        var row = locked.dispute();
        var attempt = locked.attempt();
        assign(row, admin);
        row.setRuling(ruling);
        row.setRulingNote(note);
        row.setStatus(DisputeStatus.RESOLVED);
        row.setHandledAt(LocalDateTime.now().withNano(0));
        TaskWorkflow.require(disputes.resolveOpen(row) == 1);
        String title = "履约争议已裁决";
        if (ruling == DisputeRuling.NO_FAULT_RELEASE) {
            title = "无责解除，" + outcome.release(locked.task(), attempt, row.getHandledAt());
            workflow.record(attempt.getId(), FulfillmentStatus.DISPUTED, FulfillmentStatus.WITHDRAWN, admin,
                    FulfillmentEventType.DISPUTE_RESOLVED, null, row.getHandledAt());
        } else {
            outcome.finish(locked.task(), attempt, ruling.getTerminalStatus(), ruling.rewardsRequester(), admin,
                    FulfillmentEventType.DISPUTE_RESOLVED, row.getHandledAt());
        }
        for (long participant : new long[]{attempt.getRequesterId(), attempt.getProviderId()}) {
            workflow.notify(locked.task(), admin, participant, FulfillmentEventType.DISPUTE_RESOLVED, title,
                    RelatedType.DISPUTE, row.getId());
        }
        if (ruling.getLiableRole() != null) {
            boolean providerLiable = ruling.getLiableRole() == FulfillmentRole.PROVIDER;
            long penalized = providerLiable ? attempt.getProviderId() : attempt.getRequesterId();
            long peer = providerLiable ? attempt.getRequesterId() : attempt.getProviderId();
            credit.apply(penalized, peer, CreditEvent.DISPUTE_BREACH, id);
        }
        return row;
    }

    @Override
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

    private void attach(long id, long user, String note, List<MultipartFile> images) {
        TaskWorkflow.validate(images.size() <= 9, "单次举证最多 9 张图片");
        for (MultipartFile image : images) {
            var file = files.save(user, FilePurpose.DISPUTE_EVIDENCE, image);
            TaskWorkflow.require(disputes.addFile(id, user, file.getId(), note) == 1);
        }
    }

    private TaskDispute find(long id) {
        var row = disputes.selectById(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return row;
    }

    private record Locked(Task task, TaskFulfillment attempt, TaskDispute dispute) {
    }

    private Locked lockOpen(long id) {
        var initial = find(id);
        Task task = workflow.lock(initial.getTaskId());
        var attempt = workflow.current(task);
        TaskWorkflow.require(attempt.getId().equals(initial.getFulfillmentId())
                && attempt.getStatus() == FulfillmentStatus.DISPUTED);
        var row = disputes.lock(task.getId(), id);
        TaskWorkflow.require(row != null && row.getStatus() == DisputeStatus.OPEN);
        return new Locked(task, attempt, row);
    }

    private void requireParticipant(TaskFulfillment row, long user) {
        if (user != row.getRequesterId() && user != row.getProviderId()) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }
}
