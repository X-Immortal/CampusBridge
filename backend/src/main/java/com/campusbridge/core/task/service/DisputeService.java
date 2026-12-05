package com.campusbridge.core.task.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.task.dto.view.DisputeView;
import com.campusbridge.core.task.dto.view.TaskDisputeView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskDispute;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.DisputeStatus;
import com.campusbridge.core.task.enums.FulfillmentRole;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.mapper.TaskDisputeMapper;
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
public class DisputeService {
    private final AccountReadService accounts;
    private final TaskWorkflow workflow;
    private final TaskDisputeMapper disputes;
    private final TaskDetailService details;
    private final FileService files;
    private final CreditLedger credit;
    private final FulfillmentOutcome outcome;

    public TaskDispute open(long user, long taskId, String reason, List<MultipartFile> images) {
        TaskWorkflow.validate(reason != null && !reason.isBlank() && reason.length() <= 500, "请填写 1 至 500 字争议原因");
        Task task = workflow.lock(taskId);
        var attempt = workflow.current(task);
        requireParticipant(attempt, user);
        var previous = attempt.getStatus();
        if (previous == FulfillmentStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.DISPUTE_ALREADY_EXISTS);
        }
        TaskWorkflow.require(previous == FulfillmentStatus.IN_PROGRESS
                || previous == FulfillmentStatus.PENDING_CONFIRMATION);
        var dispute = new TaskDispute();
        dispute.setTaskId(taskId);
        dispute.setFulfillmentId(attempt.getId());
        dispute.setInitiatorId(user);
        dispute.setInitiatorRole(user == task.getRequesterId() ? FulfillmentRole.REQUESTER : FulfillmentRole.PROVIDER);
        dispute.setReason(reason);
        dispute.setStatus(DisputeStatus.OPEN);
        dispute.setCreatedAt(LocalDateTime.now());
        TaskWorkflow.require(disputes.insert(dispute) == 1);
        attach(dispute.getId(), user, null, images);
        attempt.setStatus(FulfillmentStatus.DISPUTED);
        workflow.save(attempt, previous);
        workflow.record(task, attempt.getId(), previous, attempt.getStatus(), user, TaskHistoryEventType.DISPUTE_OPENED,
                null);
        long peer = user == task.getRequesterId() ? attempt.getProviderId() : task.getRequesterId();
        workflow.notify(user, peer, TaskHistoryEventType.DISPUTE_OPENED, "履约争议已提交",
                RelatedType.DISPUTE, dispute.getId());
        return dispute;
    }

    public void supplement(long user, long id, String note, List<MultipartFile> images) {
        TaskWorkflow.validate(note != null && !note.isBlank() && note.length() <= 300 || !images.isEmpty(),
                "请提交举证说明或图片");
        TaskWorkflow.validate(note == null || note.length() <= 300, "举证说明最多 300 字");
        Locked locked = lockOpen(id);
        requireParticipant(locked.attempt(), user);
        attach(id, user, note, images);
        workflow.record(locked.task(), locked.attempt().getId(), FulfillmentStatus.DISPUTED, FulfillmentStatus.DISPUTED,
                user, TaskHistoryEventType.UPDATED, note);
    }

    public TaskDispute claim(long admin, long id) {
        var row = lockOpen(id).dispute();
        assign(row, admin);
        return row;
    }

    public DisputeView read(long user, long id) {
        var row = find(id);
        var detail = details.getTaskDetail(row.getTaskId(), user, row.getFulfillmentId());
        var images = disputes.files(id).stream().map(f -> new DisputeView.Evidence(f.uploaderId(), f.note(),
                f.createdAt(), files.view(f.fileId(), "/api/v1/disputes/" + id + "/images/" + f.fileId()))).toList();
        return new DisputeView(TaskDisputeView.from(row), images, detail.getHistory(), detail.getSubmissions());
    }

    public FileContent image(long user, long id, long fileId) {
        if (!disputes.readableFile(id, fileId, user, accounts.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    public TaskDispute resolve(long admin, long id, DisputeRuling ruling, String note) {
        TaskWorkflow.validate(ruling != null && note != null && !note.isBlank() && note.length() <= 500,
                "请填写裁决结论与 1 至 500 字说明");
        var locked = lockOpen(id);
        var row = locked.dispute();
        var attempt = locked.attempt();
        assign(row, admin);
        var terminal = switch (ruling) {
            case FAVOR_PROVIDER, REQUESTER_BREACH_SETTLED -> FulfillmentStatus.DISPUTE_COMPLETED;
            case PROVIDER_BREACH -> FulfillmentStatus.TERMINATED_PROVIDER_BREACH;
            case REQUESTER_BREACH_REFUNDED -> FulfillmentStatus.TERMINATED_REQUESTER_BREACH;
        };
        row.setRuling(ruling);
        row.setRulingNote(note);
        row.setStatus(DisputeStatus.RESOLVED);
        row.setHandledAt(LocalDateTime.now());
        TaskWorkflow.require(disputes.update(row, Wrappers.<TaskDispute>lambdaUpdate().eq(TaskDispute::getId, id)
                .eq(TaskDispute::getStatus, DisputeStatus.OPEN)) == 1);
        outcome.finish(locked.task(), attempt, terminal, ruling == DisputeRuling.FAVOR_PROVIDER, admin,
                TaskHistoryEventType.DISPUTE_RESOLVED);
        if (ruling != DisputeRuling.FAVOR_PROVIDER) {
            long penalized = ruling == DisputeRuling.PROVIDER_BREACH
                    ? attempt.getProviderId() : attempt.getRequesterId();
            long peer = penalized == attempt.getProviderId() ? attempt.getRequesterId() : attempt.getProviderId();
            credit.apply(penalized, peer, CreditEvent.DISPUTE_BREACH, id);
        }
        return row;
    }

    public PagedResult<TaskDispute> list(DisputeStatus status, int page, int size) {
        TaskWorkflow.validate(page > 0 && size > 0 && size <= 100, "分页参数无效");
        var result = disputes.selectPage(new Page<>(page, size), Wrappers.<TaskDispute>lambdaQuery()
                .eq(status != null, TaskDispute::getStatus, status).orderByDesc(TaskDispute::getId));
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
