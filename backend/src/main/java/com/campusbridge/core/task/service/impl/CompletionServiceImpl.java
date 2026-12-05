package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.task.mapper.TaskApplicationMapper;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.task.service.FulfillmentOutcome;
import com.campusbridge.core.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
@RequiredArgsConstructor
public class CompletionServiceImpl implements CompletionService {
    private final AccountReadService accounts;
    private final TaskWorkflow workflow;
    private final CompletionProofMapper proofs;
    private final CompletionProofFileMapper images;
    private final TaskApplicationMapper applications;
    private final FileService files;
    private final FulfillmentOutcome outcome;
    private final EscrowService escrow;
    private final CreditLedger credit;

    @Override
    public CompletionProof submitCompletionProof(Long user, Long id, SubmitCompletionRequest form) {
        return submitCompletionProof(user, id, form, List.of());
    }

    @Override
    public CompletionProof submitCompletionProof(Long user, Long id, SubmitCompletionRequest form,
                                                List<MultipartFile> attachments) {
        Task task = workflow.lock(id);
        TaskFulfillment row = workflow.current(task);
        TaskWorkflow.owner(user, row.getProviderId());
        TaskWorkflow.require(row.getStatus() == FulfillmentStatus.IN_PROGRESS);
        TaskWorkflow.validate(form.description != null && !form.description.isBlank()
                && form.description.length() <= 1000
                && attachments.size() <= 9, "完成说明需为 1 至 1000 字，图片最多 9 张");
        var proof = new CompletionProof();
        proof.setTaskId(id);
        proof.setFulfillmentId(row.getId());
        proof.setSubmitterId(user);
        proof.setSubmittedAt(LocalDateTime.now());
        proof.setDescription(form.description);
        TaskWorkflow.require(proofs.insert(proof) == 1);
        for (int i = 0; i < attachments.size(); i++) {
            var file = files.save(user, FilePurpose.COMPLETION_PROOF, attachments.get(i));
            TaskWorkflow.require(images.insert(proof.getId(), file.getId(), i) == 1);
        }
        row.setStatus(FulfillmentStatus.PENDING_CONFIRMATION);
        row.setSubmittedAt(proof.getSubmittedAt());
        workflow.save(row, FulfillmentStatus.IN_PROGRESS);
        workflow.record(task, row.getId(), FulfillmentStatus.IN_PROGRESS, row.getStatus(), user,
                TaskHistoryEventType.PROOF_SUBMITTED, null);
        workflow.notify(user, task.getRequesterId(), TaskHistoryEventType.PROOF_SUBMITTED, "完成凭证待确认",
                RelatedType.FULFILLMENT, row.getId());
        return proof;
    }

    @Override
    public FileContent readImage(Long user, Long id, Long proofId, Long fileId) {
        if (!images.canRead(id, proofId, fileId, user, user != null && accounts.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    @Override
    public void confirmCompletion(Long user, Long id) {
        Task task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        var row = workflow.current(task);
        TaskWorkflow.require(row.getStatus() == FulfillmentStatus.PENDING_CONFIRMATION);
        outcome.finish(task, row, FulfillmentStatus.COMPLETED, true, user, TaskHistoryEventType.COMPLETION_CONFIRMED);
    }

    @Override
    public void rejectCompletion(Long user, Long id, String reason) {
        TaskWorkflow.validate(reason != null && !reason.isBlank() && reason.length() <= 300, "请填写 1 至 300 字驳回原因");
        Task task = workflow.lock(id);
        TaskWorkflow.owner(user, task.getRequesterId());
        var row = workflow.current(task);
        TaskWorkflow.require(row.getStatus() == FulfillmentStatus.PENDING_CONFIRMATION);
        TaskWorkflow.require(proofs.rejectLatest(row.getId(), reason) == 1);
        row.setStatus(FulfillmentStatus.IN_PROGRESS);
        workflow.save(row, FulfillmentStatus.PENDING_CONFIRMATION);
        workflow.record(task, row.getId(), FulfillmentStatus.PENDING_CONFIRMATION, row.getStatus(), user,
                TaskHistoryEventType.COMPLETION_REJECTED, reason);
        workflow.notify(user, row.getProviderId(), TaskHistoryEventType.COMPLETION_REJECTED, "完成凭证被驳回",
                RelatedType.FULFILLMENT, row.getId());
    }

    @Override
    public TaskView withdrawFromTask(Long user, Long id, String reason) {
        TaskWorkflow.validate(reason != null && !reason.isBlank() && reason.length() <= 300, "请填写 1 至 300 字退出原因");
        Task task = workflow.lock(id);
        var row = workflow.current(task);
        TaskWorkflow.owner(user, row.getProviderId());
        TaskWorkflow.require(row.getStatus() == FulfillmentStatus.IN_PROGRESS);
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        row.setStatus(FulfillmentStatus.WITHDRAWN);
        row.setWithdrawReason(reason);
        row.setClosedAt(now);
        workflow.save(row, FulfillmentStatus.IN_PROGRESS);
        boolean reopen = now.isBefore(task.getDeadline());
        task.setStatus(reopen ? TaskStatus.OPEN : TaskStatus.CANCELLED);
        task.setCurrentFulfillmentId(null);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        if (!reopen && task.getRewardType() == RewardType.POINTS) {
            escrow.refund(id);
        }
        if (now.isAfter(row.getAcceptedAt().plusMinutes(5))) {
            credit.apply(user, task.getRequesterId(), CreditEvent.PROVIDER_LATE_WITHDRAW, row.getId());
        }
        var application = applications.selectByTaskIdAndApplicantId(id, user);
        if (application != null && application.getStatus() == ApplicationStatus.ACCEPTED) {
            TaskWorkflow.require(applications.updateStatusById(application.getId(), ApplicationStatus.ACCEPTED,
                    ApplicationStatus.WITHDRAWN, now) == 1);
        }
        workflow.record(task, row.getId(), FulfillmentStatus.IN_PROGRESS, row.getStatus(), user,
                TaskHistoryEventType.PROVIDER_WITHDRAWN, reason);
        workflow.notify(user, task.getRequesterId(), TaskHistoryEventType.PROVIDER_WITHDRAWN, "接单者已退出履约",
                RelatedType.FULFILLMENT, row.getId());
        var view = TaskView.from(task);
        view.setRouteHint(null);
        return view;
    }
}
