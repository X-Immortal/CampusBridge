package com.campusbridge.task.service.impl;

import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.mapper.CompletionProofFileMapper;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
@RequiredArgsConstructor
public class CompletionServiceImpl implements CompletionService {
    private final TaskWorkflow workflow;
    private final CompletionProofMapper proofs;
    private final CompletionProofFileMapper images;
    private final FileService files;
    private final FulfillmentOutcome outcome;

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
        TaskWorkflow.validate(attachments.size() <= 9, "完成凭证最多 9 张图片");
        var proof = new CompletionProof();
        proof.setTaskId(id);
        proof.setFulfillmentId(row.getId());
        proof.setSubmitterId(user);
        proof.setSubmittedAt(LocalDateTime.now().withNano(0));
        TaskWorkflow.requireBeforeCancellation(row, proof.getSubmittedAt());
        proof.setDeliveryDeadline(row.getDeliveryDeadline());
        workflow.expireNegotiation(row, NegotiationExpiry.SUBMITTED, proof.getSubmittedAt());
        proof.setDescription(form.description());
        TaskWorkflow.require(proofs.insert(proof) == 1);
        for (int i = 0; i < attachments.size(); i++) {
            var file = files.save(user, FilePurpose.COMPLETION_PROOF, attachments.get(i));
            TaskWorkflow.require(images.insert(proof.getId(), file.getId(), i) == 1);
        }
        row.setStatus(FulfillmentStatus.PENDING_CONFIRMATION);
        row.setSubmittedAt(proof.getSubmittedAt());
        row.setConfirmationTimeoutRemindedAt(null);
        workflow.save(row, FulfillmentStatus.IN_PROGRESS);
        workflow.record(row.getId(), FulfillmentStatus.IN_PROGRESS, row.getStatus(), user,
                FulfillmentEventType.PROOF_SUBMITTED, null);
        workflow.notify(task, user, task.getRequesterId(), FulfillmentEventType.PROOF_SUBMITTED, "完成凭证待确认",
                RelatedType.FULFILLMENT, row.getId());
        return proof;
    }

    @Override
    public FileContent readImage(Long user, Long id, Long proofId, Long fileId) {
        if (!images.canRead(id, proofId, fileId, user, CurrentCaller.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    private TaskFulfillment pendingProof(Task task, long user, long fulfillmentId, long proofId) {
        TaskWorkflow.owner(user, task.getRequesterId());
        var row = workflow.current(task);
        if (row.getId() != fulfillmentId || row.getStatus() != FulfillmentStatus.PENDING_CONFIRMATION
                || !Long.valueOf(proofId).equals(proofs.lockPendingId(fulfillmentId))) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "交付已更新，请重新核对最新凭证");
        }
        return row;
    }

    @Override
    public void confirmCompletion(long user, long id, long fulfillmentId, long proofId) {
        Task task = workflow.lock(id);
        var row = pendingProof(task, user, fulfillmentId, proofId);
        outcome.finish(task, row, FulfillmentStatus.COMPLETED, true, user, FulfillmentEventType.COMPLETION_CONFIRMED);
    }

    @Override
    public void rejectCompletion(long user, long id, long fulfillmentId, long proofId, String reason) {
        Task task = workflow.lock(id);
        var row = pendingProof(task, user, fulfillmentId, proofId);
        if (proofs.rejectedCount(fulfillmentId) >= 2) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "已退回两次，请确认交付或发起争议");
        }
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.require(proofs.reject(fulfillmentId, proofId, reason, now) == 1);
        var minimum = now.plusHours(24);
        row.startDeliveryRound(row.getDeliveryDeadline().isAfter(minimum) ? row.getDeliveryDeadline() : minimum);
        row.setStatus(FulfillmentStatus.IN_PROGRESS);
        row.setConfirmationTimeoutRemindedAt(null);
        workflow.save(row, FulfillmentStatus.PENDING_CONFIRMATION);
        workflow.record(row.getId(), FulfillmentStatus.PENDING_CONFIRMATION, row.getStatus(), user,
                FulfillmentEventType.COMPLETION_REJECTED, reason);
        workflow.notify(task, user, row.getProviderId(), FulfillmentEventType.COMPLETION_REJECTED, "完成凭证被驳回",
                RelatedType.FULFILLMENT, row.getId());
    }
}
