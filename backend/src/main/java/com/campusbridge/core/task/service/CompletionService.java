package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.entity.CompletionProof;

import com.campusbridge.core.file.dto.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface CompletionService {
    /**
     * 提交完成凭证
     * @param submitterId 提交者ID（必须是任务的provider）
     * @param taskId 任务ID
     * @param request 提交请求
     * @return 完成凭证
     */
    CompletionProof submitCompletionProof(Long submitterId, Long taskId, SubmitCompletionRequest request);

    CompletionProof submitCompletionProof(
            Long submitterId, Long taskId, SubmitCompletionRequest request, List<MultipartFile> files);

    FileContent readImage(Long userId, Long taskId, Long proofId, Long fileId);

    /**
     * 确认完成（Requester操作）
     * @param requesterId 请求者ID
     * @param taskId 任务ID
     */
    void confirmCompletion(Long requesterId, Long taskId);

    /**
     * 驳回完成（Requester操作）
     * @param requesterId 请求者ID
     * @param taskId 任务ID
     * @param reason 驳回原因（必填）
     */
    void rejectCompletion(Long requesterId, Long taskId, String reason);

    /**
     * 发起争议（任何一方）
     * @param participantId 参与者ID（requester或provider）
     * @param taskId 任务ID
     * @param reason 争议原因（必填）
     */
    void disputeCompletion(Long participantId, Long taskId, String reason);
}
