package com.campusbridge.task.service.impl;

import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.service.FileService;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.dto.view.BreachCounts;
import com.campusbridge.task.dto.view.CompletionCounts;
import com.campusbridge.task.dto.view.CompletionProofView;
import com.campusbridge.task.dto.view.CompletionSubmissionView;
import com.campusbridge.task.dto.view.NegotiationView;
import com.campusbridge.task.dto.view.TaskDisputeView;
import com.campusbridge.task.dto.view.TaskHistoryView;
import com.campusbridge.task.dto.view.TaskParticipants;
import com.campusbridge.task.dto.view.TaskRecordView;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.CompletionProofFileMapper.ProofFile;
import com.campusbridge.task.mapper.CompletionProofFileMapper;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.mapper.TaskDisputeMapper;
import com.campusbridge.task.mapper.TaskHistoryMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.mapper.TaskNegotiationMapper;
import com.campusbridge.task.service.TaskReadService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TaskReadServiceImpl implements TaskReadService {
    private final TaskMapper tasks;
    private final EscrowService escrow;
    private final TaskDisputeMapper disputes;
    private final CompletionProofMapper proofs;
    private final CompletionProofFileMapper proofFiles;
    private final TaskHistoryMapper histories;
    private final TaskNegotiationMapper negotiations;
    private final FileService files;
    private final ApiPaths apiPaths;

    @Override
    public TaskParticipants participants(UUID taskId, UUID viewer) {
        var task = tasks.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        if (!task.participant(viewer) && !handles(taskId, viewer)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return new TaskParticipants(taskId, task.getRequesterId(), task.getProviderId(), task.getStatus());
    }

    private boolean handles(UUID taskId, UUID viewer) {
        if (!CurrentCaller.isAdmin(viewer)) {
            return false;
        }
        var dispute = disputes.selectForTask(taskId);
        return dispute != null && viewer.equals(dispute.getHandlerId());
    }

    @Override
    public Map<UUID, CompletionCounts> completions(Set<UUID> userIds) {
        return userIds.isEmpty() ? Map.of() : tasks.completions(userIds);
    }

    @Override
    public BreachCounts breaches(UUID userId) {
        return tasks.breaches(userId);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TaskRecordView readRecord(UUID taskId, UUID viewer) {
        var record = visibleRecord(taskId, viewer);
        if (record == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return record;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TaskRecordView visibleRecord(UUID taskId, UUID viewer) {
        if (viewer == null) {
            return null;
        }
        var task = tasks.selectById(taskId);
        if (task == null || !task.participant(viewer) && !handles(taskId, viewer)) {
            return null;
        }
        var history = histories.selectForTask(taskId).stream().map(TaskHistoryView::from).toList();
        var submissions = proofs.selectForTask(taskId);
        var now = LocalDateTime.now();
        var cancellation = task.getStatus() == TaskStatus.IN_PROGRESS ? task.cancellationAt() : null;
        var releases = negotiations.listForTask(taskId).stream()
                .map(n -> NegotiationView.from(n, now, cancellation)).toList();
        var confirm = task.getStatus() == TaskStatus.PENDING_CONFIRMATION && !submissions.isEmpty()
                ? submissions.get(0).confirmationAt() : null;
        return new TaskRecordView(history, attachments(taskId, submissions), releases,
                TaskDisputeView.from(disputes.selectForTask(taskId)), cancellation, confirm,
                task.getRewardType() == RewardType.ONLINE ? escrow.status(taskId) : null);
    }

    private List<CompletionSubmissionView> attachments(UUID taskId, List<CompletionProof> submissions) {
        if (submissions.isEmpty()) {
            return List.of();
        }
        var links = proofFiles.selectForProofs(submissions.stream().map(CompletionProof::getId).toList());
        var byProof = links.stream().collect(Collectors.groupingBy(ProofFile::proofId));
        var metadata = files.metadataByIds(links.stream().map(ProofFile::fileId).distinct().toList());
        return submissions.stream().map(proof -> {
            var images = byProof.getOrDefault(proof.getId(), List.of()).stream()
                    .map(link -> FileView.from(metadata.get(link.fileId()),
                            apiPaths.completionImage(taskId, proof.getId(), link.fileId()))).toList();
            return new CompletionSubmissionView(CompletionProofView.from(proof), images);
        }).toList();
    }
}
