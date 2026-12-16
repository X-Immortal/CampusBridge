package com.campusbridge.task.service.impl;

import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.CompletionProofFileMapper;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.service.CompletionService;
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

    @Override
    public CompletionProof submitCompletionProof(Long user, Long id, SubmitCompletionRequest form) {
        return submitCompletionProof(user, id, form, List.of());
    }

    @Override
    public CompletionProof submitCompletionProof(Long user, Long id, SubmitCompletionRequest form,
                                                List<MultipartFile> attachments) {
        Task task = workflow.lock(id);
        TaskWorkflow.require(task.getStatus() == TaskStatus.IN_PROGRESS);
        TaskWorkflow.owner(user, task.getProviderId());
        TaskWorkflow.validate(attachments.size() <= 9, "完成凭证最多 9 张图片");
        var proof = new CompletionProof();
        proof.setTaskId(id);
        proof.setSubmitterId(user);
        proof.setSubmittedAt(LocalDateTime.now().withNano(0));
        TaskWorkflow.requireBeforeCancellation(task, proof.getSubmittedAt());
        proof.setDeliveryDeadline(task.getDeliveryDeadline());
        workflow.expireNegotiation(task, NegotiationExpiry.SUBMITTED, proof.getSubmittedAt(), user, null);
        proof.setDescription(form.description());
        TaskWorkflow.require(proofs.insert(proof) == 1);
        for (int i = 0; i < attachments.size(); i++) {
            var file = files.save(user, FilePurpose.COMPLETION_PROOF, attachments.get(i));
            TaskWorkflow.require(images.insert(proof.getId(), file.getId(), i) == 1);
        }
        task.setStatus(TaskStatus.PENDING_CONFIRMATION);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        workflow.record(task, TaskStatus.IN_PROGRESS, user, TaskEventType.PROOF_SUBMITTED,
                null, proof.getSubmittedAt());
        workflow.notify(task, user, task.getRequesterId(), NotificationType.PROOF_SUBMITTED,
                "完成凭证待确认", proof.getId());
        return proof;
    }

    @Override
    public FileContent readImage(Long user, Long id, Long proofId, Long fileId) {
        if (!images.canRead(id, proofId, fileId, user, CurrentCaller.isAdmin(user))) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return files.read(fileId);
    }

    private CompletionProof pendingProof(Task task, long user, long proofId) {
        TaskWorkflow.owner(user, task.getRequesterId());
        TaskWorkflow.require(task.getStatus() == TaskStatus.PENDING_CONFIRMATION);
        var proof = proofs.lockPending(task.getId());
        TaskWorkflow.require(proof != null && proof.getId() == proofId
                && LocalDateTime.now().isBefore(proof.confirmationAt()));
        return proof;
    }

    @Override
    public void confirmCompletion(long user, long id, long proofId) {
        Task task = workflow.lock(id);
        pendingProof(task, user, proofId);
        workflow.complete(task, user, TaskEventType.COMPLETION_CONFIRMED, LocalDateTime.now().withNano(0), proofId);
    }

    @Override
    public void rejectCompletion(long user, long id, long proofId, String reason) {
        Task task = workflow.lock(id);
        pendingProof(task, user, proofId);
        if (proofs.rejectedCount(id) >= 2) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "已退回两次，请确认交付或发起争议");
        }
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.require(proofs.reject(id, proofId, reason, now) == 1);
        var minimum = now.plusHours(24);
        var original = task.getDeliveryDeadline();
        task.changeDeadline(original.isAfter(minimum) ? original : minimum);
        task.setStatus(TaskStatus.IN_PROGRESS);
        workflow.save(task, TaskStatus.PENDING_CONFIRMATION);
        workflow.record(task, TaskStatus.PENDING_CONFIRMATION, user, TaskEventType.COMPLETION_REJECTED, reason,
                now, null, original);
        workflow.notify(task, user, task.getProviderId(), NotificationType.COMPLETION_REJECTED, "请补交完成凭证", proofId);
    }
}
